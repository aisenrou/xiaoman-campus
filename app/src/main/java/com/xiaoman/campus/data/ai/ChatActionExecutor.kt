package com.xiaoman.campus.data.ai

import com.xiaoman.campus.data.AppLogger
import com.xiaoman.campus.data.ChatActionRepository
import com.xiaoman.campus.data.CountdownRepository
import com.xiaoman.campus.data.DateUtils
import com.xiaoman.campus.data.FoodRepository
import com.xiaoman.campus.data.LedgerRepository
import com.xiaoman.campus.data.ScheduleRepository
import com.xiaoman.campus.data.TodoRepository
import com.xiaoman.campus.data.db.ChatActionEntity
import com.xiaoman.campus.data.db.CountdownEntity
import com.xiaoman.campus.data.db.ScheduleExceptionEntity
import com.xiaoman.campus.data.db.TodoEntity
import com.xiaoman.campus.data.model.QuickParseResult
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.json.JSONArray
import org.json.JSONObject

class ChatActionExecutor(
    private val quickRecordService: QuickRecordService,
    private val scheduleRepository: ScheduleRepository,
    private val todoRepository: TodoRepository,
    private val actionRepository: ChatActionRepository,
    private val ledgerRepository: LedgerRepository,
    private val foodRepository: FoodRepository,
    private val countdownRepository: CountdownRepository
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun execute(action: ChatActionEntity): Result<String> = runCatching {
        var resultText = ""
        val message = when (action.type) {
            "quick_record" -> {
                val result = json.decodeFromString<QuickParseResult>(action.payload)
                val commit = quickRecordService.commit(result)
                resultText = JSONObject()
                    .put("ledgerId", commit.ledgerId ?: JSONObject.NULL)
                    .put("mealIds", JSONArray(commit.mealIds))
                    .toString()
                buildString {
                    append(commit.message)
                    if (commit.alerts.isNotEmpty()) append(commit.alerts.joinToString("；", prefix = "；"))
                }
            }
            "schedule" -> {
                val p = json.decodeFromString<ChatSchedulePayload>(action.payload)
                when (p.kind) {
                    "DAY_MAP" -> scheduleRepository.addException(
                        ScheduleExceptionEntity(
                            date = p.date, type = "DAY_MAP", mappedDayOfWeek = p.mappedWeekday,
                            note = p.note.ifBlank { "调休补课" }
                        )
                    )
                    "HOLIDAY" -> scheduleRepository.addException(
                        ScheduleExceptionEntity(date = p.date, type = "DAY_MAP", mappedDayOfWeek = 0, note = p.note.ifBlank { "放假" })
                    )
                    "CANCEL" -> scheduleRepository.addException(
                        ScheduleExceptionEntity(date = p.date, type = "CANCEL", name = p.courseName, note = p.note.ifBlank { "停课" })
                    )
                    "MOVE" -> scheduleRepository.addException(
                        ScheduleExceptionEntity(
                            date = p.date, type = "MOVE", name = p.courseName,
                            startSlot = p.startSlot, endSlot = p.endSlot,
                            teacher = p.teacher, location = p.location, note = p.note
                        )
                    )
                    "SWAP_DATE" -> {
                        scheduleRepository.addException(
                            ScheduleExceptionEntity(date = p.date, type = "CANCEL", name = p.courseName, note = "换天到 ${p.targetDate}")
                        )
                        scheduleRepository.addException(
                            ScheduleExceptionEntity(
                                date = p.targetDate, type = "ADD", name = p.courseName,
                                startSlot = p.startSlot, endSlot = p.endSlot,
                                teacher = p.teacher, location = p.location,
                                note = p.note.ifBlank { "换天补课" }
                            )
                        )
                    }
                    "ADD" -> scheduleRepository.addException(
                        ScheduleExceptionEntity(
                            date = p.date, type = "ADD", name = p.courseName,
                            startSlot = p.startSlot, endSlot = p.endSlot,
                            teacher = p.teacher, location = p.location, note = p.note
                        )
                    )
                }
                "课表已调整：${action.summary}"
            }
            "todo" -> {
                val p = json.decodeFromString<ChatTodoPayload>(action.payload)
                todoRepository.add(
                    TodoEntity(
                        title = p.title,
                        detail = p.detail,
                        dueDate = p.dueDate,
                        courseName = p.courseName,
                        priority = p.priority,
                        source = "ai"
                    )
                )
                "已记到待办：${p.title}"
            }
            "countdown" -> {
                val p = json.decodeFromString<ChatCountdownPayload>(action.payload)
                countdownRepository.add(
                    CountdownEntity(
                        title = p.title,
                        date = p.date,
                        type = if (p.type == "anniversary") "anniversary" else "countdown",
                        note = p.note,
                        repeatYearly = p.repeatYearly
                    )
                )
                "已记到${if (p.type == "anniversary") "纪念日" else "倒数日"}：${p.title}"
            }
            else -> error("未知动作类型")
        }
        actionRepository.update(action.copy(status = "done", result = resultText))
        AppLogger.i("ChatAction", "已执行：${action.type} · ${action.summary}")
        message
    }.onFailure {
        AppLogger.e("ChatAction", "执行失败：${action.type} ${action.summary}", it)
        runCatching { actionRepository.update(action.copy(status = "failed")) }
    }

    /** 用户说“不对/不是/改一下”时，撤掉上一条已自动写入的饮食和账本记录。 */
    suspend fun undo(action: ChatActionEntity): Result<String> = runCatching {
        if (action.type != "quick_record" || action.status != "done") {
            error("上一条不是已经写入的饮食/账本记录")
        }
        if (action.result.isBlank()) {
            // 兼容 1.3.0 及以前写入、没有 result 编号的动作：
            // 只在今天、且旧动作原文里出现过的 AI速记食物，加上同一时间附近的 AI 账本记录，做一次保守撤回。
            val today = DateUtils.todayKey()
            val oldMeals = foodRepository.getAllMeals(today, today)
                .filter { it.note == "AI速记" && it.foodName.isNotBlank() && action.sourceText.contains(it.foodName) }
                .sortedByDescending { it.id }
                .take(1)
            val oldTx = ledgerRepository.getBetween(0, Long.MAX_VALUE)
                .filter { it.source == "ai" && kotlin.math.abs(it.time - action.createdAt) < 10 * 60_000L }
                .sortedByDescending { it.time }
                .take(1)
            if (oldMeals.isEmpty() && oldTx.isEmpty()) {
                error("这条是旧版本写入的，找不到可撤回的记录，去账本或饮食里手动删一下")
            }
            oldMeals.forEach { foodRepository.deleteMeal(it) }
            oldTx.forEach { ledgerRepository.delete(it) }
            actionRepository.update(action.copy(status = "reverted"))
            return Result.success("已撤掉旧版本写入的${oldMeals.size}条饮食和${oldTx.size}条账本记录")
        }
        val obj = JSONObject(action.result)
        val ledgerId = if (obj.isNull("ledgerId")) null else obj.optLong("ledgerId").takeIf { it > 0 }
        val mealIds = obj.optJSONArray("mealIds")?.let { arr ->
            (0 until arr.length()).mapNotNull { i -> arr.optLong(i).takeIf { it > 0 } }
        } ?: emptyList()
        ledgerId?.let { ledgerRepository.deleteById(it) }
        mealIds.forEach { foodRepository.deleteMealById(it) }
        actionRepository.update(action.copy(status = "reverted"))
        val parts = buildList {
            if (ledgerId != null) add("账本")
            if (mealIds.isNotEmpty()) add("饮食")
        }
        AppLogger.i("ChatAction", "已撤回上一条：${action.summary}")
        "已撤掉刚才那条${parts.joinToString("和")}记录"
    }.onFailure {
        AppLogger.w("ChatAction", "撤回失败：${it.message}")
    }

    suspend fun reject(action: ChatActionEntity) {
        actionRepository.update(action.copy(status = "rejected"))
    }
}
