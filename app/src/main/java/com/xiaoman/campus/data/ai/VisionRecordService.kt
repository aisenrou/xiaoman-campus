package com.xiaoman.campus.data.ai

import com.xiaoman.campus.data.AppLogger
import com.xiaoman.campus.data.LedgerRepository
import com.xiaoman.campus.data.SettingsStore
import com.xiaoman.campus.data.body.BodyCalculator
import com.xiaoman.campus.data.db.TransactionEntity
import com.xiaoman.campus.data.model.FoodNutrients
import com.xiaoman.campus.data.model.MealType
import com.xiaoman.campus.data.model.Nutrition
import com.xiaoman.campus.data.model.ParsedFood
import com.xiaoman.campus.data.model.ParsedLedger
import com.xiaoman.campus.data.model.ParsedMeal
import com.xiaoman.campus.data.model.QuickParseResult
import org.json.JSONObject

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
    private val ledgerRepository: LedgerRepository
) {
    suspend fun record(imageDataUrl: String, userText: String): Result<String> {
        val settings = settingsStore.current()
        if (!settings.visionEnabled) return Result.success("")
        val body = BodyCalculator.targets(settings)
        val micro = BodyCalculator.microTargets(settings)
        val system = """
你是小满的识图记录器。只输出一个 JSON 对象，不要 markdown，不要解释。
先判断图片：
- 食物/饮料/一餐：kind="food"
- 支付截图/账单/小票：kind="bill"
- 其他：kind="none"

JSON 结构：
{
  "kind":"food|bill|none",
  "food":{
    "mealType":"早餐|午餐|晚餐|夜宵|奶茶|加餐|饮品",
    "amount":0,
    "items":[{"name":"", "grams":0, "per100g":{"kcal":0,"protein":0,"fat":0,"carbs":0,"sugar":0,"sodium":0,"fiber":0,"va":0,"vc":0,"ve":0,"vb1":0,"vb2":0,"calcium":0,"iron":0,"zinc":0,"potassium":0}}]
  },
  "bills":[{"amount":0,"direction":"expense|income","merchant":"","note":"","category":"餐饮 / 午餐"}],
  "reply":"一句自然的短话"
}
食物要求：按图片里的份量估 grams，per100g 必填 16 项；如果图片里还有价格，填 food.amount，否则 0。
账单要求：只识别图片里明确出现的金额、方向、商户；不要编造。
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
            "food" -> recordFood(json)
            "bill" -> recordBills(json)
            else -> Result.success("")
        }
    }

    private suspend fun recordFood(json: JSONObject): Result<String> {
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
        val amount = food.optDouble("amount", 0.0)
        val now = System.currentTimeMillis()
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
        for (i in 0 until bills.length()) {
            val o = bills.optJSONObject(i) ?: continue
            val amount = o.optDouble("amount", 0.0)
            if (amount <= 0) continue
            val direction = if (o.optString("direction") == "income") "income" else "expense"
            val merchant = o.optString("merchant").trim()
            val note = o.optString("note").trim()
            val category = o.optString("category").trim().ifBlank { "其他" }
            val external = "vision|${System.currentTimeMillis()}|$amount|$merchant|$i"
            ledgerRepository.add(
                TransactionEntity(
                    type = direction,
                    amount = amount.coerceIn(0.01, 200000.0),
                    category = category,
                    account = "图片账单",
                    tags = "识图账单",
                    note = listOf(merchant, note).filter { it.isNotBlank() }.joinToString(" · ").take(80),
                    time = System.currentTimeMillis(),
                    source = "vision",
                    externalId = external
                )
            )
            count++
            total += amount
        }
        return if (count == 0) Result.success("") else Result.success("识图记下 $count 笔账单，共 ¥${"%.2f".format(total)}")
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
