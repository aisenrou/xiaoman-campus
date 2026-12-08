package com.xiaoman.campus.data.model

import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

@Serializable
data class FoodNutrients(
    val kcal: Double = 0.0,
    val protein: Double = 0.0,
    val fat: Double = 0.0,
    val carbs: Double = 0.0,
    val sugar: Double = 0.0,
    val sodium: Double = 0.0,
    val fiber: Double = 0.0,
    val va: Double = 0.0,
    val vc: Double = 0.0,
    val ve: Double = 0.0,
    val vb1: Double = 0.0,
    val vb2: Double = 0.0,
    val calcium: Double = 0.0,
    val iron: Double = 0.0,
    val zinc: Double = 0.0,
    val potassium: Double = 0.0
)

@Serializable
data class FoodItem(
    val id: String = "",
    val name: String = "",
    val aliases: List<String> = emptyList(),
    val category: String = "",
    val unit: String = "份",
    val servingGrams: Int = 100,
    val per100g: FoodNutrients = FoodNutrients(),
    val tags: List<String> = emptyList()
)

@Serializable
data class FoodDb(
    val version: Int = 1,
    val items: List<FoodItem> = emptyList()
)

/** 一份食物摄入后折算出的营养值 */
@Serializable
data class Nutrition(
    val kcal: Double = 0.0,
    val protein: Double = 0.0,
    val fat: Double = 0.0,
    val carbs: Double = 0.0,
    val sugar: Double = 0.0,
    val sodium: Double = 0.0,
    val fiber: Double = 0.0,
    val va: Double = 0.0,
    val vc: Double = 0.0,
    val ve: Double = 0.0,
    val vb1: Double = 0.0,
    val vb2: Double = 0.0,
    val calcium: Double = 0.0,
    val iron: Double = 0.0,
    val zinc: Double = 0.0,
    val potassium: Double = 0.0
) {
    operator fun plus(o: Nutrition) = Nutrition(
        kcal + o.kcal, protein + o.protein, fat + o.fat, carbs + o.carbs,
        sugar + o.sugar, sodium + o.sodium, fiber + o.fiber, va + o.va,
        vc + o.vc, ve + o.ve, vb1 + o.vb1, vb2 + o.vb2, calcium + o.calcium,
        iron + o.iron, zinc + o.zinc, potassium + o.potassium
    )

    fun scale(f: Double) = Nutrition(
        kcal * f, protein * f, fat * f, carbs * f, sugar * f, sodium * f,
        fiber * f, va * f, vc * f, ve * f, vb1 * f, vb2 * f, calcium * f,
        iron * f, zinc * f, potassium * f
    )

    companion object {
        val ZERO = Nutrition()
        fun from(food: FoodNutrients, ratio: Double): Nutrition {
            val p = food
            return Nutrition(
                p.kcal * ratio, p.protein * ratio, p.fat * ratio, p.carbs * ratio,
                p.sugar * ratio, p.sodium * ratio, p.fiber * ratio, p.va * ratio,
                p.vc * ratio, p.ve * ratio, p.vb1 * ratio, p.vb2 * ratio,
                p.calcium * ratio, p.iron * ratio, p.zinc * ratio, p.potassium * ratio
            )
        }
    }
}

data class NutrientDef(
    val key: String,
    val label: String,
    val unit: String,
    val target: Double,
    val limit: Boolean = false,
    val group: String = "维生素",
    val short: String = label
)

data class NutrientStatus(
    val def: NutrientDef,
    val value: Double,
    val previous: Double = 0.0
) {
    val ratio: Float get() = if (def.target <= 0) 0f else (value / def.target).toFloat().coerceIn(0f, 1.6f)
    val reached: Boolean get() = if (def.limit) value > def.target else value >= def.target * 0.98
    val overLimit: Boolean get() = def.limit && value > def.target
    val justReached: Boolean get() = !def.limit && previous < def.target * 0.98 && value >= def.target * 0.98
    val justOver: Boolean get() = def.limit && previous <= def.target && value > def.target
    fun display(): String {
        val v = if (value >= 100) value.roundToInt().toString() else String.format("%.1f", value)
        val t = if (def.target >= 100) def.target.roundToInt().toString() else String.format("%.0f", def.target)
        return "$v / $t ${def.unit}"
    }
}

object NutrientTargets {
    val defs = listOf(
        NutrientDef("kcal", "热量", "kcal", 2000.0, false, "能量", "热量"),
        NutrientDef("protein", "蛋白质", "g", 60.0, false, "三大营养素", "蛋白质"),
        NutrientDef("fat", "脂肪", "g", 65.0, true, "三大营养素", "脂肪"),
        NutrientDef("carbs", "碳水", "g", 250.0, false, "三大营养素", "碳水"),
        NutrientDef("sugar", "糖", "g", 40.0, true, "注意项", "糖"),
        NutrientDef("sodium", "钠", "mg", 2000.0, true, "注意项", "钠"),
        NutrientDef("fiber", "膳食纤维", "g", 25.0, false, "注意项", "纤维"),
        NutrientDef("vc", "维生素C", "mg", 100.0, false, "维生素", "维C"),
        NutrientDef("va", "维生素A", "μg", 700.0, false, "维生素", "维A"),
        NutrientDef("ve", "维生素E", "mg", 14.0, false, "维生素", "维E"),
        NutrientDef("vb1", "维生素B1", "mg", 1.2, false, "维生素", "维B1"),
        NutrientDef("vb2", "维生素B2", "mg", 1.2, false, "维生素", "维B2"),
        NutrientDef("calcium", "钙", "mg", 800.0, false, "矿物质", "钙"),
        NutrientDef("iron", "铁", "mg", 15.0, false, "矿物质", "铁"),
        NutrientDef("zinc", "锌", "mg", 12.5, false, "矿物质", "锌"),
        NutrientDef("potassium", "钾", "mg", 2000.0, false, "矿物质", "钾")
    )

    fun valueOf(n: Nutrition, key: String): Double = when (key) {
        "kcal" -> n.kcal; "protein" -> n.protein; "fat" -> n.fat; "carbs" -> n.carbs
        "sugar" -> n.sugar; "sodium" -> n.sodium; "fiber" -> n.fiber; "vc" -> n.vc
        "va" -> n.va; "ve" -> n.ve; "vb1" -> n.vb1; "vb2" -> n.vb2
        "calcium" -> n.calcium; "iron" -> n.iron; "zinc" -> n.zinc; "potassium" -> n.potassium
        else -> 0.0
    }

    fun statuses(
        now: Nutrition,
        previous: Nutrition = Nutrition.ZERO,
        calorieTarget: Double = 2000.0,
        proteinTarget: Double = 60.0,
        carbTarget: Double = 250.0,
        fatTarget: Double = 65.0
    ): List<NutrientStatus> =
        defs.map { def ->
            val target = when (def.key) {
                "kcal" -> def.copy(target = calorieTarget)
                "protein" -> def.copy(target = proteinTarget)
                "carbs" -> def.copy(target = carbTarget)
                "fat" -> def.copy(target = fatTarget)
                else -> def
            }
            NutrientStatus(target, valueOf(now, def.key), valueOf(previous, def.key))
        }
}

enum class MealType(val label: String, val emoji: String, val order: Int) {
    BREAKFAST("早餐", "🌅", 0),
    LUNCH("午餐", "🍚", 1),
    DINNER("晚餐", "🌙", 2),
    LATE_NIGHT("夜宵", "🌃", 3),
    MILK_TEA("奶茶", "🧋", 4),
    SNACK("加餐", "🍪", 5),
    DRINK("饮品", "🥤", 6);

    companion object {
        fun from(label: String): MealType = entries.firstOrNull { it.label == label } ?: SNACK
        fun atHour(hour: Int): MealType = when {
            hour < 10 -> BREAKFAST
            hour < 14 -> LUNCH
            hour < 17 -> SNACK
            hour < 21 -> DINNER
            else -> LATE_NIGHT
        }
    }
}

val FOOD_CATEGORIES = listOf(
    "全部", "主食", "早餐", "食堂荤菜", "食堂素菜", "汤粥", "快餐外卖",
    "面食", "小吃", "水果", "饮品", "奶茶咖啡", "零食甜品", "乳制品",
    "蛋豆制品", "方便速食", "西式快餐"
)

val EXPENSE_CATEGORIES = listOf(
    "餐饮", "购物", "交通", "学习", "娱乐", "住宿", "通讯", "医疗", "人情", "其他"
)

val INCOME_CATEGORIES = listOf(
    "赈灾粮", "兼职", "奖学金", "红包", "退款", "其他"
)

data class LedgerCategoryGroup(val name: String, val emoji: String, val children: List<String>)

val EXPENSE_CATEGORY_GROUPS = listOf(
    LedgerCategoryGroup("餐饮", "🍚", listOf("早餐", "午餐", "晚餐", "夜宵", "奶茶", "零食", "食堂", "外卖", "其他")),
    LedgerCategoryGroup("购物", "🛍️", listOf("日用", "服饰", "美妆", "数码", "网购", "其他")),
    LedgerCategoryGroup("娱乐", "🎮", listOf("游戏", "电影", "聚会", "旅行", "会员", "其他")),
    LedgerCategoryGroup("学习", "📚", listOf("书籍", "文具", "课程", "打印", "其他")),
    LedgerCategoryGroup("交通", "🚌", listOf("公交地铁", "打车", "火车", "共享单车", "其他")),
    LedgerCategoryGroup("住宿", "🏠", listOf("房租", "水电", "宿舍用品", "其他")),
    LedgerCategoryGroup("通讯", "📱", listOf("话费", "流量", "宽带", "其他")),
    LedgerCategoryGroup("医疗", "💊", listOf("药品", "门诊", "体检", "其他")),
    LedgerCategoryGroup("人情", "🎁", listOf("红包", "礼物", "随礼", "AA", "其他")),
    LedgerCategoryGroup("其他", "🧾", listOf("其他"))
)

val INCOME_CATEGORY_GROUPS = listOf(
    LedgerCategoryGroup("赈灾粮", "🍚", listOf("赈灾粮")),
    LedgerCategoryGroup("兼职", "💼", listOf("兼职")),
    LedgerCategoryGroup("奖学金", "🏆", listOf("奖学金")),
    LedgerCategoryGroup("红包", "🧧", listOf("红包")),
    LedgerCategoryGroup("退款", "↩️", listOf("退款")),
    LedgerCategoryGroup("其他", "🧾", listOf("其他"))
)

fun ledgerGroupOf(category: String): String =
    category.substringBefore(" / ").substringBefore("·").ifBlank { category }

fun ledgerChildOf(category: String): String =
    category.substringAfter(" / ", category).substringAfter("·", category)


val DEFAULT_ACCOUNTS = listOf("微信", "支付宝", "银行卡", "现金", "校园卡")

val MOODS = listOf(
    "开心" to "😄", "平静" to "😌", "疲惫" to "😪", "emo" to "🌧️", "兴奋" to "🤩", "烦" to "😤"
)

val WEATHERS = listOf("晴", "多云", "阴", "小雨", "大雨", "雪", "风")

@Serializable
data class QuickParseResult(
    val intent: String = "unknown",
    val summary: String = "",
    val ledger: ParsedLedger? = null,
    val meal: ParsedMeal? = null,
    val note: String? = null,
    val reply: String = "",
    val source: String = "local"
)

@Serializable
data class ParsedLedger(
    val type: String = "expense",
    val amount: Double = 0.0,
    val category: String = "餐饮",
    val account: String = "微信",
    val tags: List<String> = emptyList(),
    val note: String = "",
    val time: Long = System.currentTimeMillis()
)

@Serializable
data class ParsedMeal(
    val mealType: String = "午餐",
    val items: List<ParsedFood> = emptyList(),
    val time: Long = System.currentTimeMillis()
)

@Serializable
data class ParsedFood(
    val name: String,
    val grams: Double,
    val matchedFoodId: String? = null,
    val matchedFoodName: String? = null,
    val category: String = "",
    val nutrition: Nutrition? = null,
    val per100g: FoodNutrients? = null,
    val unitHint: String = ""
)
