package com.xiaoman.campus.data.ai

import android.content.Context
import com.xiaoman.campus.data.AppLogger
import com.xiaoman.campus.data.ChatRepository
import com.xiaoman.campus.data.NotificationUtils
import com.xiaoman.campus.data.SettingsStore
import com.xiaoman.campus.data.SK
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

class ProactiveChatService(
    private val context: Context,
    private val settingsStore: SettingsStore,
    private val chatRepository: ChatRepository,
    private val aiClient: AiClient,
    private val contextBuilder: AiContextBuilder
) {
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events = _events.asSharedFlow()

    /** 是否正在聊天中，避免打扰 */
    @Volatile var chatBusy: Boolean = false

    suspend fun generate(force: Boolean = false, foreground: Boolean = false): Boolean {
        val settings = settingsStore.current()
        if (!settings.proactiveEnabled) return false
        if (!settings.aiConfigured) {
            AppLogger.d("Proactive", "未配置 AI，跳过主动消息")
            return false
        }
        if (chatBusy) {
            AppLogger.d("Proactive", "正在聊天，跳过本次主动消息")
            return false
        }
        val now = System.currentTimeMillis()
        val interval = (if (settings.chatterMode) 10 else settings.proactiveIntervalMin).coerceAtLeast(10)
        if (!force && now - settings.lastProactiveTime < interval * 60_000L) {
            AppLogger.d("Proactive", "还没到间隔（${interval}分钟），跳过")
            return false
        }
        val recent = chatRepository.recent(12)
        val last = recent.lastOrNull()
        if (last != null && last.role == "user" && now - last.time < 2 * 60_000L) {
            AppLogger.d("Proactive", "用户刚说过话，让对方先聊")
            return false
        }
        val contextText = if (settings.chatContextEnabled) contextBuilder.build(settings) else ""
        val recentTopics = recent.filter { it.role == "assistant" }.takeLast(6)
            .joinToString(" / ") { it.content.take(36) }
        val messages = mutableListOf<AiTurn>()
        messages.add(
            AiTurn(
                "system",
                AiPrompts.proactiveSystem(
                    settings.aiNickname,
                    contextText,
                    recentTopics,
                    settings.aiSystemExtra,
                    externalPrompt = if (settings.externalPromptEnabled) settings.externalPrompt else "",
                    builtinOverride = settings.builtinPromptOverride
                )
            )
        )
        recent.takeLast(8).forEach { m ->
            messages.add(AiTurn(if (m.role == "user") "user" else "assistant", m.content))
        }
        messages.add(AiTurn("user", "（现在请你先开口，只输出要发的那句话）"))
        val result = aiClient.chat(messages, temperature = settings.aiTemperature, maxTokens = 200)
        val raw = result.getOrNull() ?: run {
            AppLogger.w("Proactive", "主动消息生成失败：${result.exceptionOrNull()?.message}")
            return false
        }
        val message = sanitize(raw)
        if (message.isBlank()) return false
        chatRepository.addAssistant(message, proactive = true)
        settingsStore.setLong(SK.LAST_PROACTIVE_TIME, now)
        _events.tryEmit(message)
        if (!foreground && settings.notificationsEnabled) {
            NotificationUtils.postProactive(context, settings.aiNickname, message)
        }
        AppLogger.i("Proactive", "主动消息已发送：${message.take(30)}")
        return true
    }

    private fun sanitize(raw: String): String {
        var s = raw.trim()
        s = s.removePrefix("```").removeSuffix("```").trim()
        s = s.removeSurrounding("\"", "\"")
        s = s.removeSurrounding("“", "”")
        s = s.replace(Regex("^(小满|AI|助手|${Regex.escape("assistant")})[:：]\\s*"), "")
        s = s.lines().firstOrNull()?.trim().orEmpty()
        if (s.length > 160) s = s.take(160)
        return s
    }
}
