package com.xiaoman.campus.data.bill

import com.xiaoman.campus.data.AppLogger
import com.xiaoman.campus.data.db.TransactionEntity
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class BillParseResult(
    val source: String,
    val transactions: List<TransactionEntity>,
    val warnings: List<String> = emptyList(),
    val skipped: Int = 0,
    val totalExpense: Double = 0.0,
    val totalIncome: Double = 0.0
)

object BillImporter {

    private val timeFormats = listOf(
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
        DateTimeFormatter.ofPattern("yyyy/M/d HH:mm:ss"),
        DateTimeFormatter.ofPattern("yyyy/M/d HH:mm"),
        DateTimeFormatter.ofPattern("yyyy-M-d HH:mm:ss"),
        DateTimeFormatter.ofPattern("yyyy-M-d HH:mm"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd"),
        DateTimeFormatter.ofPattern("yyyy/M/d"),
        DateTimeFormatter.ofPattern("yyyy-M-d"),
        DateTimeFormatter.ofPattern("yyyy年M月d日")
    )

    fun parse(bytes: ByteArray, fileName: String = ""): BillParseResult {
        if (bytes.size > 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()) {
            val inner = runCatching {
                java.util.zip.ZipInputStream(java.io.ByteArrayInputStream(bytes)).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory && (entry.name.endsWith(".csv", true) || entry.name.endsWith(".txt", true))) {
                            val content = zip.readBytes()
                            if (content.isNotEmpty()) return@use content
                        }
                        zip.closeEntry()
                        entry = zip.nextEntry
                    }
                    null
                }
            }.getOrNull()
            if (inner != null) {
                val parsed = parse(inner, fileName)
                return parsed.copy(warnings = listOf("已从压缩包中读取账单") + parsed.warnings)
            }
            return BillParseResult("账单", emptyList(), listOf("压缩包读不出来。如果账单压缩包有密码，请先在文件管理器里解压，再选择 CSV 文件"))
        }
        val text = decode(bytes)
        if (text.isBlank()) return BillParseResult("未知", emptyList(), listOf("文件内容为空"))
        val source = when {
            text.contains("微信支付") || text.contains("微信昵称") || fileName.contains("微信") -> "微信"
            text.contains("支付宝") || fileName.contains("支付宝") || fileName.contains("alipay", true) -> "支付宝"
            else -> "账单"
        }
        val delimiter = detectDelimiter(text)
        val rows = parseCsv(text, delimiter)
        if (rows.isEmpty()) return BillParseResult(source, emptyList(), listOf("没有读到表格行"))
        val headerIndex = rows.indexOfFirst { row ->
            val joined = row.joinToString("|").lowercase(Locale.CHINA)
            val hasAmount = joined.contains("金额") || joined.contains("amount") || joined.contains("money")
            val hasTime = joined.contains("时间") || joined.contains("日期") ||
                joined.contains("date") || joined.contains("time")
            hasAmount && hasTime
        }
        if (headerIndex < 0) {
            return BillParseResult(
                source, emptyList(),
                listOf("没找到账单表头。请选择微信/支付宝或常见记账 App 导出的 CSV，表头至少需要金额和时间/日期")
            )
        }
        val header = rows[headerIndex].map { normalizeHeader(it) }
        fun col(vararg keys: String): Int = header.indexOfFirst { h -> keys.any { h.contains(it.lowercase(Locale.CHINA)) } }
        val timeCol = col("交易时间", "交易创建时间", "付款时间", "记账时间", "时间", "日期", "date", "time")
        val directionCol = col("收/支", "收支", "收支类型", "方向", "type")
        val amountCol = col("交易金额", "金额", "amount", "money")
        val merchantCol = col("交易对方", "对方", "商户", "商家", "merchant")
        val productCol = col("商品名称", "商品", "说明", "description")
        val typeCol = col("交易类型", "类型", "category")
        val categoryCol = col("分类", "category", "类别")
        val statusCol = col("当前状态", "交易状态", "资金状态", "状态", "status")
        val tradeNoCol = col("交易单号", "交易号", "订单号", "order")
        val methodCol = col("支付方式", "账户", "account", "钱包")
        val remarkCol = col("备注", "note", "memo")
        if (amountCol < 0) {
            return BillParseResult(source, emptyList(), listOf("账单缺少金额列"))
        }
        val warnings = mutableListOf<String>()
        val result = mutableListOf<TransactionEntity>()
        val seen = mutableSetOf<String>()
        var skipped = 0
        var totalExpense = 0.0
        var totalIncome = 0.0

        rows.drop(headerIndex + 1).take(10_000).forEach { row ->
            if (row.size <= maxOf(directionCol, amountCol)) {
                skipped++
                return@forEach
            }
            val amountText = row.getOrNull(amountCol).orEmpty()
            val amount = parseAmount(amountText)
            if (amount == null || amount <= 0) {
                skipped++
                return@forEach
            }
            val directionRaw = if (directionCol >= 0) row.getOrNull(directionCol).orEmpty() else ""
            val status = if (statusCol >= 0) row.getOrNull(statusCol).orEmpty() else ""
            val direction = when {
                directionRaw.contains("收入") || directionRaw.contains("收款") ||
                    directionRaw.contains("入账") || directionRaw.equals("income", true) -> "income"
                directionRaw.contains("支出") || directionRaw.contains("付款") ||
                    directionRaw.contains("出账") || directionRaw.equals("expense", true) -> "expense"
                amountText.trim().startsWith("+") -> "income"
                amountText.trim().startsWith("-") -> "expense"
                // 通用记账 App 往往没有收/支列，默认按支出导入，用户可以再改。
                directionCol >= 0 -> {
                    skipped++
                    return@forEach
                }
                else -> "expense"
            }
            if (status.contains("关闭") || status.contains("失败") ||
                status.contains("已全额退款") || status.contains("退款成功")
            ) {
                skipped++
                return@forEach
            }
            val timeText = row.getOrNull(timeCol).orEmpty().trim()
            val time = parseTime(timeText)
            if (time <= 0) {
                skipped++
                return@forEach
            }
            val merchant = row.getOrNull(merchantCol).orEmpty().trim()
            val product = row.getOrNull(productCol).orEmpty().trim()
            val tradeType = row.getOrNull(typeCol).orEmpty().trim()
            val importedCategory = row.getOrNull(categoryCol).orEmpty().trim()
            val remark = row.getOrNull(remarkCol).orEmpty().trim()
            val method = row.getOrNull(methodCol).orEmpty().trim()
            val tradeNo = row.getOrNull(tradeNoCol).orEmpty().trim()
            val note = buildString {
                if (merchant.isNotBlank()) append(merchant)
                if (product.isNotBlank() && !merchant.contains(product) && product != "无") {
                    if (isNotEmpty()) append(" · ")
                    append(product.take(30))
                }
                if (noteIsEmpty(this) && tradeType.isNotBlank()) append(tradeType)
                if (isNotEmpty() && remark.isNotBlank() && !remark.contains("无")) append("（${remark.take(16)}）")
            }.take(80)
            val external = if (tradeNo.isNotBlank()) "$source|$tradeNo" else
                "$source|$time|${"%.2f".format(Locale.US, amount)}|$merchant|$product".hashCode().toString()
            if (!seen.add(external)) {
                skipped++
                return@forEach
            }
            val category = if (importedCategory.isNotBlank()) {
                normalizeImportedCategory(importedCategory, direction)
            } else {
                inferCategory("$merchant $product $tradeType $remark", direction)
            }
            val account = if (method.isNotBlank()) method.take(20) else source
            result.add(
                TransactionEntity(
                    type = direction,
                    amount = amount,
                    category = category,
                    account = account,
                    tags = "账单导入",
                    note = note,
                    time = time,
                    source = "bill",
                    externalId = external
                )
            )
            if (direction == "income") totalIncome += amount else totalExpense += amount
        }
        if (result.isEmpty()) warnings.add("没有可导入的收支记录，可能都是退款/关闭订单或格式不支持")
        if (skipped > 0) warnings.add("跳过了 $skipped 行无效/非收支记录")
        AppLogger.i("Bill", "解析账单：$source ${result.size} 笔，支出 ${"%.2f".format(totalExpense)}，收入 ${"%.2f".format(totalIncome)}")
        return BillParseResult(source, result, warnings, skipped, totalExpense, totalIncome)
    }

    private fun noteIsEmpty(builder: StringBuilder) = builder.isEmpty()

    private fun normalizeImportedCategory(raw: String, direction: String): String {
        val text = raw.trim()
        if (text.isBlank()) return if (direction == "income") "其他" else "其他"
        if (text.contains(" / ")) return text.take(24)
        val groups = listOf(
            "餐饮" to listOf("吃", "饭", "餐", "外卖", "奶茶", "咖啡", "零食", "水果", "食堂"),
            "购物" to listOf("购物", "淘宝", "京东", "拼多多", "日用", "服饰", "美妆", "数码"),
            "娱乐" to listOf("娱乐", "游戏", "电影", "KTV", "聚会", "旅行", "会员"),
            "学习" to listOf("学习", "书", "文具", "课程", "打印", "教育"),
            "交通" to listOf("交通", "公交", "地铁", "打车", "火车", "单车", "加油"),
            "住宿" to listOf("住宿", "房租", "水电", "宿舍"),
            "医疗" to listOf("医疗", "药", "医院", "门诊", "体检"),
            "通讯" to listOf("通讯", "话费", "流量", "宽带")
        )
        val group = groups.firstOrNull { (_, keys) -> keys.any { text.contains(it, true) } }?.first
            ?: if (direction == "income") "其他" else "其他"
        return "$group / ${text.take(10)}"
    }

    private fun decode(bytes: ByteArray): String {
        var data = bytes
        if (data.size >= 3 && data[0] == 0xEF.toByte() && data[1] == 0xBB.toByte() && data[2] == 0xBF.toByte()) {
            data = data.copyOfRange(3, data.size)
        }
        return try {
            val decoder = Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            decoder.decode(ByteBuffer.wrap(data)).toString()
        } catch (e: CharacterCodingException) {
            String(data, Charset.forName("GB18030"))
        }
    }

    private fun detectDelimiter(text: String): Char {
        val sample = text.lineSequence().take(80).joinToString("\n")
        val tabs = sample.count { it == '\t' }
        val commas = sample.count { it == ',' }
        return if (tabs > commas) '\t' else ','
    }

    private fun parseCsv(text: String, delimiter: Char): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val row = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                inQuotes && c == '"' && i + 1 < text.length && text[i + 1] == '"' -> {
                    cell.append('"'); i++
                }
                c == '"' -> inQuotes = !inQuotes
                !inQuotes && c == delimiter -> {
                    row.add(cell.toString().trim()); cell.clear()
                }
                !inQuotes && (c == '\n' || c == '\r') -> {
                    if (c == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    row.add(cell.toString().trim()); cell.clear()
                    if (row.any { it.isNotBlank() }) rows.add(row.toList())
                    row.clear()
                }
                else -> cell.append(c)
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) {
            row.add(cell.toString().trim())
            if (row.any { it.isNotBlank() }) rows.add(row.toList())
        }
        return rows
    }

    private fun normalizeHeader(text: String): String = text
        .replace(" ", "").replace("　", "")
        .replace("（", "(").replace("）", ")")
        .replace("：", ":")

    private fun parseAmount(text: String): Double? {
        val cleaned = text.replace("¥", "").replace("￥", "").replace("元", "")
            .replace(",", "").replace(" ", "").trim()
        return cleaned.toDoubleOrNull()
    }

    private fun parseTime(text: String): Long {
        val clean = text.trim().replace("T", " ")
        timeFormats.forEach { fmt ->
            runCatching {
                LocalDateTime.parse(clean, fmt)
                    .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }.onSuccess { return it }
        }
        val normalized = clean.replace("/", "-")
        return runCatching {
            LocalDateTime.parse(normalized.substring(0, 16), DateTimeFormatter.ofPattern("yyyy-M-d HH:mm"))
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        }.getOrDefault(0L)
    }

    private fun inferCategory(text: String, direction: String): String {
        if (direction == "income") {
            return when {
                text.contains("红包") || text.contains("转账") -> "红包"
                text.contains("退款") -> "退款"
                text.contains("工资") || text.contains("兼职") -> "兼职"
                text.contains("奖学金") -> "奖学金"
                else -> "其他"
            }
        }
        val t = text
        return when {
            listOf("美团", "饿了么", "餐厅", "餐饮", "饭店", "米饭", "面馆", "奶茶", "咖啡", "星巴克", "瑞幸", "蜜雪", "肯德基", "麦当劳", "汉堡", "烧烤", "火锅", "小吃", "水果", "早点", "食堂").any { t.contains(it) } -> "餐饮"
            listOf("滴滴", "出租", "地铁", "公交", "12306", "铁路", "加油", "停车", "单车", "哈啰", "高德打车").any { t.contains(it) } -> "交通"
            listOf("淘宝", "天猫", "京东", "拼多多", "唯品会", "闲鱼", "超市", "便利店", "商城", "旗舰店", "百货", "优衣库", "名创优品").any { t.contains(it) } -> "购物"
            listOf("书店", "文具", "打印", "教育", "课程", "知网", "考试", "图书馆", "学费", "培训").any { t.contains(it) } -> "学习"
            listOf("电影", "影院", "游戏", "steam", "KTV", "演出", "门票", "爱奇艺", "腾讯视频", "哔哩", "音乐", "桌游").any { t.contains(it, true) } -> "娱乐"
            listOf("移动", "联通", "电信", "话费", "流量", "宽带").any { t.contains(it) } -> "通讯"
            listOf("医院", "药房", "诊所", "体检", "健康").any { t.contains(it) } -> "医疗"
            listOf("酒店", "宾馆", "民宿", "房租", "公寓", "水费", "电费").any { t.contains(it) } -> "住宿"
            listOf("红包", "转账", "礼物").any { t.contains(it) } -> "人情"
            else -> "其他"
        }
    }
}
