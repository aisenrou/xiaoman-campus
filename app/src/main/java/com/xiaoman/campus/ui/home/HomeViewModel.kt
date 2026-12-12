package com.xiaoman.campus.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.AppSettings
import com.xiaoman.campus.data.DateUtils
import com.xiaoman.campus.data.FoodRepository
import com.xiaoman.campus.data.HealthAdvisor
import com.xiaoman.campus.data.HealthReport
import com.xiaoman.campus.data.body.BodyCalculator
import com.xiaoman.campus.data.body.BodyTargets
import com.xiaoman.campus.data.MonthSummary
import com.xiaoman.campus.data.db.ChatMessageEntity
import com.xiaoman.campus.data.db.CourseEntity
import com.xiaoman.campus.data.db.MealEntryEntity
import com.xiaoman.campus.data.model.Nutrition
import com.xiaoman.campus.data.model.NutrientStatus
import com.xiaoman.campus.data.schedule.SectionTimes
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

data class HomeUiState(
    val settings: AppSettings = AppSettings(),
    val summary: MonthSummary = MonthSummary(),
    val todayExpense: Double = 0.0,
    val meals: List<MealEntryEntity> = emptyList(),
    val nutrition: Nutrition = Nutrition.ZERO,
    val statuses: List<NutrientStatus> = emptyList(),
    val health: HealthReport = HealthReport(0, "—", "今天还没记录饮食", emptyList()),
    val todayCourses: List<CourseEntity> = emptyList(),
    val focusCourse: CourseEntity? = null,
    val focusOngoing: Boolean = false,
    val latestMessage: ChatMessageEntity? = null,
    val week: Int = 1,
    val budget: Double = 0.0,
    val remaining: Double = 0.0,
    val dailyAllowance: Double = 0.0,
    val allowanceReceived: Boolean = false,
    val bodyTargets: BodyTargets = BodyTargets()
) {
    val greeting: String get() = DateUtils.greeting()
    val todayLabel: String get() = "${DateUtils.cnDate(LocalDate.now())} · ${DateUtils.weekdayCn(LocalDate.now())}"
    val monthLabel: String get() = "${LocalDate.now().monthValue}月"
    val calorieTarget: Double get() = bodyTargets.kcal
}

class HomeViewModel(private val container: AppContainer) : ViewModel() {

    private val settings = container.settingsStore.flow
    private val transactions = container.ledgerRepository.observeMonth(DateUtils.monthKey())
    private val meals = container.foodRepository.meals(DateUtils.todayKey())
    private val schedule = combine(
        container.scheduleRepository.courses(),
        container.scheduleRepository.exceptions()
    ) { courses, exceptions -> courses to exceptions }
    private val chats = container.chatRepository.messages()

    val weather = container.weatherRepository.state

    val state = combine(settings, transactions, meals, schedule, chats) { s, tx, mealList, scheduleData, chatList ->
        val summary = container.ledgerRepository.summarize(tx)
        val todayStart = DateUtils.startOfDayMillis()
        val todayExpense = tx.filter { it.type == "expense" && it.time >= todayStart }.sumOf { it.amount }
        val week = DateUtils.currentWeek(s.semesterStart, s.totalWeeks)
        val todayCourses = container.scheduleRepository.effectiveTodayCourses(
            scheduleData.first, scheduleData.second, s.semesterStart, s.totalWeeks
        )
        val now = LocalTime.now()
        var ongoing = false
        val focus = todayCourses.firstOrNull { c ->
            val start = runCatching {
                LocalTime.parse(SectionTimes.sections.getOrNull(c.startSlot - 1)?.start ?: "08:00")
            }.getOrDefault(LocalTime.MIDNIGHT)
            val end = runCatching {
                LocalTime.parse(SectionTimes.sections.getOrNull(c.endSlot - 1)?.end ?: "09:40")
            }.getOrDefault(LocalTime.MAX)
            if (now in start..end) ongoing = true
            end.isAfter(now)
        }
        val targets = BodyCalculator.targets(s)
        val nutrition = container.foodRepository.summarize(mealList)
        val statuses = container.foodRepository.statuses(mealList, targets.kcal, targets.protein, targets.carbs, targets.fat)
        val health = HealthAdvisor.report(mealList, nutrition, targets.kcal)
        val budget = if (s.monthlyBudget > 0) s.monthlyBudget else s.monthAllowance
        val remaining = (budget - summary.expense).coerceAtLeast(0.0)
        val daysLeft = (LocalDate.now().lengthOfMonth() - LocalDate.now().dayOfMonth + 1).coerceAtLeast(1)
        HomeUiState(
            settings = s,
            summary = summary,
            todayExpense = todayExpense,
            meals = mealList,
            nutrition = nutrition,
            statuses = statuses,
            health = health,
            todayCourses = todayCourses,
            focusCourse = focus,
            focusOngoing = ongoing && focus != null,
            latestMessage = chatList.lastOrNull { it.role == "assistant" },
            week = week,
            budget = budget,
            remaining = remaining,
            dailyAllowance = remaining / daysLeft,
            allowanceReceived = tx.any { it.type == "income" && it.category == "赈灾粮" },
            bodyTargets = targets
        )
    }.flowOn(kotlinx.coroutines.Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState(settings = AppSettings()))

    fun refreshAllowance() {
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            container.ledgerRepository.ensureMonthlyAllowance()
        }
    }

    fun refreshWeather() {
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            container.weatherRepository.ensureFresh()
        }
    }
}
