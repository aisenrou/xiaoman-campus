package com.xiaoman.campus.data.ai

import com.xiaoman.campus.data.AppLogger
import com.xiaoman.campus.data.DateUtils
import com.xiaoman.campus.data.FoodRepository
import com.xiaoman.campus.data.LedgerRepository
import com.xiaoman.campus.data.ScheduleRepository
import com.xiaoman.campus.data.SettingsStore
import com.xiaoman.campus.data.body.BodyCalculator
import com.xiaoman.campus.data.db.CourseEntity
import com.xiaoman.campus.data.db.TransactionEntity
import com.xiaoman.campus.data.schedule.SectionTimes
import com.xiaoman.campus.data.model.FoodNutrients
import com.xiaoman.campus.data.model.MealType
import com.xiaoman.campus.data.model.Nutrition
import com.xiaoman.campus.data.model.ParsedFood
import com.xiaoman.campus.data.model.ParsedLedger
import com.xiaoman.campus.data.model.ParsedMeal
import com.xiaoman.campus.data.model.QuickParseResult
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * 聊天识图的“随手一记”：
 * 如果图片是食物，估算份量、热量、宏量和微量营养，写入饮食；
 * 如果图片是账单，识别金额和方向，写入账本；
 * 其他图片只回复聊天，不写入数据。
 */
class VisionRecordService(
    private val settingsStore: SettingsStore,
    private val aiClient: AiClient,
    private val quickRecordService: QuickRecordService,
    private val ledgerRepository: LedgerRepository,
    private val scheduleRepository: ScheduleRepository,
    private val foodRepository: FoodRepository
) {
    suspend fun record(imageDataUrl: String, userText: String): Result<String> {
        val settings = settingsStore.current()
        if (!settings.visionEnabled) return Result.success("")
        val body = BodyCalculator.targets(settings)
        val micro = BodyCalculator.microTargets(settings)
        val system = """
你是小满的识图记录器。只输出一个 JSON 对象，不要 markdown，不要解释。
先判断图片：
- 课表/课程表截图（格子状、周一到周日、第 1-12 节）：kind="schedule"
- 食物/饮料/一餐：kind="food"
- 支付截图/账单/小票：kind="bill"
- 其他：kind="none"

JSON 结构：
{
  "kind":"schedule|food|bill|none",
  "schedule":{
    "courses":[{"name":"","teacher":"","location":"","dayOfWeek":1,"startSlot":1,"endSlot":2}]
  },
  "food":{
    "mealType":"早餐|午餐|晚餐|夜宵|奶茶|加餐|饮品",
    "amount":0,
    "items":[{"name":"", "grams":0, "per100g":{"kcal":0,"protein":0,"fat":0,"carbs":0,"sugar":0,"sodium":0,"fiber":0,"va":0,"vc":0,"ve":0,"vb1":0,"vb2":0,"calcium":0,"iron":0,"zinc":0,"potassium":0}}]
  },
  "bills":[{"amount":0,"direction":"expense|income","merchant":"","note":"","category":"餐饮 / 午餐","date":"2026-12-08 16:12"}],
  "reply":"一句自然的短话"
}
课表要求：dayOfWeek 用 1-7 表示周一到周日，startSlot/endSlot 是第几节；只按图片里能看到的课程填写，看不清的不要编造。
食物要求：按图片里的份量估 grams，per100g 必填 16 项；如果图片里还有价格，填 food.amount，否则 0。
账单要求：只识别图片里明确出现的金额、方向、商户和交易时间；date 填图片上显示的交易时间，格式 yyyy-MM-dd HH:mm（只有月日就填 MM-dd HH:mm，只有时间就填 HH:mm），看不到日期时间就留空，不要编造。
用户身体档案：身高 ${settings.heightCm.toInt()}cm，体重 ${"%.1f".format(settings.weightKg)}kg，年龄 ${settings.age.coerceAtLeast(1)}，${if (settings.gender == "female") "女" else "男"}。
每日微量参考：钙 ${micro.calcium.toInt()}mg、铁 ${micro.iron.toInt()}mg、锌 ${micro.zinc.toInt()}mg、VC ${micro.vc.toInt()}mg、VA ${micro.va.toInt()}μg、钾 ${micro.potassium.toInt()}mg；热量约 ${body.kcal.toInt()} kcal。
        """.trimIndent()
        val prompt = if (userText.isBlank()) "看看这张图，帮我记一下。" else "看看这张图。用户说：$userText"
        val raw = aiClient.visionChat(
            imageDataUrl = imageDataUrl,
            prompt = prompt,
            system = system,
            temperature = 0.15f,
            maxTokens = 1500
        ).getOrElse { return Result.failure(it) }
        val json = runCatching { JSONObject(extractJson(raw)) }.getOrElse {
            AppLogger.w("VisionRecord", "识图返回不是 JSON：${raw.take(120)}")
            return Result.success("")
        }
        return when (json.optString("kind")) {
            "food" -> recordFood(json, userText)
            "bill" -> recordBills(json)
            "schedule" -> recordSchedule(json)
            else -> Result.success("")
        }
    }

    /**
     * 用户发来的是某一张课表截图：只导入到当前这一周。
     * 不把一张周课表当成整个学期的每一周，避免把单周安排复制到所有周次。
     */
    private suspend fun recordSchedule(json: JSONObject): Result<String> {
        val schedule = json.optJSONObject("schedule") ?: return Result.success("")
        val arr = schedule.optJSONArray("courses") ?: return Result.success("")
        if (arr.length() == 0) return Result.success("")
        val settings = settingsStore.current()
        val week = DateUtils.currentWeek(settings.semesterStart, settings.totalWeeks)
        val slotMax = SectionTimes.sections.size.coerceAtLeast(1)
        val existing = scheduleRepository.getAll()
        val seen = existing.map {
            "${it.name}|${it.dayOfWeek}|${it.startSlot}|${it.endSlot}|${it.startWeek}|${it.endWeek}"
        }.toMutableSet()
        var added = 0
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val name = o.optString("name").trim()
            if (name.isBlank()) continue
            val day = o.optInt("dayOfWeek", 1).coerceIn(1, 7)
            val start = o.optInt("startSlot", 1).coerceIn(1, slotMax)
            val end = o.optInt("endSlot", start + 1).coerceIn(start, slotMax)
            if (!seen.add("$name|$day|$start|$end|$week|$week")) continue
            scheduleRepository.add(
                CourseEntity(
                    name = name.take(40),
                    teacher = o.optString("teacher").trim().take(20),
                    location = o.optString("location").trim().take(24),
                    dayOfWeek = day,
                    startSlot = start,
                    endSlot = end,
                    startWeek = week,
                    endWeek = week,
                    weekType = "ALL",
                    color = 0,
                    note = "识图导入"
                )
            )
            added++
        }
        return if (added == 0) {
            Result.success("这些课已经都在第 $week 周了，没有重复导入")
        } else {
            Result.success("已识图导入 $added 门课到第 $week 周（只影响这一周，不会套用到其他周）")
        }
    }

    private suspend fun recordFood(json: JSONObject, userText: String): Result<String> {
        val food = json.optJSONObject("food") ?: return Result.success("")
        val itemsJson = food.optJSONArray("items") ?: return Result.success("")
        val items = mutableListOf<ParsedFood>()
        for (i in 0 until itemsJson.length()) {
            val o = itemsJson.optJSONObject(i) ?: continue
            val name = o.optString("name").trim()
            val grams = o.optDouble("grams", 0.0)
            if (name.isBlank() || grams <= 0) continue
            val per = o.optJSONObject("per100g") ?: continue
            val nutrients = toNutrients(per)
            items.add(
                ParsedFood(
                    name = name.take(40),
                    grams = grams.coerceIn(1.0, 5000.0),
                    category = "识图",
                    nutrition = Nutrition.from(nutrients, grams / 100.0),
                    per100g = nutrients,
                    unitHint = "AI 识图估算"
                )
            )
        }
        if (items.isEmpty()) return Result.success("")
        val mealType = MealType.from(food.optString("mealType", MealType.atHour(java.time.LocalTime.now().hour).label))
        // 图片里没写价格时，允许从配文里补金额，避免跳过文字解析后这顿饭的花销丢失。
        val amount = food.optDouble("amount", 0.0).takeIf { it > 0.0 } ?: parseTextAmount(userText)
        val now = System.currentTimeMillis()
        val recentMeals = foodRepository.getMeals(DateUtils.todayKey())
            .filter { kotlin.math.abs(it.time - now) < 10 * 60_000L && it.mealType == mealType.label }
        val recentNames = recentMeals.map { it.foodName.trim() }.filter { it.isNotBlank() }
        if (recentNames.isNotEmpty() && items.all { item ->
                recentNames.any { existing -> existing.equals(item.name.trim(), ignoreCase = true) }
            }
        ) {
            AppLogger.i("VisionRecord", "10 分钟内已记过同一顿，跳过重复写入")
            return Result.success("这顿刚刚已经记过了，没有重复写")
        }
        val meal = ParsedMeal(mealType = mealType.label, items = items, time = now)
        val ledger = if (amount > 0) ParsedLedger(
            type = "expense",
            amount = amount,
            category = "餐饮 / ${mealType.label}",
            account = "识图",
            tags = listOf("识图"),
            note = "识图识餐",
            time = now
        ) else null
        val result = QuickParseResult(
            intent = "meal",
            summary = "识图记下 ${items.joinToString("、") { it.name }}",
            ledger = ledger,
            meal = meal,
            reply = json.optString("reply"),
            source = "vision"
        )
        val commit = quickRecordService.commit(result)
        return Result.success(commit.message)
    }

    private suspend fun recordBills(json: JSONObject): Result<String> {
        val bills = json.optJSONArray("bills") ?: return Result.success("")
        var count = 0
        var total = 0.0
        var duplicated = 0
        val recentWindowStart = System.currentTimeMillis() - 10 * 60_000L
        val recentBills = ledgerRepository.getBetween(recentWindowStart, System.currentTimeMillis())
        for (i in 0 until bills.length()) {
            val o = bills.optJSONObject(i) ?: continue
            val amount = o.optDouble("amount", 0.0)
            if (amount <= 0) continue
            val direction = if (o.optString("direction") == "income") "income" else "expense"
            if (recentBills.any {
                    it.source == "vision" && it.type == direction &&
                        kotlin.math.abs(it.amount - amount) < 0.01
                }
            ) {
                duplicated++
                continue
            }
            val merchant = o.optString("merchant").trim()
            val note = o.optString("note").trim()
            val category = o.optString("category").trim().ifBlank { "其他" }
            // 用图片上显示的交易时间，而不是导入时间；识别不到才退回现在。
            val time = parseBillTime(o.optString("date").trim().ifBlank { o.optString("time").trim() })
            val external = "vision|$time|$amount|$merchant|$i"
            ledgerRepository.add(
                TransactionEntity(
                    type = direction,
                    amount = amount.coerceIn(0.01, 200000.0),
                    category = category,
                    account = "图片账单",
                    tags = "识图账单",
                    note = listOf(merchant, note).filter { it.isNotBlank() }.joinToString(" · ").take(80),
                    time = time,
                    source = "vision",
                    externalId = external
                )
            )
            count++
            total += amount
        }
        return when {
            count == 0 && duplicated > 0 -> Result.success("这笔账单刚刚已经记过了，没有重复写")
            count == 0 -> Result.success("")
            else -> Result.success("识图记下 $count 笔账单，共 ¥${"%.2f".format(total)}")
        }
    }

    /**
     * 解析账单图片里的交易时间。
     * 支持「2026-12-08 16:12」「12月8日 16:12」「12-08 16:12」「昨天 18:20」「16:12」等写法，
     * 完全识别不到时才用当前时间。
     */
    private fun parseBillTime(raw: String): Long {
        val now = LocalDateTime.now()
        var text = raw.trim()
            .replace("T", " ")
            .replace("/", "-")
            .replace("年", "-").replace("月", "-")
            .replace("日", " ").replace("号", " ")
            .replace(Regex("[（(].*?[）)]"), " ")
            .replace(Regex("星期[一二三四五六日天]"), " ")
            .replace(Regex("周[一二三四五六日天]"), " ")
            .trim()
        if (text.isBlank()) return System.currentTimeMillis()
        val dayOffset = when {
            text.startsWith("前天") -> {
                text = text.removePrefix("前天").trim(); -2
            }
            text.startsWith("昨天") -> {
                text = text.removePrefix("昨天").trim(); -1
            }
            text.startsWith("今天") -> {
                text = text.removePrefix("今天").trim(); 0
            }
            else -> 0
        }
        val base = now.toLocalDate().plusDays(dayOffset.toLong())
        val timeMatch = Regex("(\\d{1,2}):(\\d{2})(?::(\\d{2}))?").find(text)
        var hour = timeMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
        val minute = timeMatch?.groupValues?.getOrNull(2)?.toIntOrNull() ?: 0
        val second = timeMatch?.groupValues?.getOrNull(3)?.toIntOrNull() ?: 0
        if (text.contains("下午") || text.contains("晚上") || text.contains("傍晚")) {
            if (hour in 1..11) hour += 12
        } else if (text.contains("上午") || text.contains("凌晨") || text.contains("早上")) {
            if (hour == 12) hour = 0
        }
        val datePart = Regex("\\d{4}-\\d{1,2}-\\d{1,2}|\\d{1,2}-\\d{1,2}").find(text)?.value
        var date = base
        if (datePart != null) {
            val parts = datePart.split("-").mapNotNull { it.toIntOrNull() }
            date = when (parts.size) {
                3 -> runCatching { LocalDate.of(parts[0], parts[1], parts[2]) }.getOrDefault(base)
                2 -> {
                    val candidate = runCatching { LocalDate.of(now.year, parts[0], parts[1]) }
                        .getOrDefault(base)
                    // 只有月日时，明显晚于今天就当作去年的账单。
                    if (candidate.isAfter(now.toLocalDate().plusDays(1))) candidate.minusYears(1) else candidate
                }
                else -> base
            }
        } else if (timeMatch == null) {
            return System.currentTimeMillis()
        }
        val dateTime = date.atTime(hour, minute, second)
        // 只有时间、没有日期的截图：时间还没到就按昨天。
        val finalTime = if (datePart == null && dayOffset == 0 && dateTime.isAfter(now.plusMinutes(1))) {
            dateTime.minusDays(1)
        } else {
            dateTime
        }
        return finalTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    private fun parseTextAmount(text: String): Double {
        if (text.isBlank()) return 0.0
        val patterns = listOf(
            Regex("(?:花了|花费|花|付款|支付|价格|一共|共)\\s*[¥￥]?\\s*([0-9]+(?:\\.[0-9]{1,2})?)"),
            Regex("[¥￥]\\s*([0-9]+(?:\\.[0-9]{1,2})?)")
        )
        patterns.forEach { regex ->
            regex.find(text)?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.let {
                if (it > 0.0 && it < 200000.0) return it
            }
        }
        return 0.0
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
        if (s.startsWith("```")) s = s.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val start = s.indexOf('{')
        val end = s.lastIndexOf('}')
        return if (start >= 0 && end > start) s.substring(start, end + 1) else s
    }
}
