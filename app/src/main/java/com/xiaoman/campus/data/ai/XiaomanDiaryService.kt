package com.xiaoman.campus.data.ai

import com.xiaoman.campus.data.AppLogger
import com.xiaoman.campus.data.ChatRepository
import com.xiaoman.campus.data.DateUtils
import com.xiaoman.campus.data.SettingsStore
import com.xiaoman.campus.data.XiaomanDiaryRepository
import com.xiaoman.campus.data.db.ChatMessageEntity
import com.xiaoman.campus.data.db.XiaomanDiaryEntity
import java.time.LocalDate
import java.time.ZoneId

class XiaomanDiaryService(
    private val settingsStore: SettingsStore,
    private val chatRepository: ChatRepository,
    private val aiClient: AiClient,
    private val diaryRepository: XiaomanDiaryRepository,
    private val contextBuilder: AiContextBuilder
) {
    suspend fun generateFor(date: LocalDate, force: Boolean = false): Result<XiaomanDiaryEntity?> {
        val settings = settingsStore.current()
        if (!settings.maxMode && !force) return Result.success(null)
        if (!settings.aiConfigured) return Result.failure(IllegalStateException("还没有配置 AI 接口，小满写不了日记"))
        val existing = diaryRepository.getByDate(date.toString())
        if (existing != null && !force) return Result.success(existing)

        val start = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val end = date.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() - 1
        val chats = chatRepository.getAll()
            .filter { it.time in start..end && it.role in setOf("user", "assistant") }
        if (chats.isEmpty()) {
            return Result.failure(IllegalStateException("这一天还没有聊天记录"))
        }
        val transcript = chats.takeLast(160).joinToString("\n") { message ->
            val who = if (message.role == "user") settings.userNickname else settings.aiNickname
            "$who：${message.content.take(300)}"
        }.take(9000)

        val context = runCatching { contextBuilder.build(settings) }.getOrDefault("")
        val system = """
你是${settings.aiNickname}。现在不是和用户聊天，你在写一篇只给自己看的日记。
这页日记不会发给用户，所以可以写真实一点的感受，但不要编造没发生过的事。
写作要求：
- 用第一人称，像在手机备忘录里随手写下的字。
- 1-3 段，每段 2-4 句，不要分点，不要小标题，不要总结，不要列建议。
- 可以写今天聊到了什么、你注意到的细节、你自己的心情、下次想怎么接话。
- 不要用“用户”这个词，直接叫${settings.userNickname}；不要写成服务报告或工作日志。
- 保持朋友的分寸：在意，但不黏人；可以有点损，也可以有点心软。
- 只输出日记正文，不要标题，不要日期前缀，不要引号。
        """.trimIndent()
        val user = buildString {
            if (context.isNotBlank()) {
                appendLine(context)
                appendLine()
            }
            appendLine("[${DateUtils.cnDate(date)} 的聊天记录]")
            appendLine(transcript)
        }
        val result = aiClient.chat(
            listOf(AiTurn("system", system), AiTurn("user", user)),
            temperature = 0.85f,
            maxTokens = 800
        )
        return result.mapCatching { raw ->
            val content = raw.trim()
                .removePrefix("```").removeSuffix("```")
                .trim()
                .removeSurrounding("\"", "\"")
                .removeSurrounding("“", "”")
                .take(1600)
            if (content.isBlank()) throw IllegalStateException("小满写了空白的一页")
            diaryRepository.save(date.toString(), content)
            AppLogger.i("XiaomanDiary", "生成 ${date} 的小满日记 ${content.length} 字")
            diaryRepository.getByDate(date.toString())
        }
    }

    suspend fun generateToday(force: Boolean = true): Result<XiaomanDiaryEntity?> =
        generateFor(LocalDate.now(), force = force)

    suspend fun ensureRecent() {
        if (!settingsStore.current().maxMode) return
        val yesterday = LocalDate.now().minusDays(1)
        if (diaryRepository.getByDate(yesterday.toString()) == null) {
            generateFor(yesterday, force = false)
        }
    }

    suspend fun allDiaries(): List<XiaomanDiaryEntity> = diaryRepository.getAll()
}
