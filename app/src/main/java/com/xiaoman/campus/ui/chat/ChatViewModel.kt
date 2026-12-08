package com.xiaoman.campus.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.AppLogger
import com.xiaoman.campus.data.AppSettings
import com.xiaoman.campus.data.ai.AiPrompts
import com.xiaoman.campus.data.ai.AiTurn
import com.xiaoman.campus.data.ai.ChatCorrection
import com.xiaoman.campus.data.db.ChatActionEntity
import com.xiaoman.campus.data.db.ChatMessageEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ChatUiState(
    val settings: AppSettings = AppSettings(),
    val messages: List<ChatMessageEntity> = emptyList(),
    val sending: Boolean = false,
    val pendingActions: List<ChatActionEntity> = emptyList()
)

class ChatViewModel(private val container: AppContainer) : ViewModel() {

    private val sending = MutableStateFlow(false)
    private val settings = container.settingsStore.flow
    private val messages = container.chatRepository.messages()
    private val pendingActions = container.chatActionRepository.pending()

    val state = combine(settings, messages, sending, pendingActions) { s, m, send, actions ->
        ChatUiState(settings = s, messages = m, sending = send, pendingActions = actions)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ChatUiState())

    fun send(text: String, imageDataUrl: String? = null) {
        val content = text.trim()
        if ((content.isBlank() && imageDataUrl == null) || sending.value) return
        viewModelScope.launch {
            val shown = when {
                imageDataUrl != null && content.isBlank() -> "[图片] 看看这个"
                imageDataUrl != null -> "[图片] $content"
                else -> content
            }
            container.chatRepository.addUser(shown)
            if (imageDataUrl != null) {
                val outcome = visionReply(imageDataUrl, content)
                // 图片已经由视觉记录写进饮食/账本/课表时，跳过同一句文字的饮食/账本动作，
                // 否则“炸鸡图片 + 我吃了炸鸡花了33.3”会被记成两份；待办、课表和记忆仍照常提取。
                extractActions(content, outcome.text, skipQuickRecord = outcome.recorded)
            } else {
                extractActions(content, reply())
            }
        }
    }

    private data class VisionOutcome(val text: String? = null, val recorded: Boolean = false)

    private suspend fun visionReply(imageDataUrl: String, text: String): VisionOutcome {
        if (sending.value) return VisionOutcome()
        sending.value = true
        container.proactiveService.chatBusy = true
        var assistantText: String? = null
        var recorded = false
        try {
            val s = container.settingsStore.current()
            if (!s.visionEnabled) {
                container.chatRepository.addAssistant("识图还没开。去「我的 → AI 设置 → 识图」打开一下。", error = true)
                return VisionOutcome()
            }
            val contextText = if (s.chatContextEnabled) {
                runCatching { container.contextBuilder.build(s, text) }
                    .onFailure { AppLogger.w("Chat", "识图上下文构建失败：${it.message}") }
                    .getOrDefault("")
            } else ""
            val system = AiPrompts.chatSystem(
                s.aiNickname,
                contextText,
                s.aiSystemExtra,
                externalPrompt = if (s.externalPromptEnabled) s.externalPrompt else "",
                builtinOverride = s.builtinPromptOverride
            )
            val prompt = buildString {
                append("用户发来一张图片，像朋友一样看看这张图。")
                if (text.isNotBlank()) append("用户一起说：$text")
                append("先说你看到了什么，再自然接一句。不要列清单，不要像识别工具。")
            }
            val result = container.aiClient.visionChat(
                imageDataUrl = imageDataUrl,
                prompt = prompt,
                system = system,
                temperature = s.aiTemperature,
                maxTokens = s.maxReplyTokens
            )
            result.onSuccess { reply ->
                if (reply.isBlank()) {
                    container.chatRepository.addAssistant("我看到了图，但一下子没组织好话。再说一句？", error = true)
                } else {
                    container.chatRepository.addAssistant(reply)
                    assistantText = reply
                    runCatching {
                        container.visionRecordService.record(imageDataUrl, text)
                    }.onSuccess { rec ->
                        rec.getOrNull()?.takeIf { it.isNotBlank() }?.let {
                            recorded = true
                            container.chatRepository.addSystem("识图记录：$it")
                        }
                    }.onFailure {
                        AppLogger.w("Chat", "识图记录失败：${it.message}")
                    }
                }
            }.onFailure { e ->
                AppLogger.e("Chat", "识图失败", e)
                container.chatRepository.addAssistant(
                    "图我这边没看成功：${e.message?.take(100) ?: "接口不太行"}。检查一下识图设置？",
                    error = true
                )
            }
        } catch (e: Exception) {
            AppLogger.e("Chat", "识图流程异常", e)
            container.chatRepository.addAssistant(
                "识图流程出了点问题：${e.message?.take(100) ?: "未知错误"}。可以关掉识图先用文字聊。",
                error = true
            )
        } finally {
            sending.value = false
            container.proactiveService.chatBusy = false
        }
        return VisionOutcome(assistantText, recorded)
    }

    private suspend fun extractActions(content: String, assistantReply: String?, skipQuickRecord: Boolean = false) {
        val settings = container.settingsStore.current()
        if (!settings.chatDataEnabled && !settings.memoryAutoExtract) return
        val actions = runCatching {
            container.chatActionService.extractAndStore(content, assistantReply, skipQuickRecord = skipQuickRecord)
        }
            .getOrElse {
                AppLogger.w("Chat", "提取生活数据失败：${it.message}")
                emptyList()
            }
        if (ChatCorrection.isCorrection(content) && actions.any { it.type == "quick_record" }) {
            val now = System.currentTimeMillis()
            val newIds = actions.map { it.id }.toSet()
            val pendingOld = container.chatActionRepository.getAll().firstOrNull {
                it.type == "quick_record" && it.status == "pending" &&
                    it.id !in newIds && now - it.createdAt < 30 * 60_000L
            }
            if (pendingOld != null) {
                container.chatActionExecutor.reject(pendingOld)
            }
            val old = container.chatActionRepository.latestDoneQuick()
            if (old != null && now - old.createdAt < 30 * 60_000L) {
                container.chatActionExecutor.undo(old)
                    .onSuccess { message -> container.chatRepository.addSystem("$message，再按你新说的记。") }
                    .onFailure { e -> AppLogger.w("Chat", "撤回上一条失败：${e.message}") }
            }
        }
        if (settings.chatAutoWrite && actions.isNotEmpty()) {
            actions.forEach { action ->
                container.chatActionExecutor.execute(action)
                    .onSuccess { message -> container.chatRepository.addSystem("已自动记下：$message") }
                    .onFailure { container.chatRepository.addSystem("这条没能自动写入，可以在右上角手动处理") }
            }
        }
    }

    fun confirmAction(action: ChatActionEntity) {
        viewModelScope.launch {
            container.chatActionRepository.update(action.copy(status = "processing"))
            container.chatActionExecutor.execute(action)
                .onSuccess { message -> container.chatRepository.addSystem("已记下：$message") }
                .onFailure { container.chatRepository.addSystem("没能写入：${it.message?.take(80)}") }
        }
    }

    fun rejectAction(action: ChatActionEntity) {
        viewModelScope.launch {
            container.chatActionExecutor.reject(action)
        }
    }

    fun retry() {
        if (sending.value) return
        viewModelScope.launch { reply() }
    }

    private suspend fun reply(): String? {
        if (sending.value) return null
        sending.value = true
        container.proactiveService.chatBusy = true
        var assistantText: String? = null
        try {
            val s = container.settingsStore.current()
            if (!s.aiConfigured) {
                container.chatRepository.addAssistant(
                    "还没连上我的脑子。去「我的 → AI 设置」填一下接口和 API Key，再回来聊。",
                    error = true
                )
                return null
            }
            val history = container.chatRepository.recent(26)
                .filter { !it.error && it.role in listOf("user", "assistant") }
            val query = history.lastOrNull { it.role == "user" }?.content.orEmpty()
            val contextText = if (s.chatContextEnabled) {
                runCatching { container.contextBuilder.build(s, query) }
                    .onFailure { AppLogger.w("Chat", "上下文构建失败，降级为纯聊天：${it.message}") }
                    .getOrDefault("")
            } else ""
            val actionNote = if (s.chatDataEnabled && !s.chatAutoWrite) {
                "如果用户让你记录生活数据（记账、饮食、调休窜课、待办），App 会另给一张确认卡。回复时说“我给你整理好了，你点一下确认”这类意思，不要直接说已经记好。"
            } else ""
            fun systemFor(ctx: String): String = AiPrompts.chatSystem(
                s.aiNickname,
                ctx,
                listOf(s.aiSystemExtra, actionNote).filter { it.isNotBlank() }.joinToString("\n"),
                externalPrompt = if (s.externalPromptEnabled) s.externalPrompt else "",
                builtinOverride = s.builtinPromptOverride
            )
            fun turnsFor(ctx: String, messages: List<com.xiaoman.campus.data.db.ChatMessageEntity>): List<AiTurn> = buildList {
                add(AiTurn("system", systemFor(ctx)))
                messages.forEach { add(AiTurn(it.role, it.content)) }
            }
            var result = container.aiClient.chat(
                turnsFor(contextText, history),
                temperature = s.aiTemperature,
                maxTokens = s.maxReplyTokens
            )
            // 上下文过长或模型不接受当前参数时，用更短的上下文再试一次，避免聊天完全没回复。
            val firstError = result.exceptionOrNull()?.message.orEmpty()
            val contextIssue = listOf("context", "length", "too long", "maximum", "token", "413", "400")
                .any { firstError.contains(it, true) }
            if (result.isFailure && contextText.isNotBlank() && contextIssue) {
                AppLogger.w("Chat", "首次回复失败，使用短上下文重试：$firstError")
                val retry = container.aiClient.chat(
                    turnsFor("", history.takeLast(12)),
                    temperature = s.aiTemperature,
                    maxTokens = s.maxReplyTokens.coerceAtMost(2000)
                )
                if (retry.isSuccess) result = retry
            }
            result.onSuccess { text ->
                if (text.isBlank()) {
                    container.chatRepository.addAssistant("我这边回了句空白，可能是接口的问题。再发一次？", error = true)
                } else {
                    container.chatRepository.addAssistant(text)
                    assistantText = text
                }
            }.onFailure { e ->
                AppLogger.e("Chat", "回复失败", e)
                container.chatRepository.addAssistant(
                    "消息没发出去：${e.message?.take(120) ?: "网络不太行"}。检查下 AI 设置，或者把最大回复 token 调小一点。",
                    error = true
                )
            }
        } catch (e: Exception) {
            AppLogger.e("Chat", "聊天流程异常", e)
            container.chatRepository.addAssistant(
                "刚才聊天流程出了点问题：${e.message?.take(100) ?: "未知错误"}。再发一次试试，或者看运行日志。",
                error = true
            )
        } finally {
            sending.value = false
            container.proactiveService.chatBusy = false
        }
        return assistantText
    }

    fun clearChat() {
        viewModelScope.launch {
            container.chatRepository.clear()
            container.chatActionRepository.clear()
        }
    }
}
