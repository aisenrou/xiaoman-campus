package com.xiaoman.campus.data.ai

import com.xiaoman.campus.data.AppLogger
import com.xiaoman.campus.data.AppSettings
import com.xiaoman.campus.data.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

data class AiTurn(val role: String, val content: String)

class AiClient(private val settingsStore: SettingsStore) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun chat(
        messages: List<AiTurn>,
        temperature: Float? = null,
        maxTokens: Int = 800
    ): Result<String> = withContext(Dispatchers.IO) {
        val settings = settingsStore.current()
        if (settings.aiApiKey.isBlank()) {
            return@withContext Result.failure(AiException("还没填写 API Key，去「我的 → AI 设置」里填一下吧"))
        }
        if (settings.aiModel.isBlank()) {
            return@withContext Result.failure(AiException("还没填写模型名称"))
        }
        val endpoint = endpoint(settings)
        val body = buildBody(settings, messages, temperature, maxTokens)
        AppLogger.i("AI", "请求 $endpoint · model=${settings.aiModel} · ${messages.size} 条消息")
        val started = System.currentTimeMillis()
        runCatching {
            var attempt = execute(settings, endpoint, body)
            // 部分模型不支持 max_tokens / temperature，自动降级重试一次
            if (attempt.isFailure) {
                val msg = attempt.exceptionOrNull()?.message ?: ""
                val lower = msg.lowercase()
                if ((lower.contains("max_tokens") || lower.contains("temperature")) &&
                    (lower.contains("unsupported") || lower.contains("not supported") || lower.contains("unrecognized") || lower.contains("invalid"))
                ) {
                    AppLogger.w("AI", "当前模型不兼容部分参数，去掉参数后重试")
                    val fallback = buildBody(settings, messages, null, null)
                    attempt = execute(settings, endpoint, fallback)
                }
            }
            val content = attempt.getOrThrow()
            val cost = System.currentTimeMillis() - started
            AppLogger.i("AI", "响应成功 · ${cost}ms · ${content.length} 字")
            content
        }.fold(
            onSuccess = { Result.success(it) },
            onFailure = { e ->
                AppLogger.e("AI", "请求失败：${endpoint}", e)
                Result.failure(e)
            }
        )
    }

    /**
     * 可选的识图请求。图片只发用户自己配置的接口，不经过任何中转服务。
     */
    suspend fun visionChat(
        imageDataUrl: String,
        prompt: String,
        system: String? = null,
        temperature: Float? = 0.7f,
        maxTokens: Int = 700
    ): Result<String> = withContext(Dispatchers.IO) {
        val settings = settingsStore.current()
        if (!settings.visionEnabled) return@withContext Result.failure(AiException("识图功能没有开启"))
        val useMain = settings.visionUseMain
        val key = if (useMain) settings.aiApiKey else settings.visionApiKey
        val model = if (useMain) settings.aiModel else settings.visionModel
        val base = if (useMain) settings.aiBaseUrl else settings.visionBaseUrl
        if (key.isBlank()) return@withContext Result.failure(AiException("识图 API Key 还没填"))
        if (model.isBlank()) return@withContext Result.failure(AiException("识图模型还没填"))
        val body = buildVisionBody(model, prompt, system, imageDataUrl, temperature, maxTokens)
        val endpoint = if (useMain) {
            endpoint(settings)
        } else {
            var b = base.trim().trimEnd('/')
            if (!b.endsWith("/chat/completions")) b = "$b/chat/completions"
            b
        }
        AppLogger.i("AI-Vision", "识图请求 $endpoint · model=$model")
        runCatching {
            if (useMain) {
                execute(settings, endpoint, body)
            } else {
                val request = Request.Builder()
                    .url(endpoint)
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer $key")
                    .post(body.toRequestBody(JSON))
                    .build()
                client.newCall(request).execute().use { response ->
                    val text = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        Result.failure(AiException("识图接口返回 HTTP ${response.code}：${text.take(220)}"))
                    } else {
                        val content = extractContent(text, "choices.0.message.content")
                        if (content == null) Result.failure(AiException("识图接口没返回可读内容"))
                        else Result.success(content.trim())
                    }
                }
            }
        }.fold(
            onSuccess = { it },
            onFailure = { e ->
                AppLogger.e("AI-Vision", "识图请求失败", e)
                Result.failure(e)
            }
        )
    }

    private fun buildVisionBody(
        model: String,
        prompt: String,
        system: String?,
        imageDataUrl: String,
        temperature: Float?,
        maxTokens: Int?
    ): String {
        val messages = JSONArray()
        if (!system.isNullOrBlank()) {
            messages.put(JSONObject().put("role", "system").put("content", system))
        }
        val content = JSONArray()
            .put(JSONObject().put("type", "text").put("text", prompt))
            .put(
                JSONObject().put("type", "image_url").put(
                    "image_url", JSONObject().put("url", imageDataUrl)
                )
            )
        messages.put(JSONObject().put("role", "user").put("content", content))
        return JSONObject()
            .put("model", model)
            .put("messages", messages)
            .put("stream", false)
            .apply {
                temperature?.let { put("temperature", it) }
                maxTokens?.let { put("max_tokens", it) }
            }
            .toString()
    }

    /** 语音转文字：走用户自定义的 OpenAI 兼容 audio/transcriptions 接口。 */
    suspend fun transcribe(audio: File): Result<String> = withContext(Dispatchers.IO) {
        val settings = settingsStore.current()
        val useMain = settings.voiceUseMain
        val key = if (useMain) settings.aiApiKey else settings.voiceApiKey
        val base = if (useMain) settings.aiBaseUrl else settings.voiceBaseUrl
        val model = (if (useMain) settings.voiceModel.ifBlank { settings.aiModel } else settings.voiceModel).trim()
        if (key.isBlank()) return@withContext Result.failure(AiException("语音接口的 API Key 还没填"))
        if (model.isBlank()) return@withContext Result.failure(AiException("语音模型还没填"))
        val endpoint = voiceEndpoint(base)
        if (endpoint.isBlank()) return@withContext Result.failure(AiException("语音接口地址还没填"))
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("model", model)
            .addFormDataPart("file", audio.name, audio.asRequestBody("audio/mp4".toMediaType()))
            .addFormDataPart("language", "zh")
            .build()
        val request = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer $key")
            .post(body)
            .build()
        AppLogger.i("AI-Voice", "语音识别 $endpoint · model=$model")
        runCatching {
            client.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) error("语音接口 HTTP ${response.code}：${text.take(180)}")
                val content = runCatching { JSONObject(text).optString("text") }.getOrNull()?.trim()
                if (content.isNullOrBlank()) error("语音接口没返回文字")
                content
            }
        }.onFailure { AppLogger.e("AI-Voice", "语音识别失败", it) }
    }

    private fun voiceEndpoint(base: String): String {
        var url = base.trim().trimEnd('/')
        if (url.endsWith("/chat/completions")) url = url.removeSuffix("/chat/completions")
        return if (url.isBlank()) "" else "$url/audio/transcriptions"
    }

    suspend fun testConnection(): Result<String> = chat(
        listOf(
            AiTurn("system", "你是一个连通性测试助手。"),
            AiTurn("user", "请只回复四个字：连接成功")
        ),
        temperature = 0.2f,
        maxTokens = 30
    )

    private fun execute(settings: AppSettings, endpoint: String, body: String): Result<String> {
        val requestBuilder = Request.Builder().url(endpoint).post(body.toRequestBody(JSON))
        val headers = linkedMapOf("Content-Type" to "application/json")
        if (settings.aiProtocol == "custom" && settings.aiCustomHeaders.isNotBlank()) {
            runCatching {
                val obj = JSONObject(settings.aiCustomHeaders)
                obj.keys().forEach { key -> headers[key] = obj.optString(key) }
            }.onFailure { AppLogger.w("AI", "自定义请求头不是合法 JSON，已忽略") }
        }
        if (headers.keys.none { it.equals("Authorization", true) }) {
            headers["Authorization"] = "Bearer ${settings.aiApiKey}"
        }
        headers.forEach { (k, v) -> requestBuilder.header(k, v) }
        client.newCall(requestBuilder.build()).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                return Result.failure(AiException("接口返回 HTTP ${response.code}：${text.take(220)}"))
            }
            val content = extractContent(text, settings.aiCustomResponsePath)
            if (content == null) {
                val trimmed = text.trim()
                if (settings.aiProtocol == "custom" && trimmed.isNotBlank() && runCatching { JSONObject(trimmed) }.isFailure) {
                    return Result.success(trimmed)
                }
                return Result.failure(AiException("接口返回了内容，但没找到回复字段。可以在 AI 设置里检查「响应字段路径」。"))
            }
            return Result.success(content.trim())
        }
    }

    private fun buildBody(
        settings: AppSettings,
        messages: List<AiTurn>,
        temperature: Float?,
        maxTokens: Int?
    ): String {
        val arr = JSONArray()
        messages.forEach { m ->
            arr.put(JSONObject().put("role", m.role).put("content", m.content))
        }
        val obj = JSONObject()
            .put("model", settings.aiModel)
            .put("messages", arr)
            .put("stream", false)
        temperature?.let { obj.put("temperature", it) }
        maxTokens?.let { obj.put("max_tokens", it) }
        if (settings.aiProtocol == "custom" && settings.aiCustomExtraBody.isNotBlank()) {
            runCatching {
                val extra = JSONObject(settings.aiCustomExtraBody)
                extra.keys().forEach { k -> obj.put(k, extra.get(k)) }
            }.onFailure { AppLogger.w("AI", "自定义请求体不是合法 JSON，已忽略") }
        }
        return obj.toString()
    }

    private fun endpoint(settings: AppSettings): String {
        if (settings.aiProtocol == "custom" && settings.aiCustomEndpoint.isNotBlank()) {
            return settings.aiCustomEndpoint.trim()
        }
        var base = settings.aiBaseUrl.trim().trimEnd('/')
        if (!base.endsWith("/chat/completions")) {
            base = "$base/chat/completions"
        }
        return base
    }

    private fun extractContent(raw: String, path: String): String? {
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        readPath(root, path)?.let { if (it.isNotBlank()) return it }
        // 常见兼容回退
        val fallbacks = listOf(
            "choices.0.message.content",
            "choices[0].message.content",
            "choices.0.delta.content",
            "message.content",
            "data.content",
            "output_text",
            "response",
            "content"
        )
        for (p in fallbacks) {
            readPath(root, p)?.let { if (it.isNotBlank()) return it }
        }
        // 有些接口 content 是数组
        val choices = root.optJSONArray("choices")
        if (choices != null && choices.length() > 0) {
            val c = choices.optJSONObject(0)?.optJSONObject("message")?.opt("content")
            if (c is JSONArray) {
                val sb = StringBuilder()
                for (i in 0 until c.length()) {
                    val part = c.optJSONObject(i)
                    sb.append(part?.optString("text").orEmpty())
                }
                if (sb.isNotBlank()) return sb.toString()
            }
        }
        return null
    }

    private fun readPath(root: Any, path: String): String? {
        var current: Any? = root
        val normalized = path.trim().replace("[", ".").replace("]", "")
            .trim('.').ifBlank { "choices.0.message.content" }
        for (segment in normalized.split('.')) {
            current = when (current) {
                is JSONObject -> if (current.has(segment)) current.opt(segment) else return null
                is JSONArray -> {
                    val idx = segment.toIntOrNull() ?: return null
                    if (idx in 0 until current.length()) current.opt(idx) else return null
                }
                else -> return null
            }
        }
        return when (current) {
            is String -> current
            is JSONObject -> current.optString("text").takeIf { it.isNotBlank() }
            is JSONArray -> buildString {
                for (i in 0 until current.length()) {
                    val item = current.opt(i)
                    if (item is JSONObject) append(item.optString("text"))
                    else if (item is String) append(item)
                }
            }.takeIf { it.isNotBlank() }
            null -> null
            else -> current.toString()
        }
    }

    companion object {
        private val JSON = "application/json; charset=utf-8".toMediaType()
    }
}

class AiException(message: String) : Exception(message)
