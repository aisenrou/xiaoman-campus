package com.xiaoman.campus.ui.food

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.AppLogger
import com.xiaoman.campus.data.AppSettings
import com.xiaoman.campus.data.DateUtils
import com.xiaoman.campus.data.FoodRepository
import com.xiaoman.campus.data.HealthAdvisor
import com.xiaoman.campus.data.body.BodyCalculator
import com.xiaoman.campus.data.body.BodyTargets
import com.xiaoman.campus.data.HealthReport
import com.xiaoman.campus.data.db.CustomFoodEntity
import com.xiaoman.campus.data.db.MealEntryEntity
import com.xiaoman.campus.data.model.FoodItem
import com.xiaoman.campus.data.model.MealType
import com.xiaoman.campus.data.model.NutrientStatus
import com.xiaoman.campus.data.model.Nutrition
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class FoodUiState(
    val settings: AppSettings = AppSettings(),
    val date: String = DateUtils.todayKey(),
    val meals: List<MealEntryEntity> = emptyList(),
    val nutrition: Nutrition = Nutrition.ZERO,
    val statuses: List<NutrientStatus> = emptyList(),
    val health: HealthReport = HealthReport(0, "—", "今天还没记录饮食", emptyList()),
    val allFoods: List<FoodItem> = emptyList(),
    val customFoods: List<CustomFoodEntity> = emptyList(),
    val bodyTargets: BodyTargets = BodyTargets()
) {
    val isToday: Boolean get() = date == DateUtils.todayKey()
    val dateObj: LocalDate get() = runCatching { LocalDate.parse(date) }.getOrDefault(LocalDate.now())
}

@OptIn(ExperimentalCoroutinesApi::class)
class FoodViewModel(private val container: AppContainer) : ViewModel() {
    private val repo = container.foodRepository
    private val date = MutableStateFlow(DateUtils.todayKey())
    private val settings = container.settingsStore.flow
    private val meals = date.flatMapLatest { repo.meals(it) }
    private val builtin = repo.builtin
    private val custom = repo.customFoods()
    val alerts = MutableSharedFlow<List<String>>(extraBufferCapacity = 2)

    val state = combine(settings, date, meals, builtin, custom) { s, d, mealList, foodList, customList ->
        val nutrition = repo.summarize(mealList)
        val targets = BodyCalculator.targets(s)
        FoodUiState(
            settings = s,
            date = d,
            meals = mealList,
            nutrition = nutrition,
            statuses = repo.statuses(mealList, targets.kcal, targets.protein, targets.carbs, targets.fat),
            health = HealthAdvisor.report(mealList, nutrition, targets.kcal),
            allFoods = foodList + customList.map { repo.customToFoodItem(it) },
            customFoods = customList,
            bodyTargets = targets
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FoodUiState())

    fun shiftDate(days: Int) {
        val d = LocalDate.parse(date.value).plusDays(days.toLong())
        if (d.isAfter(LocalDate.now())) return
        date.value = d.toString()
    }

    fun goToday() { date.value = DateUtils.todayKey() }

    fun addMeal(food: FoodItem, grams: Double, mealType: MealType) {
        viewModelScope.launch {
            val d = date.value
            val before = repo.getMeals(d)
            repo.addMeal(food, grams, mealType, d)
            val after = repo.getMeals(d)
            val s = container.settingsStore.current()
            if (s.vitaminAlertsEnabled) {
                val t = BodyCalculator.targets(s)
                val messages = repo.newAlerts(after, before, t.kcal, t.protein, t.carbs, t.fat)
                if (messages.isNotEmpty()) alerts.tryEmit(messages)
            }
        }
    }

    fun deleteMeal(entry: MealEntryEntity) {
        viewModelScope.launch { repo.deleteMeal(entry) }
    }

    fun updateGrams(entry: MealEntryEntity, grams: Double) {
        viewModelScope.launch {
            if (grams <= 0) return@launch
            val ratio = grams / entry.grams.coerceAtLeast(0.01)
            val updated = entry.copy(
                grams = grams,
                kcal = entry.kcal * ratio,
                protein = entry.protein * ratio,
                fat = entry.fat * ratio,
                carbs = entry.carbs * ratio,
                sugar = entry.sugar * ratio,
                sodium = entry.sodium * ratio,
                fiber = entry.fiber * ratio,
                va = entry.va * ratio,
                vc = entry.vc * ratio,
                ve = entry.ve * ratio,
                vb1 = entry.vb1 * ratio,
                vb2 = entry.vb2 * ratio,
                calcium = entry.calcium * ratio,
                iron = entry.iron * ratio,
                zinc = entry.zinc * ratio,
                potassium = entry.potassium * ratio
            )
            repo.updateMeal(updated)
        }
    }

    fun saveCustom(food: FoodItem, onDone: (() -> Unit)? = null) {
        viewModelScope.launch {
            repo.saveCustom(food)
            AppLogger.i("Food", "新增自定义食物：${food.name}")
            onDone?.invoke()
        }
    }

    fun deleteCustom(entity: CustomFoodEntity) {
        viewModelScope.launch { repo.deleteCustom(entity) }
    }

    fun searchFoods(query: String, category: String): List<FoodItem> =
        repo.search(state.value.allFoods, query, category)
}
