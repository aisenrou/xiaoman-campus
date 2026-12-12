package com.xiaoman.campus.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.AppLogger
import com.xiaoman.campus.data.AppSettings
import com.xiaoman.campus.data.SK
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AiConfigInput(
    val baseUrl: String,
    val apiKey: String,
    val model: String,
    val protocol: String,
    val customEndpoint: String,
    val customHeaders: String,
    val customExtraBody: String,
    val customResponsePath: String,
    val temperature: Float,
    val maxReplyTokens: Int = 900,
    val aiNickname: String,
    val contextEnabled: Boolean,
    val extraPrompt: String,
    val proactiveEnabled: Boolean,
    val intervalMin: Int,
    val chatterMode: Boolean,
    val notificationsEnabled: Boolean,
    val chatDataEnabled: Boolean = true,
    val chatAutoWrite: Boolean = true,
    val memoryAutoExtract: Boolean = true,
    val memoryLevel: String = "summary",
    val maxMode: Boolean = false,
    val visionEnabled: Boolean = false,
    val visionUseMain: Boolean = true,
    val visionBaseUrl: String = "",
    val visionApiKey: String = "",
    val visionModel: String = "",
    val voiceInputEnabled: Boolean = false,
    val voiceUseMain: Boolean = false,
    val voiceBaseUrl: String = "",
    val voiceApiKey: String = "",
    val voiceModel: String = "whisper-1"
)

data class AiSettingsUiState(
    val settings: AppSettings = AppSettings(),
    val testing: Boolean = false,
    val testMessage: String? = null,
    val testSuccess: Boolean? = null,
    val saved: Boolean = false
)

class AiSettingsViewModel(private val container: AppContainer) : ViewModel() {
    private val testing = MutableStateFlow(false)
    private val testMessage = MutableStateFlow<String?>(null)
    private val testSuccess = MutableStateFlow<Boolean?>(null)
    private val saved = MutableStateFlow(false)

    val state = combine(
        container.settingsStore.flow,
        testing,
        testMessage,
        testSuccess,
        saved
    ) { settings, isTesting, message, success, isSaved ->
        AiSettingsUiState(settings, isTesting, message, success, isSaved)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AiSettingsUiState())

    fun save(input: AiConfigInput, testAfter: Boolean = false) {
        viewModelScope.launch {
            apply(input)
            saved.value = true
            if (testAfter) test()
        }
    }

    fun test() {
        if (testing.value) return
        viewModelScope.launch {
            testing.value = true
            testMessage.value = null
            testSuccess.value = null
            val result = container.aiClient.testConnection()
            result.onSuccess {
                testSuccess.value = true
                testMessage.value = "连接成功：${it.take(40)}"
                AppLogger.i("AI", "连接测试成功")
            }.onFailure {
                testSuccess.value = false
                testMessage.value = "连接失败：${it.message?.take(160)}"
                AppLogger.w("AI", "连接测试失败：${it.message}")
            }
            testing.value = false
        }
    }

    fun clearTestResult() {
        testMessage.value = null
        testSuccess.value = null
    }

    private suspend fun apply(input: AiConfigInput) {
        container.settingsStore.edit { p ->
            p[SK.AI_BASE_URL] = input.baseUrl.trim()
            p[SK.AI_API_KEY] = input.apiKey.trim()
            p[SK.AI_MODEL] = input.model.trim()
            p[SK.AI_PROTOCOL] = input.protocol
            p[SK.AI_CUSTOM_ENDPOINT] = input.customEndpoint.trim()
            p[SK.AI_CUSTOM_HEADERS] = input.customHeaders.trim()
            p[SK.AI_CUSTOM_EXTRA_BODY] = input.customExtraBody.trim()
            p[SK.AI_CUSTOM_RESPONSE_PATH] = input.customResponsePath.trim().ifBlank { "choices.0.message.content" }
            p[SK.AI_TEMPERATURE] = input.temperature
            p[SK.MAX_REPLY_TOKENS] = input.maxReplyTokens.coerceIn(100, 7000)
            p[SK.AI_NICKNAME] = input.aiNickname.ifBlank { "小满" }
            p[SK.CHAT_CONTEXT] = input.contextEnabled
            p[SK.AI_SYSTEM_EXTRA] = input.extraPrompt
            p[SK.PROACTIVE_ENABLED] = input.proactiveEnabled
            p[SK.PROACTIVE_INTERVAL] = input.intervalMin.coerceAtLeast(10)
            p[SK.CHATTER_MODE] = input.chatterMode
            p[SK.NOTIFICATIONS_ENABLED] = input.notificationsEnabled
            p[SK.CHAT_DATA_ENABLED] = input.chatDataEnabled
            p[SK.CHAT_AUTO_WRITE] = input.chatAutoWrite
            p[SK.MEMORY_AUTO] = input.memoryAutoExtract
            p[SK.MEMORY_LEVEL] = input.memoryLevel
            p[SK.MAX_MODE] = input.maxMode
            p[SK.VISION_ENABLED] = input.visionEnabled
            p[SK.VISION_USE_MAIN] = input.visionUseMain
            p[SK.VISION_BASE_URL] = input.visionBaseUrl.trim()
            p[SK.VISION_API_KEY] = input.visionApiKey.trim()
            p[SK.VISION_MODEL] = input.visionModel.trim()
            p[SK.VOICE_INPUT_ENABLED] = input.voiceInputEnabled
            p[SK.VOICE_USE_MAIN] = input.voiceUseMain
            p[SK.VOICE_BASE_URL] = input.voiceBaseUrl.trim()
            p[SK.VOICE_API_KEY] = input.voiceApiKey.trim()
            p[SK.VOICE_MODEL] = input.voiceModel.trim()
        }
        container.rescheduleWork(container.settingsStore.current())
        if (input.maxMode) {
            runCatching { container.xiaomanDiaryService.ensureRecent() }
        }
        AppLogger.i("AI", "AI 设置已保存 · 协议=${input.protocol} · 模型=${input.model}")
    }
}
