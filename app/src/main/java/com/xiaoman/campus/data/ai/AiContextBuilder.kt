package com.xiaoman.campus.data.ai

import com.xiaoman.campus.data.AppSettings
import com.xiaoman.campus.data.CountdownRepository
import com.xiaoman.campus.data.DateUtils
import com.xiaoman.campus.data.FoodRepository
import com.xiaoman.campus.data.JournalRepository
import com.xiaoman.campus.data.LedgerRepository
import com.xiaoman.campus.data.MemoryRepository
import com.xiaoman.campus.data.MoneyUtils
import com.xiaoman.campus.data.ScheduleRepository
import com.xiaoman.campus.data.SocialLedgerRepository
import com.xiaoman.campus.data.SupplementRepository
import com.xiaoman.campus.data.TodoRepository
import com.xiaoman.campus.data.XiaomanDiaryRepository
import com.xiaoman.campus.data.body.BodyCalculator
import com.xiaoman.campus.data.model.NutrientTargets
import com.xiaoman.campus.data.pomodoro.PomodoroManager
import com.xiaoman.campus.data.pomodoro.PomodoroPhase
import com.xiaoman.campus.data.pomodoro.PomodoroRepository
import com.xiaoman.campus.data.schedule.SectionTimes
import com.xiaoman.campus.data.weather.WeatherRepository
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

class AiContextBuilder(
    private val ledgerRepository: LedgerRepository,
    private val foodRepository: FoodRepository,
    private val journalRepository: JournalRepository,
    private val scheduleRepository: ScheduleRepository,
    private val memoryRepository: MemoryRepository,
    private val weatherRepository: WeatherRepository,
    private val todoRepository: TodoRepository,
    private val pomodoroRepository: PomodoroRepository,
    private val pomodoroManager: PomodoroManager,
    private val xiaomanDiaryRepository: XiaomanDiaryRepository,
    private val supplementRepository: SupplementRepository,
    private val socialLedgerRepository: SocialLedgerRepository,
    private val countdownRepository: CountdownRepository,
    private val healthRepository: com.xiaoman.campus.data.health.HealthConnectRepository
) {
    suspend fun build(settings: AppSettings, query: String = ""): String = runCatching {
        val now = LocalDateTime.now()
        val today = LocalDate.now()
        val tomorrow = today.plusDays(1)
        val week = DateUtils.currentWeek(settings.semesterStart, settings.totalWeeks)
        val month = DateUtils.monthKey()
        val (ms, me) = DateUtils.monthRange(month)
        val transactions = ledgerRepository.getBetween(ms, me)
        val summary = ledgerRepository.summarize(transactions)
        val todayStart = DateUtils.startOfDayMillis(today)
        val todayExpense = transactions.filter { it.time >= todayStart && it.type == "expense" }.sumOf { it.amount }
        val meals = foodRepository.getMeals(today.toString())
        val nutrition = foodRepository.summarize(meals)
        val yesterday = today.minusDays(1)
        val yesterdayStart = DateUtils.startOfDayMillis(yesterday)
        val yesterdayExpense = transactions.filter {
            it.time in yesterdayStart until todayStart && it.type == "expense"
        }.sumOf { it.amount }
        val yesterdayMeals = foodRepository.getMeals(yesterday.toString())
        val supplements = supplementRepository.getAll().filter { it.date == today.toString() }
        val socialItems = socialLedgerRepository.getAll().take(8)
        val bodyTargets = BodyCalculator.targets(settings)
        val statuses = NutrientTargets.statuses(
            nutrition,
            calorieTarget = bodyTargets.kcal,
            proteinTarget = bodyTargets.protein,
            carbTarget = bodyTargets.carbs,
            fatTarget = bodyTargets.fat
        )
        val courses = scheduleRepository.getAll()
        val exceptions = scheduleRepository.getExceptions()
        val todayCourses = scheduleRepository.effectiveCoursesForDate(today, courses, exceptions, settings.semesterStart, settings.totalWeeks)
        val tomorrowCourses = scheduleRepository.effectiveCoursesForDate(tomorrow, courses, exceptions, settings.semesterStart, settings.totalWeeks)
        val todayExceptions = exceptions.filter { it.date == today.toString() }
        val diaries = journalRepository.getAllDiaries()
        val weather = weatherRepository.state.value.data
        // 健康数据仍是实验功能，只在开发者模式下参与上下文，避免普通用户被不可用数据误导。
        val health = if (settings.developerMode) healthRepository.effectiveSnapshot() else null
        val memoryLimit = when (settings.memoryLevel) {
            "full" -> 20
            "digest" -> 5
            else -> 9
        }
        val pendingTodos = todoRepository.pending()
            .sortedWith(compareBy({ it.dueDate.ifBlank { "9999-12-31" } }, { if (it.priority == "high") 0 else 1 }))
            .take(5)
        val countdowns = countdownRepository.getAll()
            .sortedWith(compareBy({ it.pinned.not() }, { it.date }))
            .take(6)
        val focusToday = pomodoroRepository.getAll().filter {
            it.startedAt >= todayStart && it.startedAt < todayStart + 86_400_000L
        }
        val focusMinutes = focusToday.sumOf { it.actualSeconds } / 60
        val activeFocus = pomodoroManager.state.value

        val dataSnapshot = buildString {
            append("今日支出 ${MoneyUtils.formatShort(todayExpense)} 元，本月支出 ${MoneyUtils.formatShort(summary.expense)} 元；")
            if (meals.isNotEmpty()) {
                append("吃了 ${meals.joinToString("、") { it.foodName }.take(80)}，约 ${nutrition.kcal.toInt()} kcal；")
            }
            if (todayCourses.isNotEmpty()) {
                append("课程 ${todayCourses.joinToString("、") { it.name }.take(80)}；")
            }
            if (supplements.isNotEmpty()) append("补剂 ${supplements.joinToString("、") { it.name }.take(40)}；")
            append("专注 $focusMinutes 分钟；")
            val bodyTargets = BodyCalculator.targets(settings)
            if (bodyTargets.hasProfile) {
                append("身高 ${settings.heightCm.toInt()}cm，体重 ${String.format("%.1f", settings.weightKg)}kg；")
            }
            if (weather != null) {
                append("天气 ${weather.city}${weather.condition}${weather.temperature.toInt()}°C；")
            }
            if (pendingTodos.isNotEmpty()) {
                append("待办 ${pendingTodos.size} 件；")
            }
        }
        if (dataSnapshot.isNotBlank()) {
            memoryRepository.upsertDailySnapshot(today.toString(), dataSnapshot)
        }
        val memories = memoryRepository.relevant(query, memoryLimit)
        val memoryBlock = memoryRepository.buildContext(memories)

        val weekStartMillis = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val weekExpense = transactions.filter { it.type == "expense" && it.time >= weekStartMillis }.sumOf { it.amount }
        val recentExpenses = transactions.filter { it.type == "expense" }.sortedByDescending { it.time }.take(3).map {
            "${it.category}${if (it.note.isNotBlank()) "·${it.note.take(10)}" else ""} ${MoneyUtils.formatShort(it.amount)}元"
        }

        val hour = now.hour
        val period = when (hour) {
            in 5..8 -> "清晨"
            in 9..11 -> "上午"
            in 12..13 -> "中午"
            in 14..17 -> "下午"
            in 18..22 -> "晚上"
            else -> "深夜"
        }
        buildString {
            appendLine("[校园上下文]")
            appendLine("现在：${now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd EEEE HH:mm", Locale.CHINA))}（24 小时制，$period ${hour}点${now.minute}分），第${week}周")
            appendLine("时间提醒：${period}不是深夜，不要在这个点催用户睡觉；只有 23:00 以后才适合提“该睡了”。")
            appendLine("用户昵称：${settings.userNickname}")
            val bodyTargets = BodyCalculator.targets(settings)
            if (bodyTargets.hasProfile) {
                appendLine(
                    "身体档案：身高 ${settings.heightCm.toInt()}cm，体重 ${String.format("%.1f", settings.weightKg)}kg，" +
                        "年龄 ${settings.age.coerceAtLeast(1)}，${if (settings.gender == "female") "女" else "男"}，" +
                        "活动量 ${when (settings.activityLevel) { "low" -> "久坐"; "high" -> "运动多"; else -> "正常" }}，" +
                        "BMI ${String.format("%.1f", bodyTargets.bmi)}；建议每天约 ${bodyTargets.kcal.toInt()} kcal、" +
                        "蛋白 ${bodyTargets.protein.toInt()}g、碳水 ${bodyTargets.carbs.toInt()}g、脂肪 ${bodyTargets.fat.toInt()}g；" +
                        "每日微量参考：钙 ${BodyCalculator.microTargets(settings).calcium.toInt()}mg、铁 ${BodyCalculator.microTargets(settings).iron.toInt()}mg、" +
                        "锌 ${BodyCalculator.microTargets(settings).zinc.toInt()}mg、维生素C ${BodyCalculator.microTargets(settings).vc.toInt()}mg、" +
                        "维生素A ${BodyCalculator.microTargets(settings).va.toInt()}μg、钾 ${BodyCalculator.microTargets(settings).potassium.toInt()}mg"
                )
            } else {
                appendLine("身体档案：还没填身高体重年龄，热量目标先用 ${settings.calorieTarget.toInt()} kcal 的默认值")
            }
            if (weather != null) {
                appendLine(
                    "天气：${weather.city} ${weather.condition} ${weather.temperature.toInt()}°C，体感 ${weather.apparent.toInt()}°C，" +
                        "降水概率 ${weather.rainProbability}%" + (weather.umbrellaHint?.let { "，$it" } ?: "")
                )
            } else {
                appendLine("天气：用户还没设置城市")
            }
            if (health != null && health.hasAny) {
                val source = if (health.source == "manual") "用户从健康 App 截图识别或手动录入" else "Health Connect"
                appendLine("健康数据（$source，记录于 ${health.dateLabel()}）：${health.summaryText()}")
                appendLine("这些数据可以自然参考，比如聊到睡眠、走路、心率时提一句；不要逐条播报，也不要做医疗诊断。")
            }
            if (transactions.isNotEmpty()) {
                appendLine(
                    "本月支出：${MoneyUtils.formatShort(summary.expense)} 元" +
                        if (settings.monthlyBudget > 0) "，预算 ${MoneyUtils.formatShort(settings.monthlyBudget)}，剩余 ${MoneyUtils.formatShort((settings.monthlyBudget - summary.expense).coerceAtLeast(0.0))}" else ""
                )
                appendLine("本周支出：${MoneyUtils.formatShort(weekExpense)} 元；今日支出：${MoneyUtils.formatShort(todayExpense)} 元")
                summary.byCategory.take(2).forEach { (cat, amount) ->
                    appendLine("本月${cat}：${MoneyUtils.formatShort(amount)} 元")
                }
                if (recentExpenses.isNotEmpty()) {
                    appendLine("最近几笔：" + recentExpenses.joinToString("；"))
                }
            }
            if (meals.isNotEmpty()) {
                val byType = meals.groupBy { it.mealType }
                val mealDesc = byType.entries.joinToString("；") { (type, list) ->
                    "$type ${list.joinToString("、") { it.foodName }}"
                }
                appendLine("今天吃了：$mealDesc")
                appendLine("今日摄入约 ${nutrition.kcal.toInt()} kcal，蛋白质 ${nutrition.protein.toInt()}g，钠 ${nutrition.sodium.toInt()}mg")
                statuses.filter { it.overLimit }.forEach {
                    if (it.def.key in listOf("sodium", "sugar", "fat", "kcal")) {
                        appendLine("${it.def.label}偏高：${it.display()}")
                    }
                }
                statuses.filter { it.reached && !it.def.limit }.take(3).forEach {
                    appendLine("${it.def.label}已达标：${it.display()}")
                }
            }
            if (supplements.isNotEmpty()) {
                appendLine("今天补剂：${supplements.joinToString("、") { it.name + if (it.dosage.isBlank()) "" else " ${it.dosage}" }}")
            }
            if (socialItems.isNotEmpty()) {
                val given = socialItems.filter { it.type == "gift" && it.direction == "out" }.sumOf { it.amount }
                val received = socialItems.filter { it.type == "gift" && it.direction == "in" }.sumOf { it.amount }
                val aa = socialItems.filter { it.type == "aa" }.sumOf { it.share }
                appendLine("人情账（不计入普通账本）：我给出 ${MoneyUtils.formatShort(given)} 元，收到 ${MoneyUtils.formatShort(received)} 元，AA 我这份 ${MoneyUtils.formatShort(aa)} 元")
            }
            if (yesterdayExpense > 0 || yesterdayMeals.isNotEmpty()) {
                appendLine(
                    "昨天：" + (if (yesterdayExpense > 0) "支出 ${MoneyUtils.formatShort(yesterdayExpense)} 元" else "没记账") +
                        if (yesterdayMeals.isNotEmpty()) {
                            "；吃了 " + yesterdayMeals.joinToString("、") { it.foodName }.take(60)
                        } else "；没记饮食"
                )
            }
            if (todayExceptions.isNotEmpty()) {
                appendLine("今天课表有临时调整：${todayExceptions.joinToString("；") { exceptionText(it) }}")
            }
            if (todayCourses.isNotEmpty()) {
                appendLine("今天实际课程：" + todayCourses.joinToString("；") {
                    "${it.name} 第${it.startSlot}-${it.endSlot}节" +
                        (if (it.location.isNotBlank()) "@${it.location}" else "")
                })
            } else {
                appendLine("今天没课")
            }
            if (tomorrowCourses.isNotEmpty()) {
                appendLine(
                    "明天课程：" + tomorrowCourses.joinToString("；") {
                        "${it.name} 第${it.startSlot}节" + (if (it.location.isNotBlank()) "@${it.location}" else "")
                    }.take(160)
                )
            }
            if (pendingTodos.isNotEmpty()) {
                appendLine("待办：" + pendingTodos.joinToString("；") {
                    it.title + if (it.dueDate.isNotBlank()) "（${it.dueDate}）" else ""
                })
            }
            if (countdowns.isNotEmpty()) {
                appendLine("倒数日/纪念日：" + countdowns.joinToString("；") {
                    val target = runCatching { LocalDate.parse(it.date) }.getOrNull()
                    val days = target?.let { d -> ChronoUnit.DAYS.between(today, d) }
                    val label = if (it.type == "anniversary") "纪念日" else "倒数"
                    val dayText = when {
                        days == null -> ""
                        days >= 0 -> "，还有 $days 天"
                        else -> "，已过去 ${-days} 天"
                    }
                    "${it.title}（$label ${it.date}$dayText）"
                })
            }
            if (focusMinutes > 0 || activeFocus.isRunning) {
                appendLine(
                    "专注：今天已专注 $focusMinutes 分钟，${focusToday.size} 次" +
                        if (activeFocus.isRunning) {
                            "；正在${if (activeFocus.phase == PomodoroPhase.FOCUS) "专注" else "休息"}「${activeFocus.task}」，剩余 ${activeFocus.remainingText}" +
                                if (activeFocus.interruptions > 0) "，离开过 ${activeFocus.interruptions} 次" else ""
                        } else ""
                )
            }
            val latestDiary = diaries.maxByOrNull { it.updatedAt }
            if (latestDiary != null) {
                appendLine("最近日记：${latestDiary.date} 心情${latestDiary.mood}" + if (latestDiary.title.isNotBlank()) "「${latestDiary.title.take(16)}」" else "")
            }
            if (memoryBlock.isNotBlank()) {
                appendLine()
                append(memoryBlock)
            }
            if (settings.maxMode) {
                val xiaomanDiaries = xiaomanDiaryRepository.getAll()
                if (xiaomanDiaries.isNotEmpty()) {
                    appendLine()
                    appendLine("[小满的日记]")
                    var budget = 9000
                    xiaomanDiaries.forEach { diary ->
                        if (budget <= 0) return@forEach
                        val content = diary.content.take(600)
                        appendLine("${diary.date}：$content")
                        budget -= content.length + 12
                    }
                    appendLine("这些是你自己写下的日记，聊天时可以自然想起来，但不要逐条复述，也不要说“日记里写着”。")
                }
            }
        }
    }.getOrElse {
        AppLoggerProxy.warn("构建校园上下文失败：${it.message}")
        ""
    }

    private fun exceptionText(e: com.xiaoman.campus.data.db.ScheduleExceptionEntity): String = when (e.type) {
        "DAY_MAP" -> if (e.mappedDayOfWeek == 0) "放假" else "按周${"一二三四五六日".getOrNull(e.mappedDayOfWeek - 1) ?: ""}课表"
        "CANCEL" -> "${e.name.ifBlank { "全部课程" }}停课"
        "MOVE" -> "${e.name}调到第${e.startSlot}-${e.endSlot}节"
        "ADD" -> "加课${e.name}"
        else -> e.type
    }
}

/** 避免 data 包直接依赖日志对象的命名冲突 */
private object AppLoggerProxy {
    fun warn(message: String) = com.xiaoman.campus.data.AppLogger.w("AIContext", message)
}
