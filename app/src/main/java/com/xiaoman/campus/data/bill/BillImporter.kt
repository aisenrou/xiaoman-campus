package com.xiaoman.campus.data.bill

import com.xiaoman.campus.data.AppLogger
import com.xiaoman.campus.data.db.TransactionEntity
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.zip.ZipInputStream
import kotlin.math.roundToLong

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
            // 微信现在默认导出 XLSX；先按 XLSX 解析，失败再兼容旧版压缩包里的 CSV。
            val xlsxRows = runCatching { parseXlsx(bytes) }.getOrNull()
            if (!xlsxRows.isNullOrEmpty()) {
                val tsv = xlsxRows.joinToString("\n") { row ->
                    row.joinToString("\t") { cell ->
                        cell.replace("\t", " ").replace("\n", " ").replace("\r", " ").replace("\"", "'")
                    }
                }
                val parsed = parse(tsv.toByteArray(Charsets.UTF_8), fileName)
                return parsed.copy(
                    warnings = listOf("已从 XLSX 表格读取账单") + parsed.warnings
                )
            }
            val inner = runCatching {
                ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory && (
                            entry.name.endsWith(".csv", true) ||
                                entry.name.endsWith(".txt", true) ||
                                entry.name.endsWith(".tsv", true)
                            )
                        ) {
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
            return BillParseResult(
                "账单", emptyList(),
                listOf("文件读不出来。微信/支付宝请导出 XLSX 或 CSV；如果下载的是有密码的压缩包，请先在文件管理器里解压")
            )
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
        val warnings = mutableListOf<String>()
        val headerIndex = rows.indexOfFirst { row ->
            val joined = row.joinToString("|").lowercase(Locale.CHINA)
            val hasAmount = joined.contains("金额") || joined.contains("amount") || joined.contains("money")
            val hasTime = joined.contains("时间") || joined.contains("日期") ||
                joined.contains("date") || joined.contains("time")
            hasAmount && hasTime
        }
        val columns = if (headerIndex >= 0) {
            columnsFromHeader(rows[headerIndex], headerIndex + 1)
        } else {
            // 很多记账 App 导出时没有表头，按每列的内容自动判断时间、金额、收支和分类。
            val inferred = inferColumns(rows)
                ?: return BillParseResult(
                    source, emptyList(),
                    listOf("这个文件没有表头，也没能认出时间和金额列。每行至少要有时间和金额，例如：支出 三餐 24.5 2026-12-08 16:12")
                )
            warnings.add("文件没有表头，已自动识别列（时间第 ${inferred.timeCol + 1} 列、金额第 ${inferred.amountCol + 1} 列）")
            inferred
        }
        if (columns.amountCol < 0) {
            return BillParseResult(source, emptyList(), listOf("账单缺少金额列"))
        }
        val result = mutableListOf<TransactionEntity>()
        val seen = mutableSetOf<String>()
        var skipped = 0
        var totalExpense = 0.0
        var totalIncome = 0.0

        rows.drop(columns.startRow).take(10_000).forEach { row ->
            val amountText = row.getOrNull(columns.amountCol).orEmpty()
            val parsedAmount = parseAmount(amountText)
            if (parsedAmount == null || parsedAmount == 0.0) {
                skipped++
                return@forEach
            }
            val amount = kotlin.math.abs(parsedAmount)
            val directionRaw = if (columns.directionCol >= 0) row.getOrNull(columns.directionCol).orEmpty() else ""
            val status = if (columns.statusCol >= 0) row.getOrNull(columns.statusCol).orEmpty() else ""
            val direction = when {
                directionRaw.contains("收入") || directionRaw.contains("收款") ||
                    directionRaw.contains("入账") || directionRaw.contains("转入") ||
                    directionRaw.equals("income", true) || directionRaw.equals("credit", true) -> "income"
                directionRaw.contains("支出") || directionRaw.contains("付款") ||
                    directionRaw.contains("出账") || directionRaw.contains("转出") ||
                    directionRaw.equals("expense", true) || directionRaw.equals("debit", true) -> "expense"
                amountText.trim().startsWith("+") -> "income"
                amountText.trim().startsWith("-") -> "expense"
                // 通用记账 App 往往没有收/支列，默认按支出导入，用户可以再改。
                columns.directionCol >= 0 -> {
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
            val timeText = row.getOrNull(columns.timeCol).orEmpty().trim()
            val time = parseTime(timeText)
            if (time <= 0) {
                skipped++
                return@forEach
            }
            val merchant = row.getOrNull(columns.merchantCol).orEmpty().trim()
            val product = row.getOrNull(columns.productCol).orEmpty().trim()
            val tradeType = row.getOrNull(columns.typeCol).orEmpty().trim()
            val importedCategory = row.getOrNull(columns.categoryCol).orEmpty().trim()
            val remark = row.getOrNull(columns.remarkCol).orEmpty().trim()
            val method = row.getOrNull(columns.methodCol).orEmpty().trim()
            val tradeNo = row.getOrNull(columns.tradeNoCol).orEmpty().trim()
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

    private data class ColumnMap(
        val startRow: Int,
        val timeCol: Int,
        val amountCol: Int,
        val directionCol: Int = -1,
        val merchantCol: Int = -1,
        val productCol: Int = -1,
        val typeCol: Int = -1,
        val categoryCol: Int = -1,
        val statusCol: Int = -1,
        val tradeNoCol: Int = -1,
        val methodCol: Int = -1,
        val remarkCol: Int = -1
    )

    private fun columnsFromHeader(headerRow: List<String>, startRow: Int): ColumnMap {
        val header = headerRow.map { normalizeHeader(it) }
        fun col(vararg keys: String): Int =
            header.indexOfFirst { h -> keys.any { h.contains(it.lowercase(Locale.CHINA)) } }
        return ColumnMap(
            startRow = startRow,
            timeCol = col("交易时间", "交易创建时间", "付款时间", "记账时间", "时间", "日期", "date", "time"),
            directionCol = col("收/支", "收支", "收支类型", "方向", "type"),
            amountCol = col("交易金额", "金额", "amount", "money"),
            merchantCol = col("交易对方", "对方", "商户", "商家", "merchant"),
            productCol = col("商品名称", "商品", "说明", "description"),
            typeCol = col("交易类型", "类型", "category"),
            categoryCol = col("分类", "category", "类别"),
            statusCol = col("当前状态", "交易状态", "资金状态", "状态", "status"),
            tradeNoCol = col("交易单号", "交易号", "订单号", "order"),
            methodCol = col("支付方式", "账户", "account", "钱包"),
            remarkCol = col("备注", "note", "memo")
        )
    }

    /**
     * 没有表头时，按每一列的内容猜角色。
     * 例如「支出 三餐 24.5 2026-12-08 16:12 面包」也能识别。
     */
    private fun inferColumns(rows: List<List<String>>): ColumnMap? {
        val dataRows = rows.asSequence()
            .filter { row -> row.count { it.isNotBlank() } >= 2 }
            .take(400)
            .toList()
        if (dataRows.isEmpty()) return null
        val width = dataRows.maxOf { it.size }.coerceAtMost(40)
        val timeHits = IntArray(width)
        val amountHits = IntArray(width)
        val directionHits = IntArray(width)
        val categoryHits = IntArray(width)
        val textHits = IntArray(width)
        dataRows.forEach { row ->
            for (index in 0 until width) {
                val raw = row.getOrNull(index)?.trim().orEmpty()
                if (raw.isBlank()) continue
                val isDate = looksLikeDate(raw)
                val isAmount = !isDate && parseAmount(raw)?.let { it != 0.0 } == true
                val isDirection = isDirectionCell(raw)
                val isCategory = !isDate && !isAmount && !isDirection && isCategoryCell(raw)
                if (isDate) timeHits[index]++
                if (isAmount) amountHits[index]++
                if (isDirection) directionHits[index]++
                if (isCategory) categoryHits[index]++
                if (!isDate && !isAmount && !isDirection && !isCategory) textHits[index]++
            }
        }
        val threshold = maxOf(1, dataRows.size * 2 / 5)
        val timeCol = (0 until width).filter { timeHits[it] >= threshold }
            .maxByOrNull { timeHits[it] } ?: return null
        val amountCol = (0 until width)
            .filter { it != timeCol && amountHits[it] >= threshold }
            .maxByOrNull { amountHits[it] } ?: return null
        val directionCol = (0 until width)
            .filter { it != timeCol && it != amountCol && directionHits[it] >= threshold }
            .maxByOrNull { directionHits[it] } ?: -1
        val categoryCol = (0 until width)
            .filter {
                it != timeCol && it != amountCol && it != directionCol &&
                    categoryHits[it] >= maxOf(1, dataRows.size / 4)
            }
            .maxByOrNull { categoryHits[it] } ?: -1
        val noteCol = (0 until width)
            .filter {
                it != timeCol && it != amountCol && it != directionCol && it != categoryCol &&
                    textHits[it] >= maxOf(1, dataRows.size / 5)
            }
            .maxByOrNull { textHits[it] } ?: -1
        return ColumnMap(
            startRow = 0,
            timeCol = timeCol,
            amountCol = amountCol,
            directionCol = directionCol,
            productCol = noteCol,
            categoryCol = categoryCol
        )
    }

    private val categoryHints = listOf(
        "餐饮", "早餐", "午餐", "晚餐", "夜宵", "三餐", "零食", "奶茶", "咖啡", "水果", "食堂", "外卖",
        "购物", "日用", "服饰", "美妆", "数码", "网购", "淘宝", "京东", "拼多多",
        "娱乐", "游戏", "电影", "聚会", "旅行", "会员",
        "学习", "书籍", "文具", "课程", "打印", "教育",
        "交通", "公交", "地铁", "打车", "火车", "单车", "加油",
        "住宿", "房租", "水电", "宿舍", "通讯", "通信", "话费", "流量", "宽带",
        "医疗", "药店", "医院", "健康", "人情", "礼物", "红包", "工资", "兼职", "奖学金", "退款",
        "赈灾粮", "其他"
    )

    private fun isDirectionCell(raw: String): Boolean {
        val text = raw.trim().lowercase(Locale.ROOT)
        if (text.length > 8) return false
        if (text == "支" || text == "收") return true
        return listOf("支出", "收入", "付款", "收款", "消费", "入账", "出账", "expense", "income", "debit", "credit")
            .any { text.contains(it) }
    }

    private fun isCategoryCell(raw: String): Boolean {
        val text = raw.trim()
        if (text.length > 12 || parseAmount(text) != null) return false
        return categoryHints.any { text.contains(it, true) }
    }

    private fun looksLikeDate(raw: String): Boolean {
        val text = raw.trim()
        if (text.isEmpty()) return false
        if (text.any { it == '-' || it == '/' || it == '年' || it == ':' }) return parseTime(text) > 0
        if (text.length in 10..13 && text.all { it.isDigit() }) return true
        val value = text.toDoubleOrNull() ?: return false
        return value in 20000.0..80000.0
    }

    private fun normalizeImportedCategory(raw: String, direction: String): String {
        val text = raw.trim()
        if (text.isBlank()) return "其他"
        if (text.contains(" / ")) return text.take(24)
        if (direction == "income") {
            return when {
                text.contains("红包") -> "红包"
                text.contains("退款") -> "退款"
                text.contains("奖学金") -> "奖学金"
                text.contains("赈灾粮") || text.contains("生活费") -> "赈灾粮"
                text.contains("工资") || text.contains("薪") || text.contains("兼职") ||
                    text.contains("劳务") -> "兼职"
                else -> "其他"
            }
        }
        val groups = listOf(
            "餐饮" to listOf("吃", "饭", "餐", "外卖", "奶茶", "咖啡", "零食", "水果", "食堂"),
            "购物" to listOf("购物", "淘宝", "京东", "拼多多", "日用", "服饰", "美妆", "数码"),
            "娱乐" to listOf("娱乐", "游戏", "电影", "KTV", "聚会", "旅行", "会员"),
            "学习" to listOf("学习", "书", "文具", "课程", "打印", "教育"),
            "交通" to listOf("交通", "公交", "地铁", "打车", "火车", "单车", "加油"),
            "住宿" to listOf("住宿", "房租", "水电", "宿舍"),
            "医疗" to listOf("医疗", "药", "医院", "门诊", "体检"),
            "通讯" to listOf("通讯", "通信", "话费", "流量", "宽带")
        )
        val group = groups.firstOrNull { (_, keys) -> keys.any { text.contains(it, true) } }?.first
            ?: if (direction == "income") "其他" else "其他"
        return "$group / ${text.take(10)}"
    }

    /** 读取 XLSX 的第一张工作表；不依赖 Apache POI，任何安卓机都能用。 */
    private fun parseXlsx(bytes: ByteArray): List<List<String>>? {
        var sharedBytes: ByteArray? = null
        var sheetBytes: ByteArray? = null
        var isXlsx = false
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                when {
                    entry.name == "xl/workbook.xml" -> isXlsx = true
                    entry.name == "xl/sharedStrings.xml" -> sharedBytes = zip.readBytes()
                    entry.name.startsWith("xl/worksheets/sheet") &&
                        entry.name.endsWith(".xml") && sheetBytes == null -> sheetBytes = zip.readBytes()
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        if (!isXlsx && sheetBytes == null) return null
        val sheet = sheetBytes ?: return null
        val shared = sharedBytes?.let { runCatching { parseSharedStrings(it) }.getOrDefault(emptyList()) }
            ?: emptyList()
        return runCatching { parseWorksheet(sheet, shared) }.getOrNull()?.takeIf { it.isNotEmpty() }
    }

    private fun newParser(bytes: ByteArray): XmlPullParser {
        val parser = XmlPullParserFactory.newInstance().newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        return parser
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val parser = newParser(bytes)
        val result = mutableListOf<String>()
        var inSi = false
        var collect = false
        val current = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "si" -> {
                        inSi = true
                        current.setLength(0)
                    }
                    "t" -> if (inSi) collect = true
                }
                XmlPullParser.TEXT -> if (collect) current.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name) {
                    "t" -> collect = false
                    "si" -> {
                        result.add(current.toString())
                        current.setLength(0)
                        inSi = false
                    }
                }
            }
            event = parser.next()
        }
        return result
    }

    private fun parseWorksheet(bytes: ByteArray, shared: List<String>): List<List<String>> {
        val parser = newParser(bytes)
        val rows = mutableListOf<List<String>>()
        var row: MutableList<String>? = null
        var cellRef = ""
        var cellType = ""
        var inValue = false
        var inText = false
        val cell = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "row" -> row = mutableListOf()
                    "c" -> {
                        cellRef = parser.getAttributeValue(null, "r").orEmpty()
                        cellType = parser.getAttributeValue(null, "t").orEmpty()
                        cell.setLength(0)
                        inValue = false
                        inText = false
                    }
                    "v" -> inValue = true
                    "t" -> inText = true
                }
                XmlPullParser.TEXT -> if (inValue || inText) cell.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name) {
                    "v" -> inValue = false
                    "t" -> inText = false
                    "c" -> {
                        val raw = cell.toString()
                        val value = if (cellType == "s") {
                            shared.getOrNull(raw.trim().toIntOrNull() ?: -1).orEmpty()
                        } else raw
                        val target = row
                        if (target != null && value.isNotBlank()) {
                            val index = columnIndex(cellRef).takeIf { it >= 0 } ?: target.size
                            if (index in 0..99) {
                                while (target.size <= index) target.add("")
                                target[index] = value
                            }
                        }
                    }
                    "row" -> {
                        row?.let { if (it.any { v -> v.isNotBlank() }) rows.add(it.toList()) }
                        row = null
                        if (rows.size >= 20_000) return rows
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun columnIndex(ref: String): Int {
        var value = 0
        var count = 0
        for (c in ref) {
            if (c.isLetter()) {
                value = value * 26 + (c.uppercaseChar() - 'A' + 1)
                count++
            } else if (count > 0) break
        }
        return if (count == 0) -1 else value - 1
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
        // 有些 App 导出的是 10 位秒级或 13 位毫秒级时间戳。
        clean.toLongOrNull()?.let { epoch ->
            if (epoch in 1_000_000_000_000L..9_999_999_999_999L) return epoch
            if (epoch in 1_000_000_000L..9_999_999_999L) return epoch * 1000
        }
        // Excel/XLSX 的日期有时是数字序列，例如 45678.5，转成对应时间。
        clean.toDoubleOrNull()?.let { serial ->
            if (serial in 1.0..80000.0) {
                val base = LocalDate.of(1899, 12, 30)
                val days = serial.toLong()
                val fraction = serial - days
                val dateTime = base.plusDays(days).atStartOfDay()
                    .plusSeconds((fraction * 86400.0).roundToLong())
                return dateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }
        }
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
