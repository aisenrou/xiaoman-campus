package com.xiaoman.campus.data

import android.content.Context
import com.xiaoman.campus.data.db.CustomFoodDao
import com.xiaoman.campus.data.db.CustomFoodEntity
import com.xiaoman.campus.data.db.MealDao
import com.xiaoman.campus.data.db.MealEntryEntity
import com.xiaoman.campus.data.food.LocalFoodExtras
import com.xiaoman.campus.data.model.FOOD_CATEGORIES
import com.xiaoman.campus.data.model.FoodDb
import com.xiaoman.campus.data.model.FoodItem
import com.xiaoman.campus.data.model.FoodNutrients
import com.xiaoman.campus.data.model.MealType
import com.xiaoman.campus.data.model.NutrientStatus
import com.xiaoman.campus.data.model.NutrientTargets
import com.xiaoman.campus.data.model.Nutrition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

class FoodRepository(
    private val context: Context,
    private val mealDao: MealDao,
    private val customDao: CustomFoodDao
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val _builtin = MutableStateFlow<List<FoodItem>>(emptyList())
    val builtin: StateFlow<List<FoodItem>> = _builtin.asStateFlow()

    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    suspend fun loadBuiltin() {
        if (_loaded.value) return
        withContext(Dispatchers.IO) {
            runCatching {
                val all = mutableListOf<FoodItem>()
                listOf("foods.json", "brand_foods.json").forEach { asset ->
                    runCatching {
                        val text = context.assets.open(asset).bufferedReader().use { it.readText() }
                        val db = json.decodeFromString<FoodDb>(text)
                        all.addAll(db.items)
                    }.onFailure { AppLogger.w("FoodDB", "$asset 加载失败：${it.message}") }
                }
                all.addAll(LocalFoodExtras.build())
                val merged = all.distinctBy { normalize(it.name) }
                _builtin.value = merged
                _loaded.value = true
                AppLogger.i("FoodDB", "本地食物库加载完成：${merged.size} 条（含扩充估算库）")
            }.onFailure {
                AppLogger.e("FoodDB", "本地食物库加载失败", it)
                _loaded.value = true
            }
        }
    }

    fun customFoods(): Flow<List<CustomFoodEntity>> = customDao.observeAll()

    suspend fun allFoods(): List<FoodItem> {
        if (!_loaded.value) loadBuiltin()
        val custom = customDao.getAll().map { it.toFoodItem() }
        return _builtin.value + custom
    }

    fun search(all: List<FoodItem>, query: String, category: String = "全部"): List<FoodItem> {
        val base = all.filter { category == "全部" || it.category == category }
        val q = query.trim().lowercase()
        if (q.isBlank()) return base.sortedWith(compareBy({ it.category }, { it.name })).take(200)
        return base.mapNotNull { item ->
            val name = item.name.lowercase()
            val aliasHit = item.aliases.any { it.lowercase().contains(q) }
            val score = when {
                name == q -> 0
                name.startsWith(q) -> 1
                item.aliases.any { it.lowercase() == q } -> 1
                name.contains(q) -> 2
                aliasHit -> 3
                item.tags.any { it.lowercase().contains(q) } -> 4
                item.category.contains(q) -> 5
                else -> -1
            }
            if (score >= 0) item to score else null
        }.sortedWith(compareBy({ it.second }, { it.first.name.length })).map { it.first }.take(80)
    }

    suspend fun matchFood(name: String, all: List<FoodItem>? = null): FoodItem? {
        val foods = all ?: allFoods()
        val q = normalize(name)
        if (q.isEmpty()) return null
        foods.firstOrNull { normalize(it.name) == q }?.let { return it }
        foods.firstOrNull { it.aliases.any { a -> normalize(a) == q } }?.let { return it }
        foods.filter { it.name.length >= 2 && (normalize(it.name).contains(q) || q.contains(normalize(it.name))) }
            .maxByOrNull { normalize(it.name).length }?.let { return it }
        foods.filter { item -> item.aliases.any { a -> a.length >= 2 && (normalize(a).contains(q) || q.contains(normalize(a))) } }
            .maxByOrNull { it.name.length }?.let { return it }
        return null
    }

    /** 从一段话里找出本地库里出现过的菜名，返回最长匹配 */
    fun findFoodsInText(text: String, all: List<FoodItem>): List<FoodItem> {
        val t = normalize(text)
        val hits = all.mapNotNull { item ->
            val names = (listOf(item.name) + item.aliases).filter { it.length >= 2 }
            val best = names.filter { t.contains(normalize(it)) }.maxByOrNull { it.length }
            if (best != null) item to best.length else null
        }
        if (hits.isEmpty()) return emptyList()
        val maxLen = hits.maxOf { it.second }
        val sorted = hits.sortedByDescending { it.second }
        val selected = mutableListOf<FoodItem>()
        var remaining = t
        for ((item, _) in sorted) {
            val names = (listOf(item.name) + item.aliases).filter { it.length >= 2 }
            val used = names.firstOrNull { remaining.contains(normalize(it)) }
            if (used != null) {
                selected.add(item)
                remaining = remaining.replace(normalize(used), "")
            }
        }
        return if (maxLen >= 2) selected else emptyList()
    }

    private fun normalize(s: String): String = s.lowercase()
        .replace(" ", "").replace("　", "")
        .replace("一份", "").replace("一碗", "").replace("一杯", "")
        .replace("米饭", if (s.contains("米饭")) "米饭" else "")

    fun nutritionFor(food: FoodItem, grams: Double): Nutrition =
        Nutrition.from(food.per100g, grams / 100.0)

    fun nutritionFor(entry: MealEntryEntity): Nutrition = Nutrition(
        entry.kcal, entry.protein, entry.fat, entry.carbs, entry.sugar, entry.sodium,
        entry.fiber, entry.va, entry.vc, entry.ve, entry.vb1, entry.vb2,
        entry.calcium, entry.iron, entry.zinc, entry.potassium
    )

    fun meals(date: String): Flow<List<MealEntryEntity>> = mealDao.observeByDate(date)
    fun mealsBetween(start: String, end: String): Flow<List<MealEntryEntity>> = mealDao.observeBetween(start, end)

    suspend fun getMeals(date: String): List<MealEntryEntity> = mealDao.getByDate(date)

    suspend fun addMeal(
        food: FoodItem,
        grams: Double,
        mealType: MealType,
        date: String,
        time: Long = System.currentTimeMillis(),
        note: String = ""
    ): MealEntryEntity {
        val n = nutritionFor(food, grams)
        val entry = MealEntryEntity(
            date = date, time = time, mealType = mealType.label, foodId = food.id,
            foodName = food.name, category = food.category, grams = grams,
            kcal = n.kcal, protein = n.protein, fat = n.fat, carbs = n.carbs, sugar = n.sugar,
            sodium = n.sodium, fiber = n.fiber, va = n.va, vc = n.vc, ve = n.ve,
            vb1 = n.vb1, vb2 = n.vb2, calcium = n.calcium, iron = n.iron, zinc = n.zinc,
            potassium = n.potassium, note = note
        )
        mealDao.insert(entry)
        AppLogger.i("Food", "记录饮食：${food.name} ${grams.toInt()}g · ${n.kcal.toInt()} kcal")
        return entry
    }

    suspend fun addMealEntry(entry: MealEntryEntity): Long = mealDao.insert(entry)

    suspend fun deleteMeal(entry: MealEntryEntity) = mealDao.delete(entry)
    suspend fun deleteMealById(id: Long) {
        mealDao.getById(id)?.let { mealDao.delete(it) }
        AppLogger.i("Food", "撤回饮食记录 #$id")
    }
    suspend fun updateMeal(entry: MealEntryEntity) = mealDao.update(entry)

    suspend fun getAllMeals(start: String = "0000-01-01", end: String = "9999-12-31"): List<MealEntryEntity> =
        mealDao.getBetween(start, end)

    suspend fun saveCustom(food: FoodItem): Long {
        val entity = CustomFoodEntity(
            name = food.name, aliases = food.aliases.joinToString(","), category = food.category,
            unit = food.unit, servingGrams = food.servingGrams,
            kcal = food.per100g.kcal, protein = food.per100g.protein, fat = food.per100g.fat,
            carbs = food.per100g.carbs, sugar = food.per100g.sugar, sodium = food.per100g.sodium,
            fiber = food.per100g.fiber, va = food.per100g.va, vc = food.per100g.vc,
            ve = food.per100g.ve, vb1 = food.per100g.vb1, vb2 = food.per100g.vb2,
            calcium = food.per100g.calcium, iron = food.per100g.iron, zinc = food.per100g.zinc,
            potassium = food.per100g.potassium
        )
        return customDao.insert(entity)
    }

    suspend fun deleteCustom(food: CustomFoodEntity) = customDao.delete(food)
    suspend fun getCustomFoods(): List<CustomFoodEntity> = customDao.getAll()
    suspend fun importCustom(list: List<CustomFoodEntity>) {
        customDao.clear(); customDao.insertAll(list)
    }

    suspend fun clearMeals() = mealDao.clear()

    suspend fun importMeals(list: List<MealEntryEntity>) {
        mealDao.clear(); mealDao.insertAll(list)
    }

    fun summarize(entries: List<MealEntryEntity>): Nutrition =
        entries.fold(Nutrition.ZERO) { acc, e -> acc + nutritionFor(e) }

    fun statuses(
        entries: List<MealEntryEntity>,
        calorieTarget: Double,
        proteinTarget: Double = 60.0,
        carbTarget: Double = 250.0,
        fatTarget: Double = 65.0
    ): List<NutrientStatus> =
        NutrientTargets.statuses(
            summarize(entries), Nutrition.ZERO, calorieTarget, proteinTarget, carbTarget, fatTarget
        )

    /** 吃完之后，判断哪些营养刚刚达标 / 哪个指标刚刚超标 */
    fun newAlerts(
        now: List<MealEntryEntity>,
        previous: List<MealEntryEntity>,
        calorieTarget: Double,
        proteinTarget: Double = 60.0,
        carbTarget: Double = 250.0,
        fatTarget: Double = 65.0
    ): List<String> {
        val nowN = summarize(now)
        val prevN = summarize(previous)
        val statuses = NutrientTargets.statuses(nowN, prevN, calorieTarget, proteinTarget, carbTarget, fatTarget)
        val alerts = mutableListOf<String>()
        statuses.filter { it.justReached && it.def.group !in listOf("能量") }.take(3).forEach {
            alerts.add("今天${it.def.label}已经够了，别再补啦")
        }
        statuses.filter { it.justOver }.forEach {
            alerts.add("${it.def.label}超标了，接下来清淡点吧")
        }
        return alerts
    }

    fun categories(): List<String> = FOOD_CATEGORIES

    fun customToFoodItem(entity: CustomFoodEntity): FoodItem = entity.toFoodItem()

    private fun CustomFoodEntity.toFoodItem() = FoodItem(
        id = "c$id", name = name, aliases = aliases.split(",").filter { it.isNotBlank() },
        category = category, unit = unit, servingGrams = servingGrams,
        per100g = FoodNutrients(kcal, protein, fat, carbs, sugar, sodium, fiber, va, vc, ve, vb1, vb2, calcium, iron, zinc, potassium),
        tags = listOf("自定义")
    )
}

data class HealthReport(
    val score: Int,
    val grade: String,
    val headline: String,
    val suggestions: List<String>
)

object HealthAdvisor {
    fun report(
        entries: List<MealEntryEntity>,
        nutrition: Nutrition,
        calorieTarget: Double
    ): HealthReport {
        if (entries.isEmpty()) {
            return HealthReport(0, "—", "今天还没记录饮食", listOf("吃点什么，记下来，我帮你看看。"))
        }
        var score = 100
        val tips = mutableListOf<String>()
        val kcalRatio = nutrition.kcal / calorieTarget.coerceAtLeast(1.0)
        if (kcalRatio > 1.15) { score -= 16; tips.add("热量超了，晚上别再点外卖啦") }
        if (kcalRatio < 0.55) { score -= 12; tips.add("吃得太少了，别饿着自己") }
        if (nutrition.sodium > 2300) { score -= 15; tips.add("钠偏高，多喝水，下一顿少放盐") }
        if (nutrition.sugar > 50) { score -= 12; tips.add("糖有点多了，奶茶改天再喝") }
        if (nutrition.fat > 75) { score -= 10; tips.add("脂肪偏多，来点清淡的") }
        if (nutrition.fiber < 15) { score -= 9; tips.add("膳食纤维不够，加个水果或青菜") }
        if (nutrition.protein < 42) { score -= 9; tips.add("蛋白质不太够，加个鸡蛋或牛奶") }
        if (nutrition.vc < 60) { score -= 5; tips.add("维C偏低，来个橙子或小番茄") }
        val hasVeg = entries.any { it.category == "食堂素菜" || it.category == "水果" }
        if (!hasVeg) { score -= 8; tips.add("今天没怎么见着蔬菜水果") }
        if (entries.any { it.category == "奶茶咖啡" }) { score -= 3 }
        score = score.coerceIn(30, 100)
        val grade = when {
            score >= 90 -> "A"
            score >= 78 -> "B"
            score >= 65 -> "C"
            else -> "D"
        }
        val headline = when {
            score >= 90 -> "今天吃得挺像样"
            score >= 78 -> "整体还行，小地方可以更好"
            score >= 65 -> "有点凑合，明天调整下"
            else -> "今天这顿有点放肆了"
        }
        if (tips.isEmpty()) tips.add("挺均衡的，保持这个吃法")
        return HealthReport(score, grade, headline, tips.take(4))
    }
}
