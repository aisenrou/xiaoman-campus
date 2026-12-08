package com.xiaoman.campus.data.ai

import com.xiaoman.campus.data.AppLogger
import com.xiaoman.campus.data.AppSettings
import com.xiaoman.campus.data.ChatActionRepository
import com.xiaoman.campus.data.FoodRepository
import com.xiaoman.campus.data.MemoryRepository
import com.xiaoman.campus.data.ScheduleRepository
import com.xiaoman.campus.data.SettingsStore
import com.xiaoman.campus.data.db.ChatActionEntity
import com.xiaoman.campus.data.db.CourseEntity
import com.xiaoman.campus.data.model.FoodNutrients
import com.xiaoman.campus.data.model.INCOME_CATEGORIES
import com.xiaoman.campus.data.model.MealType
import com.xiaoman.campus.data.model.ParsedFood
import com.xiaoman.campus.data.model.ParsedLedger
import com.xiaoman.campus.data.model.ParsedMeal
import com.xiaoman.campus.data.model.QuickParseResult
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Serializable
data class ChatSchedulePayload(
    val kind: String = "DAY_MAP",
    val date: String = "",
    val targetDate: String = "",
    val courseName: String = "",
    val mappedWeekday: Int = 0,
    val startSlot: Int = 0,
    val endSlot: Int = 0,
    val teacher: String = "",
    val location: String = "",
    val note: String = ""
)

@Serializable
data class ChatTodoPayload(
    val title: String = "",
    val detail: String = "",
    val dueDate: String = "",
    val courseName: String = "",
    val priority: String = "normal"
)

@Serializable
data class ChatCountdownPayload(
    val title: String = "",
    val date: String = "",
    val type: String = "countdown", // countdown / anniversary
    val note: String = "",
    val repeatYearly: Boolean = false
)

class ChatActionService(
    private val settingsStore: SettingsStore,
    private val aiClient: AiClient,
    private val quickRecordService: QuickRecordService,
    private val foodRepository: FoodRepository,
    private val scheduleRepository: ScheduleRepository,
    private val memoryRepository: MemoryRepository,
    private val actionRepository: ChatActionRepository
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true; encodeDefaults = true }

    suspend fun extractAndStore(
        userText: String,
        assistantReply: String? = null,
        skipQuickRecord: Boolean = false
    ): List<ChatActionEntity> {
        val text = userText.trim()
        if (text.length < 2) return emptyList()
        val settings = settingsStore.current()
        val allowActions = settings.chatDataEnabled
        val allowMemory = settings.memoryAutoExtract
        if (!allowActions && !allowMemory) return emptyList()
        // 开启长期记忆时，每条聊天都让小满整理一次可能的记忆；关闭时只在出现生活数据关键词时才调用。
        if (!allowMemory && !mayContainAction(text)) return emptyList()
        val courses = scheduleRepository.getAll()
        val actions = mutableListOf<ChatActionEntity>()
        var handledByAi = false

        if (settings.aiConfigured) {
            runCatching { extractWithAi(text, settings, courses) }
                .onSuccess { result ->
                    handledByAi = true
                    if (allowActions) actions.addAll(result.actions)
                    if (allowMemory && settings.memoryLevel != "digest") {
                        persistMemories(result.memories, settings)
                    }
                }
                .onFailure { AppLogger.w("ChatAction", "AI 提取数据失败，使用本地规则：${it.message}") }
        }

        if (!handledByAi) {
            if (allowActions) actions.addAll(extractLocal(text, settings, courses))
            if (allowMemory && settings.memoryLevel != "digest") {
                persistMemories(localMemories(text), settings)
            }
        } else if (allowActions && actions.isEmpty()) {
            actions.addAll(extractLocal(text, settings, courses))
        }

        // “不对，不是面，是牛肉饭”这类修正句，AI 有时只回一句“改了”而不产出动作。
        // 只要句子里能解析出新的饮食/金额，就强制补一条本地动作，保证真的改得回来。
        if (allowActions && ChatCorrection.isCorrection(text) && actions.none { it.type == "quick_record" }) {
            val quick = quickRecordService.parse(text, useAi = false)
            if (quick.ledger != null || quick.meal != null) {
                actions.add(
                    ChatActionEntity(
                        type = "quick_record",
                        summary = quick.summary,
                        payload = json.encodeToString(quick),
                        sourceText = text
                    )
                )
                AppLogger.i("ChatAction", "修正句补写本地动作：${quick.summary}")
            }
        }

        if (allowMemory) {
            writeConversationMemory(text, assistantReply, settings)
        }

        val stored = mutableListOf<ChatActionEntity>()
        // 图片已经写过饮食/账本时，只跳过重复的 quick_record，待办、课表、倒数日和记忆继续处理。
        val finalActions = if (skipQuickRecord) actions.filter { it.type != "quick_record" } else actions
        finalActions.forEach { action ->
            val id = actionRepository.insert(action)
            AppLogger.i("ChatAction", "待确认动作：${action.type} · ${action.summary}")
            if (id > 0) stored.add(action.copy(id = id))
        }
        return stored
    }

    private suspend fun persistMemories(list: List<MemoryDraft>, settings: AppSettings) {
        if (!settings.memoryAutoExtract || list.isEmpty()) return
        list.take(3).forEach { memory ->
            memoryRepository.add(
                content = memory.content,
                category = memory.category,
                importance = memory.importance,
                source = "chat"
            )
        }
    }

    private suspend fun writeConversationMemory(
        userText: String,
        assistantReply: String?,
        settings: AppSettings
    ) {
        val level = settings.memoryLevel
        val content = when (level) {
            "full" -> buildString {
                append("用户：${userText.take(500)}")
                if (!assistantReply.isNullOrBlank()) {
                    appendLine()
                    append("${settings.aiNickname}：${assistantReply.take(500)}")
                }
            }
            "digest" -> "聊天小结：${userText.take(45)}"
            else -> buildString {
                append("聊到：${userText.take(80)}")
                if (!assistantReply.isNullOrBlank()) append("；回应：${assistantReply.take(40)}")
            }
        }
        memoryRepository.add(
            content = content,
            category = "对话",
            keywords = "对话,聊天",
            importance = 2,
            source = "chat"
        )
    }

    private data class AiExtraction(val actions: List<ChatActionEntity>, val memories: List<MemoryDraft>)
    private data class MemoryDraft(val content: String, val category: String, val importance: Int)

    private suspend fun extractWithAi(
        text: String,
        settings: AppSettings,
        courses: List<CourseEntity>
    ): AiExtraction {
        val today = LocalDate.now()
        val weekday = today.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.CHINA)
        val system = AiPrompts.chatActionSystem(
            today = today.format(DateTimeFormatter.ofPattern("yyyy年M月d日")),
            weekday = weekday,
            accounts = settings.accounts,
            courseNames = courses.map { it.name }.distinct()
        )
        val user = "现在时间：${java.time.LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd EEEE HH:mm", Locale.CHINA))}\n用户说：$text"
        val response = aiClient.chat(
            listOf(AiTurn("system", system), AiTurn("user", user)),
            temperature = 0.15f,
            maxTokens = 900
        ).getOrThrow()
        val obj = JSONObject(extractJson(response))
        val actions = mutableListOf<ChatActionEntity>()
        val memories = mutableListOf<MemoryDraft>()

        obj.optJSONObject("quick_record")?.let { q ->
            buildQuickRecord(q, text, settings)?.let { result ->
                actions.add(
                    ChatActionEntity(
                        type = "quick_record",
                        summary = obj.optString("quick_record_summary").ifBlank { result.summary },
                        payload = json.encodeToString(result),
                        sourceText = text
                    )
                )
            }
        }
        obj.optJSONObject("schedule")?.let { s ->
            val payload = ChatSchedulePayload(
                kind = s.optString("kind", "DAY_MAP").uppercase(),
                date = normalizeDate(s.optString("date")),
                targetDate = normalizeDate(s.optString("targetDate")),
                courseName = s.optString("courseName"),
                mappedWeekday = s.optInt("mappedWeekday", 0).coerceIn(0, 7),
                startSlot = s.optInt("startSlot", 0).coerceIn(0, 12),
                endSlot = s.optInt("endSlot", 0).coerceIn(0, 12),
                teacher = s.optString("teacher"),
                location = s.optString("location"),
                note = s.optString("note")
            )
            if (payload.date.isNotBlank() && payload.kind in setOf("DAY_MAP", "HOLIDAY", "CANCEL", "MOVE", "SWAP_DATE", "ADD") &&
                (payload.kind != "ADD" || payload.courseName.isNotBlank())
            ) {
                actions.add(
                    ChatActionEntity(
                        type = "schedule",
                        summary = obj.optString("schedule_summary").ifBlank { scheduleSummary(payload) },
                        payload = json.encodeToString(payload),
                        sourceText = text
                    )
                )
            }
        }
        obj.optJSONObject("todo")?.let { t ->
            val payload = ChatTodoPayload(
                title = t.optString("title").trim(),
                detail = t.optString("detail"),
                dueDate = normalizeDate(t.optString("dueDate")),
                courseName = t.optString("courseName"),
                priority = if (t.optString("priority") == "high") "high" else "normal"
            )
            if (payload.title.isNotBlank()) {
                actions.add(
                    ChatActionEntity(
                        type = "todo",
                        summary = obj.optString("todo_summary").ifBlank { "待办：${payload.title}" + if (payload.dueDate.isNotBlank()) "（${payload.dueDate}）" else "" },
                        payload = json.encodeToString(payload),
                        sourceText = text
                    )
                )
            }
        }
        obj.optJSONObject("countdown")?.let { c ->
            val payload = ChatCountdownPayload(
                title = c.optString("title").trim(),
                date = normalizeDate(c.optString("date")),
                type = if (c.optString("type") == "anniversary") "anniversary" else "countdown",
                note = c.optString("note"),
                repeatYearly = c.optBoolean("repeatYearly", false)
            )
            if (payload.title.isNotBlank() && payload.date.isNotBlank()) {
                actions.add(
                    ChatActionEntity(
                        type = "countdown",
                        summary = obj.optString("countdown_summary").ifBlank {
                            "${if (payload.type == "anniversary") "纪念日" else "倒数日"}：${payload.title}（${payload.date}）"
                        },
                        payload = json.encodeToString(payload),
                        sourceText = text
                    )
                )
            }
        }
        obj.optJSONArray("memories")?.let { arr ->
            for (i in 0 until arr.length()) {
                val m = arr.optJSONObject(i) ?: continue
                val content = m.optString("content").trim()
                if (content.length < 3) continue
                val category = m.optString("category").ifBlank { "其他" }
                val importance = m.optInt("importance", 2).coerceIn(1, 3)
                memories.add(MemoryDraft(content, category, importance))
            }
        }
        return AiExtraction(actions, memories)
    }

    private suspend fun buildQuickRecord(q: JSONObject, sourceText: String, settings: AppSettings): QuickParseResult? {
        val ledgerObj = q.optJSONObject("ledger")
        val mealObj = q.optJSONObject("meal")
        val note = q.optString("note").takeIf { it.isNotBlank() && it != "null" }
        val ledger = ledgerObj?.let { o ->
            val amount = o.optDouble("amount", 0.0)
            if (amount <= 0) null else ParsedLedger(
                type = if (o.optString("type") == "income") "income" else "expense",
                amount = amount,
                category = o.optString("category").ifBlank { "餐饮" },
                account = o.optString("account").ifBlank { settings.accounts.firstOrNull() ?: "微信" },
                tags = o.optJSONArray("tags")?.let { arr -> (0 until arr.length()).map { arr.optString(it) } } ?: emptyList(),
                note = o.optString("note"),
                time = System.currentTimeMillis()
            )
        }
        val meal = mealObj?.let { o ->
            val items = o.optJSONArray("items")
            val foods = mutableListOf<ParsedFood>()
            if (items != null) {
                for (i in 0 until items.length()) {
                    val item = items.optJSONObject(i) ?: continue
                    val name = item.optString("name").trim()
                    if (name.isBlank()) continue
                    val estimate = item.optJSONObject("estimated_per100g")?.let { parseNutrients(it) }
                    foods.add(
                        ParsedFood(
                            name = name,
                            grams = item.optDouble("grams", 300.0).coerceAtLeast(1.0),
                            per100g = estimate
                        )
                    )
                }
            }
            if (foods.isEmpty()) null
            else {
                val type = MealType.from(o.optString("mealType", "午餐"))
                val hour = when (type) {
                    MealType.BREAKFAST -> 8
                    MealType.LUNCH -> 12
                    MealType.DINNER -> 18
                    MealType.DRINK, MealType.MILK_TEA -> 15
                    MealType.LATE_NIGHT -> 22
                    else -> 15
                }
                ParsedMeal(
                    mealType = type.label,
                    items = foods,
                    time = LocalDate.now().atTime(hour, 30).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                )
            }
        }
        if (ledger == null && meal == null && note == null) return null
        val raw = QuickParseResult(
            intent = when {
                ledger != null && meal != null -> "both"
                ledger != null -> "ledger"
                meal != null -> "meal"
                else -> "note"
            },
            ledger = ledger,
            meal = meal,
            note = note,
            source = "chat"
        )
        val enriched = quickRecordService.enrich(raw, sourceText, settings, foodRepository.allFoods())
        return quickRecordService.ensureNutrition(enriched, settings, foodRepository.allFoods()).copy(source = "chat")
    }

    private suspend fun extractLocal(text: String, settings: AppSettings, courses: List<CourseEntity>): List<ChatActionEntity> {
        val actions = mutableListOf<ChatActionEntity>()
        val quick = quickRecordService.parse(text, useAi = false)
        val todo = if (quick.ledger == null && quick.meal == null) parseLocalTodo(text, courses) else null
        val noteOnly = quick.ledger == null && quick.meal == null && quick.intent == "note"
        if (quick.ledger != null || quick.meal != null || (quick.note != null && !noteOnly) || (noteOnly && todo == null)) {
            actions.add(
                ChatActionEntity(
                    type = "quick_record",
                    summary = quick.summary,
                    payload = json.encodeToString(quick),
                    sourceText = text
                )
            )
        }
        parseLocalSchedule(text, courses)?.let { payload ->
            actions.add(
                ChatActionEntity(
                    type = "schedule",
                    summary = scheduleSummary(payload),
                    payload = json.encodeToString(payload),
                    sourceText = text
                )
            )
        }
        todo?.let { payload ->
            actions.add(
                ChatActionEntity(
                    type = "todo",
                    summary = "待办：${payload.title}" + if (payload.dueDate.isNotBlank()) "（${payload.dueDate}）" else "",
                    payload = json.encodeToString(payload),
                    sourceText = text
                )
            )
        }
        return actions
    }

    private fun parseLocalSchedule(text: String, courses: List<CourseEntity>): ChatSchedulePayload? {
        val link = Regex("周([一二三四五六日天])\\s*(?:补|上|按)\\s*周([一二三四五六日天])").find(text)
        if (link != null) {
            val source = weekdayOf(link.groupValues[1]) ?: return null
            val target = weekdayOf(link.groupValues[2]) ?: return null
            return ChatSchedulePayload(
                kind = "DAY_MAP",
                date = nextDate(source).toString(),
                mappedWeekday = target.value,
                note = "调休补课"
            )
        }
        if (Regex("周([一二三四五六日天])\\s*(?:放假|休息)").containsMatchIn(text)) {
            val m = Regex("周([一二三四五六日天])").find(text) ?: return null
            val day = weekdayOf(m.groupValues[1]) ?: return null
            return ChatSchedulePayload(kind = "HOLIDAY", date = nextDate(day).toString(), note = "放假")
        }
        val course = courses.firstOrNull { text.contains(it.name) }
        val swap = Regex("周([一二三四五六日天]).{0,14}?(?:换|调|改|窜).{0,14}?周([一二三四五六日天]).{0,8}?第?(\\d{1,2})(?:[-~到](\\d{1,2}))?节").find(text)
        if (swap != null) {
            val source = weekdayOf(swap.groupValues[1]) ?: return null
            val target = weekdayOf(swap.groupValues[2]) ?: return null
            val start = swap.groupValues[3].toIntOrNull() ?: 1
            val end = swap.groupValues[4].toIntOrNull() ?: start
            return ChatSchedulePayload(
                kind = "SWAP_DATE",
                date = nextDate(source).toString(),
                targetDate = nextDate(target).toString(),
                courseName = course?.name.orEmpty(),
                startSlot = start,
                endSlot = end,
                teacher = course?.teacher.orEmpty(),
                location = course?.location.orEmpty(),
                note = "窜课"
            )
        }
        val cancel = Regex("周([一二三四五六日天]).{0,12}?(停课|不上课|取消)").find(text)
        if (cancel != null) {
            val day = weekdayOf(cancel.groupValues[1]) ?: return null
            return ChatSchedulePayload(
                kind = "CANCEL",
                date = nextDate(day).toString(),
                courseName = course?.name.orEmpty(),
                note = "停课"
            )
        }
        val extra = Regex("周([一二三四五六日天]).{0,10}?(?:加课|补课)").find(text)
        if (extra != null) {
            val day = weekdayOf(extra.groupValues[1]) ?: return null
            val slot = Regex("第?(\\d{1,2})(?:[-~到](\\d{1,2}))?节").find(text)
            val start = slot?.groupValues?.get(1)?.toIntOrNull() ?: 1
            val end = slot?.groupValues?.get(2)?.toIntOrNull() ?: start
            return ChatSchedulePayload(
                kind = "ADD",
                date = nextDate(day).toString(),
                courseName = course?.name.orEmpty(),
                startSlot = start,
                endSlot = end,
                teacher = course?.teacher.orEmpty(),
                location = course?.location.orEmpty(),
                note = "加课"
            )
        }
        return null
    }

    private fun parseLocalTodo(text: String, courses: List<CourseEntity>): ChatTodoPayload? {
        val important = listOf("作业", "论文", "报告", "实验", "考试", "复习", "提交", "截止", "答辩", "小组", "PPT", "表格", "材料", "报名")
            .any { text.contains(it, true) }
        if (!important) return null
        val day = Regex("(今天|明天|后天|周[一二三四五六日天])").find(text)
        val due = when (val token = day?.value) {
            "今天" -> LocalDate.now().toString()
            "明天" -> LocalDate.now().plusDays(1).toString()
            "后天" -> LocalDate.now().plusDays(2).toString()
            null -> ""
            else -> weekdayOf(token.removePrefix("周").firstOrNull())?.let { nextDate(it).toString() } ?: ""
        }
        val course = courses.firstOrNull { text.contains(it.name) }
        val title = text.replace(Regex("^(小满|小满，|帮我|提醒我|记一下|记得)"), "").trim().take(50)
        if (title.length < 2) return null
        return ChatTodoPayload(
            title = title,
            dueDate = due,
            courseName = course?.name.orEmpty(),
            priority = if (text.contains("重要") || text.contains("必须")) "high" else "normal"
        )
    }

    private fun localMemories(text: String): List<MemoryDraft> {
        val content = when {
            text.contains("记住") -> text.substringAfter("记住").trim(' ', '，', '。', '：', ':')
            text.contains("记得") && text.length in 4..80 -> text.substringAfter("记得").trim(' ', '，', '。')
            Regex("我喜欢|我不喜欢|我习惯|我一般|我每周|我住在|我最近").containsMatchIn(text) -> text.trim()
            else -> return emptyList()
        }
        if (content.length < 3) return emptyList()
        val category = when {
            text.contains("吃") || text.contains("喝") -> "饮食"
            text.contains("课") || text.contains("考试") -> "课表"
            text.contains("钱") || text.contains("花") -> "财务"
            text.contains("喜欢") || text.contains("讨厌") -> "偏好"
            else -> "习惯"
        }
        return listOf(MemoryDraft(content.take(160), category, if (text.contains("重要")) 3 else 2))
    }

    private fun scheduleSummary(p: ChatSchedulePayload): String = when (p.kind) {
        "DAY_MAP" -> "${p.date} 按${weekdayLabel(p.mappedWeekday)}课表上课"
        "HOLIDAY" -> "${p.date} 放假"
        "CANCEL" -> "${p.date} ${p.courseName.ifBlank { "全部课程" }}停课"
        "MOVE" -> "${p.date} ${p.courseName} 调到第${p.startSlot}-${p.endSlot}节"
        "SWAP_DATE" -> "${p.date} 的${p.courseName}换到 ${p.targetDate} 第${p.startSlot}-${p.endSlot}节"
        "ADD" -> "${p.date} 加课：${p.courseName}"
        else -> "课表调整"
    }

    private fun weekdayLabel(day: Int): String = when (day) {
        1 -> "周一"; 2 -> "周二"; 3 -> "周三"; 4 -> "周四"; 5 -> "周五"; 6 -> "周六"; 7 -> "周日"; else -> "休息"
    }

    private fun weekdayOf(char: Char?): DayOfWeek? = when (char) {
        '一' -> DayOfWeek.MONDAY; '二' -> DayOfWeek.TUESDAY; '三' -> DayOfWeek.WEDNESDAY
        '四' -> DayOfWeek.THURSDAY; '五' -> DayOfWeek.FRIDAY; '六' -> DayOfWeek.SATURDAY
        '日', '天' -> DayOfWeek.SUNDAY; else -> null
    }

    private fun weekdayOf(text: String): DayOfWeek? = weekdayOf(text.firstOrNull())

    private fun nextDate(day: DayOfWeek): LocalDate {
        val today = LocalDate.now()
        val diff = (day.value - today.dayOfWeek.value + 7) % 7
        return today.plusDays(diff.toLong())
    }

    private fun normalizeDate(raw: String): String {
        val text = raw.trim()
        if (text.isBlank() || text == "null") return ""
        runCatching { return LocalDate.parse(text).toString() }
        return runCatching {
            val fmt = DateTimeFormatter.ofPattern("yyyy/M/d")
            LocalDate.parse(text, fmt).toString()
        }.getOrDefault("")
    }

    private fun mayContainAction(text: String): Boolean = Regex(
        "花|买|付|消费|充|吃|喝|餐|奶茶|咖啡|外卖|零食|" +
            "课|调|换|停|补|放假|休|窜|作业|交|截止|考试|复习|提交|待办|提醒|" +
            "记住|记得|喜欢|习惯|每周|一般|记账|记一下"
    ).containsMatchIn(text)

    private fun parseNutrients(o: JSONObject): FoodNutrients = FoodNutrients(
        kcal = o.optDouble("kcal", 0.0),
        protein = o.optDouble("protein", 0.0),
        fat = o.optDouble("fat", 0.0),
        carbs = o.optDouble("carbs", 0.0),
        sugar = o.optDouble("sugar", 0.0),
        sodium = o.optDouble("sodium", 0.0),
        fiber = o.optDouble("fiber", 0.0),
        va = o.optDouble("va", 0.0),
        vc = o.optDouble("vc", 0.0),
        ve = o.optDouble("ve", 0.0),
        vb1 = o.optDouble("vb1", 0.0),
        vb2 = o.optDouble("vb2", 0.0),
        calcium = o.optDouble("calcium", 0.0),
        iron = o.optDouble("iron", 0.0),
        zinc = o.optDouble("zinc", 0.0),
        potassium = o.optDouble("potassium", 0.0)
    )

    private fun extractJson(raw: String): String {
        var s = raw.trim()
        if (s.startsWith("```")) s = s.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val start = s.indexOf('{')
        val end = s.lastIndexOf('}')
        return if (start >= 0 && end > start) s.substring(start, end + 1) else s
    }
}
