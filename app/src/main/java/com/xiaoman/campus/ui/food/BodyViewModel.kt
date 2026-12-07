package com.xiaoman.campus.ui.food

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.AppSettings
import com.xiaoman.campus.data.DateUtils
import com.xiaoman.campus.data.HealthAdvisor
import com.xiaoman.campus.data.HealthReport
import com.xiaoman.campus.data.body.BodyCalculator
import com.xiaoman.campus.data.body.BodyTargets
import com.xiaoman.campus.data.db.MealEntryEntity
import com.xiaoman.campus.data.db.SupplementLogEntity
import com.xiaoman.campus.data.db.WaterLogEntity
import com.xiaoman.campus.data.model.NutrientStatus
import com.xiaoman.campus.data.model.Nutrition
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class BodyUiState(
    val settings: AppSettings = AppSettings(),
    val meals: List<MealEntryEntity> = emptyList(),
    val weekMeals: List<MealEntryEntity> = emptyList(),
    val nutrition: Nutrition = Nutrition.ZERO,
    val statuses: List<NutrientStatus> = emptyList(),
    val health: HealthReport = HealthReport(0, "—", "今天还没记录饮食", emptyList()),
    val waterMl: Int = 0,
    val bodyTargets: BodyTargets = BodyTargets(),
    val supplements: List<SupplementLogEntity> = emptyList()
) {
    val weekKcal: Map<Int, Double>
        get() {
            val today = LocalDate.now()
            val map = mutableMapOf<Int, Double>()
            for (i in 0..6) {
                val date = today.minusDays((6 - i).toLong())
                val kcal = weekMeals.filter { it.date == date.toString() }.sumOf { it.kcal }
                map[i + 1] = kcal
            }
            return map
        }
    val weekLabels: List<String>
        get() {
            val today = LocalDate.now()
            return (0..6).map {
                val d = today.minusDays((6 - it).toLong())
                "${d.monthValue}/${d.dayOfMonth}"
            }
        }
    val weekAverage: Double
        get() {
            val days = (1..7).count { (weekKcal[it] ?: 0.0) > 0 }
            return if (days == 0) 0.0 else weekKcal.values.sum() / days
        }
}

class BodyViewModel(private val container: AppContainer) : ViewModel() {
    private val repo = container.foodRepository
    private val today = DateUtils.todayKey()
    private val meals = repo.meals(today)
    private val weekMeals = repo.mealsBetween(LocalDate.now().minusDays(6).toString(), today)
    private val water = container.db.waterDao().observeByDate(today)
    private val supplements = container.supplementRepository.today()

    val state = combine(
        container.settingsStore.flow,
        meals,
        weekMeals,
        water,
        supplements
    ) { settings, mealList, weekList, waterList, supplementList ->
        val nutrition = repo.summarize(mealList)
        val targets = BodyCalculator.targets(settings)
        BodyUiState(
            settings = settings,
            meals = mealList,
            weekMeals = weekList,
            nutrition = nutrition,
            statuses = repo.statuses(mealList, targets.kcal, targets.protein, targets.carbs, targets.fat),
            health = HealthAdvisor.report(mealList, nutrition, targets.kcal),
            waterMl = waterList.sumOf { it.ml },
            bodyTargets = targets,
            supplements = supplementList
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BodyUiState())

    fun addWater(ml: Int) {
        viewModelScope.launch {
            container.db.waterDao().insert(WaterLogEntity(date = today, ml = ml))
        }
    }

    fun resetWater() {
        viewModelScope.launch {
            container.db.waterDao().clearByDate(today)
        }
    }

    fun addSupplement(name: String, dosage: String = "") {
        viewModelScope.launch { container.supplementRepository.add(name, dosage) }
    }

    fun deleteSupplement(item: SupplementLogEntity) {
        viewModelScope.launch { container.supplementRepository.delete(item) }
    }
}
