package com.xiaoman.campus.data.ai

import com.xiaoman.campus.data.AppLogger
import com.xiaoman.campus.data.AppSettings
import com.xiaoman.campus.data.DateUtils
import com.xiaoman.campus.data.FoodRepository
import com.xiaoman.campus.data.JournalRepository
import com.xiaoman.campus.data.LedgerRepository
import com.xiaoman.campus.data.MoneyUtils
import com.xiaoman.campus.data.SettingsStore
import com.xiaoman.campus.data.db.DiaryEntity
import com.xiaoman.campus.data.db.MealEntryEntity
import com.xiaoman.campus.data.db.TransactionEntity
import com.xiaoman.campus.data.model.EXPENSE_CATEGORIES
import com.xiaoman.campus.data.model.FoodItem
import com.xiaoman.campus.data.model.FoodNutrients
import com.xiaoman.campus.data.model.INCOME_CATEGORIES
import com.xiaoman.campus.data.model.MealType
import com.xiaoman.campus.data.model.Nutrition
import com.xiaoman.campus.data.model.ParsedFood
import com.xiaoman.campus.data.model.ParsedLedger
import com.xiaoman.campus.data.model.ParsedMeal
import com.xiaoman.campus.data.model.QuickParseResult
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

data class CommitResult(
    val ledgerWritten: Boolean,
    val mealWritten: Int,
    val noteWritten: Boolean,
    val skippedFoods: List<String>,
    val alerts: List<String>,
    val message: String,
    val ledgerId: Long? = null,
    val mealIds: List<Long> = emptyList()
)

class QuickRecordService(
    private val settingsStore: SettingsStore,
    private val foodRepository: FoodRepository,
    private val ledgerRepository: LedgerRepository,
    private val journalRepository: JournalRepository,
    private val aiClient: AiClient
) {
    suspend fun parse(input: String, useAi: Boolean = true): QuickParseResult {
        val text = input.trim()
        if (text.isBlank()) return QuickParseResult(reply = "说点什么吧，比如：中午吃黄焖鸡花了14.88")
        val settings = settingsStore.current()
        val foods = foodRepository.allFoods()
        var result: QuickParseResult? = null
        if (useAi && settings.aiConfigured) {
            result = runCatching { parseWithAi(text, settings) }
                .onFailure { AppLogger.w("QuickRecord", "AI 解析失败，改用本地解析：${it.message}") }
                .getOrNull()
                ?.let { enrich(it, text, settings, foods) }
        }
        if (result == null || (result.ledger == null && result.meal == null && result.note == null)) {
            val local = parseLocal(text, settings, foods)
            result = enrich(local, text, settings, foods).copy(source = "local")
        }
        return ensureNutrition(result, settings, foods)
    }

    /**
     * 本地食物库查不到时，让同一个 AI 直接补每 100 克营养，避免这顿只剩名字没有热量和维生素。
     */
    suspend fun ensureNutrition(result: QuickParseResult, settings: AppSettings, foods: List<FoodItem>): QuickParseResult {
        val meal = result.meal ?: return result
        val missing = meal.items.withIndex().filter {
            val n = it.value.per100g
            n == null || (n.kcal <= 0.0 && n.protein <= 0.0 && n.carbs <= 0.0 && n.fat <= 0.0)
        }
        if (missing.isEmpty() || !settings.aiConfigured) return result
        val listText = missing.joinToString("\n") { "${it.index}. ${it.value.name}，${it.value.grams.toInt()} 克" }
        val system = """
你是中国食物营养估算器。请为下面每样食物估算每 100 克的营养值。
输出严格 JSON 数组，不要 markdown，不要解释：
[{"index":0,"per100g":{"kcal":0,"protein":0,"fat":0,"carbs":0,"sugar":0,"sodium":0,"fiber":0,"va":0,"vc":0,"ve":0,"vb1":0,"vb2":0,"calcium":0,"iron":0,"zinc":0,"potassium":0}}]
要求：kcal 千卡；protein/fat/carbs/sugar/fiber 克；sodium/calcium/iron/zinc/potassium 毫克；va 微克；vc/ve/vb1/vb2 毫克。按常见做法估算，不要省略 index。
        """.trimIndent()
        val response = runCatching {
            aiClient.chat(
                listOf(AiTurn("system", system), AiTurn("user", listText)),
                temperature = 0.15f,
                maxTokens = 900
            ).getOrThrow()
        }.onFailure { AppLogger.w("QuickRecord", "AI 营养估算失败：${it.message}") }.getOrNull() ?: return result
        val arr = runCatching { JSONArray(extractJsonArray(response)) }.getOrNull() ?: return result
        val estimates = mutableMapOf<Int, FoodNutrients>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val index = o.optInt("index", -1)
            val per = o.optJSONObject("per100g") ?: continue
            if (index >= 0) estimates[index] = toNutrients(per)
        }
        if (estimates.isEmpty()) return result
        val items = meal.items.mapIndexed { index, item ->
            val per = estimates[index]
            if (per == null) item else item.copy(
                per100g = per,
                nutrition = Nutrition.from(per, item.grams / 100.0),
                matchedFoodName = "${item.name}（AI估算）",
                category = item.category.ifBlank { "其他" }
            )
        }
        val enriched = enrich(result.copy(meal = meal.copy(items = items)), "", settings, foods)
        AppLogger.i("QuickRecord", "AI 补齐 ${estimates.size} 样食物的营养估算")
        return enriched.copy(source = result.source)
    }

    private fun extractJsonArray(raw: String): String {
        var s = raw.trim()
        if (s.startsWith("```")) s = s.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val start = s.indexOf('[')
        val end = s.lastIndexOf(']')
        return if (start >= 0 && end > start) s.substring(start, end + 1) else s
    }

    // ---------------- AI 解析 ----------------

    private suspend fun parseWithAi(text: String, settings: AppSettings): QuickParseResult {
        val now = java.time.LocalDateTime.now()
        val system = AiPrompts.quickRecordSystem(settings.accounts)
        val user = """
现在是 ${now.format(java.time.format.DateTimeFormatter.ofPattern("yyyy年M月d日 EEEE HH:mm"))}。
用户输入：$text
        """.trimIndent()
        val response = aiClient.chat(
            listOf(AiTurn("system", system), AiTurn("user", user)),
            temperature = 0.1f,
            maxTokens = 700
        ).getOrThrow()
        val jsonText = extractJson(response)
        val obj = JSONObject(jsonText)
        val intent = obj.optString("intent", "unknown")
        val ledgerObj = obj.optJSONObject("ledger")
        val mealObj = obj.optJSONObject("meal")
        val ledger = ledgerObj?.let {
            val type = if (it.optString("type") == "income") "income" else "expense"
            val amount = it.optDouble("amount", 0.0)
            val category = it.optString("category").ifBlank { if (type == "expense") "餐饮" else "其他" }
            val account = it.optString("account").ifBlank { settings.accounts.firstOrNull() ?: "微信" }
            val tags = it.optJSONArray("tags")?.let { arr ->
                (0 until arr.length()).map { i -> arr.optString(i) }.filter { t -> t.isNotBlank() }
            } ?: emptyList()
            if (amount <= 0) null else ParsedLedger(
                type = type,
                amount = amount,
                category = category,
                account = account,
                tags = tags,
                note = it.optString("note"),
                time = System.currentTimeMillis()
            )
        }
        val meal = mealObj?.let { m ->
            val items = m.optJSONArray("items")
            val parsedItems = mutableListOf<ParsedFood>()
            if (items != null) {
                for (i in 0 until items.length()) {
                    val item = items.optJSONObject(i) ?: continue
                    val name = item.optString("name").trim()
                    if (name.isBlank()) continue
                    val grams = item.optDouble("grams", item.optDouble("weight", 0.0))
                    val est = item.optJSONObject("estimated_per100g") ?: item.optJSONObject("per100g")
                    val estimate = est?.let { toNutrients(it) }
                    parsedItems.add(ParsedFood(name = name, grams = grams, per100g = estimate, unitHint = item.optString("unit")))
                }
            }
            val mealType = MealType.from(m.optString("mealType", "午餐")).label
            if (parsedItems.isEmpty()) null else ParsedMeal(mealType = mealType, items = parsedItems)
        }
        val summary = obj.optString("summary").ifBlank { buildSummary(ledger, meal) }
        val reply = obj.optString("reply").ifBlank { localReply(ledger, meal) }
        val note = obj.optString("note").takeIf { it.isNotBlank() && obj.optString("note") != "null" }
        return QuickParseResult(
            intent = when {
                ledger != null && meal != null -> "both"
                ledger != null -> "ledger"
                meal != null -> "meal"
                note != null -> "note"
                intent == "note" -> "note"
                else -> "unknown"
            },
            summary = summary,
            ledger = ledger,
            meal = meal,
            note = note,
            reply = reply,
            source = "ai"
        )
    }

    private fun toNutrients(o: JSONObject): FoodNutrients = FoodNutrients(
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
        if (s.startsWith("```")) {
            s = s.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        }
        val start = s.indexOf('{')
        val end = s.lastIndexOf('}')
        if (start >= 0 && end > start) s = s.substring(start, end + 1)
        return s
    }

    // ---------------- 本地兜底解析 ----------------

    private fun parseLocal(text: String, settings: AppSettings, foods: List<FoodItem>): QuickParseResult {
        val amount = parseAmount(text)
        val isIncome = Regex("收入|到账|兼职|工资|奖学金|红包|退款|退回|报销").containsMatchIn(text) &&
            !Regex("支出|花|买|消费|付").containsMatchIn(text)
        val account = settings.accounts.firstOrNull { text.contains(it) } ?: settings.accounts.firstOrNull() ?: "微信"
        val foodHits = foodRepository.findFoodsInText(text, foods).distinctBy { it.id }
        val mealType = when {
            Regex("早餐|早饭|早上吃|早上喝").containsMatchIn(text) -> MealType.BREAKFAST
            Regex("午餐|午饭|中午吃|中午喝|中饭").containsMatchIn(text) -> MealType.LUNCH
            Regex("晚餐|晚饭|晚上吃|晚上喝").containsMatchIn(text) -> MealType.DINNER
            Regex("奶茶|咖啡|饮料|果汁|可乐|喝的").containsMatchIn(text) -> MealType.DRINK
            Regex("零食|加餐|夜宵|宵夜").containsMatchIn(text) -> MealType.SNACK
            else -> MealType.atHour(LocalTime.now().hour)
        }
        val explicitGrams = Regex("(\\d{1,4}(?:\\.\\d+)?)\\s*(?:g|克|ml|毫升)", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.get(1)?.toDoubleOrNull()
        val foodsParsed = mutableListOf<ParsedFood>()
        foodHits.forEach { food ->
            val grams = if (foodHits.size == 1 && explicitGrams != null) explicitGrams else food.servingGrams.toDouble()
            foodsParsed.add(
                ParsedFood(
                    name = food.name,
                    grams = grams,
                    matchedFoodId = food.id,
                    matchedFoodName = food.name,
                    category = food.category,
                    per100g = food.per100g,
                    nutrition = Nutrition.from(food.per100g, grams / 100.0),
                    unitHint = food.unit
                )
            )
        }
        if (foodsParsed.isEmpty()) {
            val eatenMatch = Regex("(?:吃了?|喝了?|点了一份?|来了一份?|买了一份?)\\s*([\\u4e00-\\u9fa5A-Za-z0-9]{2,12})").find(text)
            if (eatenMatch != null) {
                val candidate = eatenMatch.groupValues[1]
                    .replace(Regex("(花了|花费|一共|总共|大概|大约|元|块).*$"), "")
                    .trim()
                if (candidate.length >= 2 && !candidate.contains("什么")) {
                    foodsParsed.add(ParsedFood(name = candidate, grams = explicitGrams ?: 300.0, category = "其他"))
                }
            }
        }
        val hasEating = foodsParsed.isNotEmpty() ||
            Regex("吃了|喝了|饭|奶茶|咖啡|外卖|零食|早餐|午餐|晚餐|夜宵").containsMatchIn(text)
        val noteIntent = Regex("记一下|提醒我|别忘了|备忘|待办").containsMatchIn(text) && amount == null && !hasEating
        val ledger = if (amount != null && amount > 0) {
            ParsedLedger(
                type = if (isIncome) "income" else "expense",
                amount = amount,
                category = inferCategory(text, isIncome, hasEating),
                account = account,
                tags = if (hasEating) listOf(mealType.label) else emptyList(),
                note = text.take(40),
                time = mealTime(if (hasEating) mealType else null)
            )
        } else null
        val meal = if (hasEating) {
            ParsedMeal(mealType = mealType.label, items = foodsParsed, time = mealTime(mealType))
        } else null
        val note = if (noteIntent) text else null
        return QuickParseResult(
            intent = when {
                ledger != null && meal != null -> "both"
                ledger != null -> "ledger"
                meal != null -> "meal"
                note != null -> "note"
                else -> "unknown"
            },
            summary = buildSummary(ledger, meal).ifBlank { text.take(30) },
            ledger = ledger,
            meal = meal,
            note = note,
            reply = localReply(ledger, meal).ifBlank { "这句我没太听懂，再说具体点？" },
            source = "local"
        )
    }

    private fun parseAmount(text: String): Double? {
        val arabic = Regex("(\\d+(?:\\.\\d{1,2})?)\\s*(?:元|块|块钱|rmb)", RegexOption.IGNORE_CASE)
            .find(text)?.groupValues?.get(1)?.toDoubleOrNull()
        if (arabic != null) return arabic
        val spent = Regex("(?:花了?|花费|消费|付了?|支付|用了|充了?|购买了?|买了?[^\\d]{0,8})\\s*(\\d+(?:\\.\\d{1,2})?)")
            .find(text)?.groupValues?.get(1)?.toDoubleOrNull()
        if (spent != null) return spent
        val income = Regex("(?:工资|兼职|到账|收入|奖学金|红包|退款|报销|发了?)[^\\d]{0,10}(\\d+(?:\\.\\d{1,2})?)")
            .find(text)?.groupValues?.get(1)?.toDoubleOrNull()
        if (income != null) return income
        val chinese = Regex("([一二两三四五六七八九十]{1,3})\\s*(?:元|块)").find(text)?.groupValues?.get(1)
        return chinese?.let { cnToNumber(it) }
    }

    private fun cnToNumber(s: String): Double? {
        val map = mapOf('一' to 1, '二' to 2, '两' to 2, '三' to 3, '四' to 4, '五' to 5, '六' to 6, '七' to 7, '八' to 8, '九' to 9)
        return when {
            s == "十" -> 10.0
            s.length == 1 -> map[s.first()]?.toDouble()
            s.startsWith("十") -> (10 + (map[s.last()] ?: 0)).toDouble()
            s.contains("十") -> {
                val parts = s.split('十')
                val tens = parts[0].firstOrNull()?.let { map[it] } ?: return null
                val ones = parts.getOrNull(1)?.firstOrNull()?.let { map[it] } ?: 0
                (tens * 10 + ones).toDouble()
            }
            else -> map[s.first()]?.toDouble()
        }
    }

    private fun inferCategory(text: String, isIncome: Boolean, hasFood: Boolean): String {
        if (isIncome) {
            return when {
                text.contains("兼职") || text.contains("工资") -> "兼职"
                text.contains("奖学金") -> "奖学金"
                text.contains("红包") -> "红包"
                text.contains("退") -> "退款"
                text.contains("生活费") || text.contains("赈灾粮") -> "赈灾粮"
                else -> "其他"
            }
        }
        return when {
            hasFood || Regex("饭|吃|餐|奶茶|咖啡|外卖|水果|零食|夜宵").containsMatchIn(text) -> "餐饮"
            Regex("打车|公交|地铁|滴滴|高铁|火车|机票|共享单车").containsMatchIn(text) -> "交通"
            Regex("书|文具|打印|资料|课程|考试|网课").containsMatchIn(text) -> "学习"
            Regex("电影|游戏|唱歌|KTV|演出|门票").containsMatchIn(text) -> "娱乐"
            Regex("药|医院|看病|体检").containsMatchIn(text) -> "医疗"
            Regex("话费|流量|宽带|会员").containsMatchIn(text) -> "通讯"
            Regex("房租|住宿|水费|电费|寝室").containsMatchIn(text) -> "住宿"
            Regex("淘宝|天猫|京东|拼多多|唯品会|闲鱼|超市|便利店|商城|购物|购买了?|键盘|耳机|衣服|鞋子").containsMatchIn(text) -> "购物"
            else -> "其他"
        }
    }

    private fun mealTime(mealType: MealType?): Long {
        val now = java.time.LocalDateTime.now()
        val hour = when (mealType) {
            MealType.BREAKFAST -> 8
            MealType.LUNCH -> 12
            MealType.DINNER -> 18
            MealType.SNACK -> 15
            MealType.DRINK -> 15
            MealType.LATE_NIGHT -> 22
            MealType.MILK_TEA -> 15
            null -> now.hour
        }
        val ldt = if (mealType != null) now.toLocalDate().atTime(hour, 30) else now
        return ldt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    // ---------------- 补全与校验 ----------------

    internal fun enrich(
        raw: QuickParseResult,
        input: String,
        settings: AppSettings,
        foods: List<FoodItem>
    ): QuickParseResult {
        val ledger = raw.ledger?.let { ledger ->
            val type = if (ledger.type == "income") "income" else "expense"
            val validCategories = if (type == "income") INCOME_CATEGORIES else EXPENSE_CATEGORIES
            val category = if (ledger.category in validCategories) ledger.category
            else if (type == "expense" && raw.meal != null) "餐饮"
            else validCategories.last()
            val account = if (ledger.account in settings.accounts) ledger.account
            else settings.accounts.firstOrNull() ?: "微信"
            ledger.copy(type = type, category = category, account = account, tags = ledger.tags.distinct())
        }
        val meal = raw.meal?.let { meal ->
            val items = meal.items.map { item ->
                val matched = item.matchedFoodId?.let { id -> foods.firstOrNull { it.id == id } }
                    ?: foods.firstOrNull { it.name == item.matchedFoodName }
                if (matched != null) {
                    val grams = if (item.grams > 0) item.grams else matched.servingGrams.toDouble()
                    item.copy(
                        name = matched.name,
                        grams = grams,
                        matchedFoodId = matched.id,
                        matchedFoodName = matched.name,
                        category = matched.category,
                        per100g = matched.per100g,
                        nutrition = Nutrition.from(matched.per100g, grams / 100.0)
                    )
                } else {
                    val grams = if (item.grams > 0) item.grams else 300.0
                    val per = item.per100g
                    item.copy(
                        grams = grams,
                        per100g = per,
                        nutrition = per?.let { Nutrition.from(it, grams / 100.0) },
                        matchedFoodName = if (per != null) "${item.name}（AI估算）" else null,
                        category = item.category.ifBlank { "其他" }
                    )
                }
            }.filter { it.name.isNotBlank() && it.grams > 0 }
            meal.copy(items = items)
        }
        val note = raw.note ?: if (raw.intent == "note") input else null
        val intent = when {
            ledger != null && meal != null -> "both"
            ledger != null -> "ledger"
            meal != null -> "meal"
            note != null -> "note"
            else -> "unknown"
        }
        val summary = buildSummary(ledger, meal).ifBlank { raw.summary }
        return raw.copy(
            intent = intent,
            ledger = ledger,
            meal = meal,
            note = note,
            summary = summary,
            reply = raw.reply.ifBlank { localReply(ledger, meal) }
        )
    }

    private fun buildSummary(ledger: ParsedLedger?, meal: ParsedMeal?): String {
        val parts = mutableListOf<String>()
        ledger?.let {
            parts.add(
                (if (it.type == "income") "收入" else "支出") + " ¥" + MoneyUtils.format(it.amount) +
                    " · " + it.category + " · " + it.account
            )
        }
        meal?.let { m ->
            val foods = m.items.joinToString("、") { "${it.name} ${it.grams.toInt()}g" }
            val kcal = m.items.sumOf { it.nutrition?.kcal ?: 0.0 }
            parts.add(m.mealType + " · " + foods + if (kcal > 0) " · 约 ${kcal.toInt()} kcal" else "")
        }
        return parts.joinToString("；")
    }

    private fun localReply(ledger: ParsedLedger?, meal: ParsedMeal?): String = when {
        ledger != null && meal != null ->
            "行，${meal.items.firstOrNull()?.name ?: "这顿"}${MoneyUtils.formatShort(ledger.amount)}，账和饭都记上了。"
        ledger != null -> "行，${MoneyUtils.formatShort(ledger.amount)} 给你记上了。"
        meal != null -> "好，${meal.items.firstOrNull()?.name ?: "这顿"}记上了，营养给你算着呢。"
        else -> ""
    }

    // ---------------- 写入 ----------------

    suspend fun commit(result: QuickParseResult): CommitResult {
        val settings = settingsStore.current()
        val date = DateUtils.todayKey()
        val before = foodRepository.getMeals(date)
        var ledgerWritten = false
        var ledgerId: Long? = null
        result.ledger?.let { ledger ->
            if (ledger.amount > 0) {
                ledgerId = ledgerRepository.add(
                    TransactionEntity(
                        type = ledger.type,
                        amount = ledger.amount,
                        category = ledger.category,
                        account = ledger.account,
                        tags = ledger.tags.joinToString(","),
                        note = ledger.note,
                        time = ledger.time,
                        source = "ai"
                    )
                )
                ledgerWritten = true
            }
        }
        var mealWritten = 0
        val mealIds = mutableListOf<Long>()
        val skipped = mutableListOf<String>()
        result.meal?.let { meal ->
            meal.items.forEach { item ->
                val per = item.per100g
                if (per == null) {
                    skipped.add(item.name)
                    return@forEach
                }
                val n = Nutrition.from(per, item.grams / 100.0)
                val mealId = foodRepository.addMealEntry(
                    MealEntryEntity(
                        date = date,
                        time = meal.time,
                        mealType = meal.mealType,
                        foodId = item.matchedFoodId ?: "ai",
                        foodName = item.name,
                        category = item.category,
                        grams = item.grams,
                        kcal = n.kcal, protein = n.protein, fat = n.fat, carbs = n.carbs,
                        sugar = n.sugar, sodium = n.sodium, fiber = n.fiber, va = n.va,
                        vc = n.vc, ve = n.ve, vb1 = n.vb1, vb2 = n.vb2, calcium = n.calcium,
                        iron = n.iron, zinc = n.zinc, potassium = n.potassium,
                        note = "AI速记"
                    )
                )
                if (mealId > 0) mealIds.add(mealId)
                mealWritten++
            }
        }
        var noteWritten = false
        if (result.intent == "note" && !result.note.isNullOrBlank()) {
            // 便签已经合并进日记，AI 速记的随手记直接写进当天日记，避免写进没人看的旧表。
            journalRepository.saveDiary(
                DiaryEntity(
                    date = date,
                    title = result.note.take(18),
                    content = result.note,
                    mood = "平静",
                    tags = "AI速记"
                )
            )
            noteWritten = true
        }
        val after = foodRepository.getMeals(date)
        val alerts = if (settings.vitaminAlertsEnabled && mealWritten > 0) {
            val targets = com.xiaoman.campus.data.body.BodyCalculator.targets(settings)
            foodRepository.newAlerts(after, before, targets.kcal, targets.protein, targets.carbs, targets.fat)
        } else emptyList()
        val message = buildString {
            if (ledgerWritten) append("账本已记一笔；")
            if (mealWritten > 0) append("饮食已记录 $mealWritten 项；")
            if (noteWritten) append("日记已保存；")
            if (skipped.isNotEmpty()) append("${skipped.joinToString("、")} 本地库没有营养数据，未写入饮食；")
            if (isEmpty()) append("没有写入任何内容")
        }
        AppLogger.i("QuickRecord", "确认写入：$message")
        return CommitResult(
            ledgerWritten, mealWritten, noteWritten, skipped, alerts, message,
            ledgerId = ledgerId, mealIds = mealIds
        )
    }
}
