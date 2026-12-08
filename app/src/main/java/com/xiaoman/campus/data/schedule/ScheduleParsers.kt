package com.xiaoman.campus.data.schedule

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.xiaoman.campus.data.AppLogger
import com.xiaoman.campus.data.DateUtils
import org.jsoup.Jsoup
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

data class ParsedCourse(
    val name: String,
    val teacher: String = "",
    val location: String = "",
    val dayOfWeek: Int = 1,
    val startSlot: Int = 1,
    val endSlot: Int = 2,
    val startWeek: Int = 1,
    val endWeek: Int = 16,
    val weekType: String = "ALL",
    val color: Int = 0,
    val note: String = ""
)

data class ScheduleParseResult(
    val courses: List<ParsedCourse>,
    val warnings: List<String> = emptyList(),
    val format: String = "未知",
    val suggestedSemesterStart: String? = null
)

data class SectionTime(val index: Int, val label: String, val start: String, val end: String)

data class SpecialPeriod(val label: String, val start: String, val end: String)

object SectionTimes {
    val defaultSections = listOf(
        SectionTime(1, "第1节", "08:00", "08:45"),
        SectionTime(2, "第2节", "08:55", "09:40"),
        SectionTime(3, "第3节", "10:00", "10:45"),
        SectionTime(4, "第4节", "10:55", "11:40"),
        SectionTime(5, "第5节", "14:00", "14:45"),
        SectionTime(6, "第6节", "14:55", "15:40"),
        SectionTime(7, "第7节", "16:00", "16:45"),
        SectionTime(8, "第8节", "16:55", "17:40"),
        SectionTime(9, "第9节", "19:00", "19:45"),
        SectionTime(10, "第10节", "19:55", "20:40"),
        SectionTime(11, "第11节", "20:50", "21:35"),
        SectionTime(12, "第12节", "21:45", "22:30")
    )

    private var custom by androidx.compose.runtime.mutableStateOf(defaultSections)
    val sections: List<SectionTime> get() = custom

    /** 早自习、午休、晚自习等非课程时段。 */
    val defaultSpecialPeriods = listOf(
        SpecialPeriod("早自习", "07:20", "07:50"),
        SpecialPeriod("午休", "12:00", "13:40"),
        SpecialPeriod("晚自习", "19:00", "21:00")
    )
    private var specialCustom by androidx.compose.runtime.mutableStateOf<List<SpecialPeriod>>(emptyList())
    val specialPeriods: List<SpecialPeriod> get() = specialCustom

    fun configure(raw: String) {
        val parsed = parse(raw)
        if (parsed.isNotEmpty()) custom = parsed
    }

    fun configureSpecial(raw: String) {
        specialCustom = parseSpecial(raw)
    }

    fun parseSpecial(raw: String): List<SpecialPeriod> {
        if (raw.isBlank()) return emptyList()
        return raw.split('|').mapNotNull { piece ->
            val parts = piece.split('=')
            if (parts.size != 2) return@mapNotNull null
            val label = parts[0].trim()
            val range = parts[1].trim().split('-', '~').map { it.trim() }
            val start = range.getOrNull(0).orEmpty()
            val end = range.getOrNull(1).orEmpty()
            if (label.isBlank() || !validTime(start) || !validTime(end)) null
            else SpecialPeriod(label, start, end)
        }
    }

    fun serializeSpecial(list: List<SpecialPeriod>): String =
        list.joinToString("|") { "${it.label}=${it.start}-${it.end}" }

    fun reset() {
        custom = defaultSections
        specialCustom = emptyList()
    }

    fun parse(raw: String): List<SectionTime> {
        if (raw.isBlank()) return emptyList()
        val parts = raw.split(',', '\n').map { it.trim() }.filter { it.isNotBlank() }
        // 支持不同学校：每天 6~16 节都可以自定义。
        if (parts.size !in 6..16) return emptyList()
        val result = parts.mapIndexed { index, piece ->
            val pair = piece.split('-', '~').map { it.trim() }
            val start = pair.getOrNull(0).orEmpty()
            val end = pair.getOrNull(1).orEmpty()
            if (!validTime(start) || !validTime(end)) return emptyList()
            SectionTime(index + 1, "第${index + 1}节", start, end)
        }
        return result
    }

    fun serialize(list: List<SectionTime>): String =
        list.sortedBy { it.index }.joinToString(",") { "${it.start}-${it.end}" }

    private fun validTime(s: String): Boolean =
        Regex("^([01]\\d|2[0-3]):[0-5]\\d$").matches(s)

    fun label(slot: Int): String = sections.firstOrNull { it.index == slot }?.label ?: "第${slot}节"
    fun timeRange(start: Int, end: Int): String {
        val s = sections.firstOrNull { it.index == start }?.start ?: ""
        val e = sections.firstOrNull { it.index == end }?.end ?: ""
        return if (s.isBlank()) "" else "$s-$e"
    }
}

object ScheduleParsers {

    private const val FORMAT_ICS = "ICS 日历"
    private const val FORMAT_TEXT = "文本 / WakeUp"
    private const val FORMAT_HTML = "教务系统网页"
    private const val FORMAT_JSON = "JSON"

    fun detect(fileName: String, content: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val head = content.trimStart().take(200)
        return when {
            ext == "ics" || head.contains("BEGIN:VCALENDAR", true) -> FORMAT_ICS
            ext == "html" || ext == "htm" || head.startsWith("<") -> FORMAT_HTML
            ext == "json" || head.startsWith("[") || head.startsWith("{") -> FORMAT_JSON
            else -> FORMAT_TEXT
        }
    }

    fun parse(content: String, fileName: String, semesterStart: String): ScheduleParseResult {
        val format = detect(fileName, content)
        AppLogger.i("ScheduleImport", "开始解析课表，格式：$format，长度 ${content.length}")
        return when (format) {
            FORMAT_ICS -> parseIcs(content, semesterStart)
            FORMAT_HTML -> parseHtml(content, semesterStart)
            FORMAT_JSON -> parseJson(content, semesterStart)
            else -> parseText(content, semesterStart)
        }
    }

    // ---------------- ICS ----------------

    private fun parseIcs(raw: String, semesterStart: String): ScheduleParseResult {
        val warnings = mutableListOf<String>()
        val text = raw.replace("\r\n", "\n").replace("\r", "\n")
            .replace(Regex("\n[ \t]"), "")
        val events = Regex("BEGIN:VEVENT([\\s\\S]*?)END:VEVENT").findAll(text).map { it.groupValues[1] }.toList()
        if (events.isEmpty()) return ScheduleParseResult(emptyList(), listOf("没有在文件里找到日历事件"), FORMAT_ICS)

        var earliest: LocalDate? = null
        val courses = mutableListOf<ParsedCourse>()
        val baseStart = semesterStart.ifBlank { "" }
        for (block in events) {
            val props = mutableMapOf<String, String>()
            block.lines().forEach { line ->
                val idx = line.indexOf(':')
                if (idx > 0) {
                    val key = line.substring(0, idx).substringBefore(';').uppercase()
                    val value = line.substring(idx + 1)
                    if (key.isNotBlank()) props[key] = value
                }
            }
            val summary = unescapeIcs(props["SUMMARY"] ?: "").trim()
            if (summary.isBlank()) continue
            val dtStartRaw = props["DTSTART"] ?: continue
            val dtEndRaw = props["DTEND"]
            val start = parseIcsDateTime(dtStartRaw) ?: continue
            val end = dtEndRaw?.let { parseIcsDateTime(it) } ?: start.plusMinutes(90)
            val eventDate = start.toLocalDate()
            if (earliest == null || eventDate.isBefore(earliest)) earliest = eventDate
            val location = unescapeIcs(props["LOCATION"] ?: "").trim()
            val description = unescapeIcs(props["DESCRIPTION"] ?: "")
            val teacher = Regex("(?:教师|老师|授课教师)[:：]\\s*([^\\n;]+)").find(description)?.groupValues?.get(1)?.trim() ?: ""
            val rrule = props["RRULE"] ?: ""
            val byDay = Regex("BYDAY=([^;]+)").find(rrule)?.groupValues?.get(1)
                ?.split(',')?.mapNotNull { dayCode(it.trim()) }?.distinct()
            val interval = Regex("INTERVAL=(\\d+)").find(rrule)?.groupValues?.get(1)?.toIntOrNull() ?: 1
            val weekType = when {
                interval >= 2 && interval % 2 == 0 -> "INTERVAL"
                else -> "ALL"
            }
            val days = if (byDay.isNullOrEmpty()) listOf(start.dayOfWeek.value) else byDay
            val (startWeek, endWeek) = if (baseStart.isNotBlank()) {
                val startWeek = weekOfDay(eventDate, baseStart)
                val endWeekFromRule = rruleEndWeek(rrule, eventDate, startWeek, interval)
                startWeek to endWeekFromRule
            } else {
                1 to (1 + 15 * interval)
            }
            for (day in days) {
                courses.add(
                    ParsedCourse(
                        name = cleanCourseName(summary),
                        teacher = teacher,
                        location = location,
                        dayOfWeek = day,
                        startSlot = slotOfTime(start.toLocalTime()),
                        endSlot = slotOfTime(end.minusMinutes(1).toLocalTime()),
                        startWeek = startWeek.coerceIn(1, 30),
                        endWeek = endWeek.coerceIn(startWeek, 30),
                        weekType = if (weekType == "INTERVAL" && interval % 2 == 0)
                            if (startWeek % 2 == 1) "ODD" else "EVEN" else "ALL",
                        note = if (interval > 2) "每${interval}周" else ""
                    )
                )
            }
        }
        val suggested = earliest?.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))?.format(DateUtils.dayFmt)
        if (courses.isEmpty()) warnings.add("识别到了事件，但没解析出有效课程（可能不是课表日历）")
        return ScheduleParseResult(dedupe(courses), warnings, FORMAT_ICS, suggested)
    }

    private fun parseIcsDateTime(raw: String): LocalDateTime? {
        var v = raw.trim()
        val isUtc = v.endsWith("Z")
        if (isUtc) v = v.dropLast(1)
        val clean = v.replace("-", "").replace(":", "")
        return runCatching {
            val ldt = when {
                clean.length >= 15 -> LocalDateTime.parse(clean.substring(0, 15), DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss"))
                clean.length >= 13 -> LocalDateTime.parse(clean.substring(0, 13), DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmm"))
                else -> LocalDate.parse(clean.substring(0, 8), DateTimeFormatter.ofPattern("yyyyMMdd")).atStartOfDay()
            }
            if (isUtc) ldt.atZone(ZoneId.of("UTC")).withZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime() else ldt
        }.getOrNull()
    }

    private fun rruleEndWeek(rrule: String, firstDate: LocalDate, startWeek: Int, interval: Int): Int {
        val until = Regex("UNTIL=([^;]+)").find(rrule)?.groupValues?.get(1)
        val count = Regex("COUNT=(\\d+)").find(rrule)?.groupValues?.get(1)?.toIntOrNull()
        if (until != null) {
            parseIcsDateTime(until)?.let { end ->
                val weeks = (ChronoUnit.DAYS.between(firstDate, end.toLocalDate()) / 7 + 1).toInt()
                return (startWeek + weeks - 1).coerceAtLeast(startWeek)
            }
        }
        if (count != null) return startWeek + (count - 1) * interval
        return startWeek + 15 * interval
    }

    private fun slotOfTime(t: LocalTime): Int {
        val starts = SectionTimes.sections.map { LocalTime.parse(it.start) }
        var slot = 1
        starts.forEachIndexed { i, s -> if (!t.isBefore(s)) slot = i + 1 }
        return slot.coerceIn(1, 12)
    }

    private fun dayCode(code: String): Int? = when (code.uppercase()) {
        "MO" -> 1; "TU" -> 2; "WE" -> 3; "TH" -> 4; "FR" -> 5; "SA" -> 6; "SU" -> 7
        else -> null
    }

    private fun unescapeIcs(s: String): String = s
        .replace("\\n", "\n").replace("\\N", "\n")
        .replace("\\,", ",").replace("\\;", ";").replace("\\\\", "\\")

    // ---------------- 文本 / WakeUp ----------------

    private fun parseText(raw: String, semesterStart: String): ScheduleParseResult {
        val warnings = mutableListOf<String>()
        val normalized = raw.replace("\r\n", "\n").replace("\r", "\n")
        val blocks = normalized.split(Regex("\n\\s*\n")).map { it.trim() }.filter { it.isNotBlank() }
        val candidates = mutableListOf<String>()
        candidates.addAll(blocks)
        blocks.forEach { b ->
            val lines = b.lines().map { it.trim() }.filter { it.isNotBlank() }
            if (lines.size > 1) candidates.addAll(lines)
        }
        val courses = mutableListOf<ParsedCourse>()
        for (candidate in candidates.distinct()) {
            val parsed = parseTextBlock(candidate, semesterStart) ?: continue
            courses.addAll(parsed)
        }
        val result = dedupe(courses)
        if (result.isEmpty()) {
            warnings.add("没有识别出课程。可以试试粘贴含「周一 / 第1-2节 / 1-16周」的内容")
        }
        return ScheduleParseResult(result, warnings, FORMAT_TEXT)
    }

    private fun parseTextBlock(text: String, semesterStart: String): List<ParsedCourse>? {
        val day = parseDay(text) ?: return null
        val slotMatch = Regex("(?:第)?\\s*(\\d{1,2})\\s*[-~至到]\\s*(\\d{1,2})\\s*节").find(text)
        val singleSlot = Regex("(?:第)?\\s*(\\d{1,2})\\s*节").find(text)
        val startSlot = slotMatch?.groupValues?.get(1)?.toIntOrNull()
            ?: singleSlot?.groupValues?.get(1)?.toIntOrNull()
            ?: return null
        val endSlot = slotMatch?.groupValues?.get(2)?.toIntOrNull() ?: startSlot
        if (startSlot !in 1..12 || endSlot !in startSlot..12) return null

        val weekRange = Regex("(\\d{1,2})\\s*[-~至到]\\s*(\\d{1,2})\\s*周").find(text)
        val weekSingle = Regex("(?:第)?\\s*(\\d{1,2})\\s*周").find(text)
        val startWeek = weekRange?.groupValues?.get(1)?.toIntOrNull()
            ?: weekSingle?.groupValues?.get(1)?.toIntOrNull() ?: 1
        val endWeek = weekRange?.groupValues?.get(2)?.toIntOrNull() ?: startWeek.coerceAtLeast(16)
        val weekType = when {
            text.contains("单周") -> "ODD"
            text.contains("双周") -> "EVEN"
            else -> "ALL"
        }

        val location = Regex("@\\s*([^\\s,，;；()（）]+)").find(text)?.groupValues?.get(1)
            ?: Regex("(?:地点|教室|上课地点|教室)[:：]\\s*([^\\s,，;；()（）]+)").find(text)?.groupValues?.get(1)
            ?: Regex("[【\\[]([^】\\]]{2,20})[】\\]]").find(text)?.groupValues?.get(1)
            ?: ""
        val teacher = Regex("(?:教师|老师|授课教师)[:：]\\s*([^\\s,，;；()（）]+)").find(text)?.groupValues?.get(1)
            ?: Regex("([\\u4e00-\\u9fa5]{2,4})老师").find(text)?.groupValues?.get(1)
            ?: ""

        var name = text
        listOfNotNull(slotMatch, singleSlot, weekRange, weekSingle).forEach { m -> name = name.replace(m.value, " ") }
        name = name.replace(Regex("(?:周|星期|礼拜)[一二三四五六日天1-7]"), " ")
            .replace(Regex("(?:第)?\\s*\\d{1,2}\\s*节"), " ")
            .replace(Regex("\\d{1,2}\\s*[-~至到]\\s*\\d{1,2}\\s*周"), " ")
            .replace(Regex("\\d{1,2}\\s*周"), " ")
            .replace(Regex("单周|双周|每周|周[一二三四五六日天]"), " ")
            .replace(Regex("@\\s*[^\\s,，;；]+"), " ")
            .replace(Regex("(?:地点|教室|上课地点|教师|老师|授课教师)[:：]\\s*[^\\s,，;；]+"), " ")
            .replace("[", " ").replace("]", " ")
            .replace("【", " ").replace("】", " ")
            .replace(Regex("[（(]\\s*[)）]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim(' ', ',', '，', ';', '；', '-', ':')
        if (name.length < 2 || name.matches(Regex("[\\d\\s.]+"))) return null
        if (name.length > 40) name = name.take(40)
        if (name.contains("课程表") && name.length < 8) return null

        return listOf(
            ParsedCourse(
                name = name,
                teacher = teacher,
                location = location,
                dayOfWeek = day,
                startSlot = startSlot,
                endSlot = endSlot,
                startWeek = startWeek.coerceIn(1, 30),
                endWeek = endWeek.coerceIn(startWeek, 30),
                weekType = weekType
            )
        )
    }

    private fun parseDay(text: String): Int? {
        val m = Regex("(?:周|星期|礼拜)\\s*([一二三四五六日天1-7])").find(text) ?: return null
        return when (m.groupValues[1]) {
            "一", "1" -> 1; "二", "2" -> 2; "三", "3" -> 3; "四", "4" -> 4
            "五", "5" -> 5; "六", "6" -> 6; "日", "天", "7" -> 7
            else -> null
        }
    }

    // ---------------- 教务系统 HTML ----------------

    private fun parseHtml(raw: String, semesterStart: String): ScheduleParseResult {
        val warnings = mutableListOf<String>()
        val courses = mutableListOf<ParsedCourse>()
        runCatching {
            val doc = Jsoup.parse(raw)
            val tables = doc.select("table")
            for (table in tables) {
                val rows = table.select("tr")
                if (rows.size < 3) continue
                // 找出包含星期信息的表头
                val headerCells = rows.firstOrNull()?.select("th,td") ?: continue
                val dayByColumn = mutableMapOf<Int, Int>()
                headerCells.forEachIndexed { idx, cell ->
                    val d = parseDay(cell.text())
                    if (d != null) dayByColumn[idx] = d
                }
                if (dayByColumn.size < 3) continue
                var fallbackSlot = 1
                val skippedRows = mutableSetOf<String>()
                rows.drop(1).forEach rowLoop@ { row ->
                    val cells = row.select("th,td")
                    if (cells.size < 3) return@rowLoop
                    val rowText = cells.firstOrNull()?.text()?.trim() ?: ""
                    val rowSlots = parseRowSlots(rowText)
                    if (rowSlots == null && isNonSectionRow(rowText)) {
                        skippedRows.add(rowText.lineSequence().firstOrNull()?.trim().orEmpty())
                        return@rowLoop
                    }
                    val slotStart = rowSlots?.first ?: fallbackSlot
                    val slotEnd = rowSlots?.second ?: (slotStart + 1).coerceAtMost(12)
                    fallbackSlot = (slotEnd + 1).coerceAtMost(12)
                    cells.forEachIndexed cellLoop@ { colIdx, cell ->
                        val day = dayByColumn[colIdx] ?: return@cellLoop
                        val cellText = cell.html()
                            .replace(Regex("(?i)<br\\s*/?>"), "\n")
                            .replace(Regex("<[^>]+>"), " ")
                        val clean = Jsoup.parse(cellText).text().replace("&nbsp;", " ")
                        if (clean.length < 4) return@cellLoop
                        if (clean.matches(Regex("^[\\d\\s.\\-]+$"))) return@cellLoop
                        val segments = cellText.replace("&nbsp;", " ")
                            .split(Regex("\n{1,}")).map { it.replace(Regex("\\s+"), " ").trim() }
                            .filter { it.length > 1 }
                        val combined = if (segments.size >= 2) segments else listOf(clean)
                        // 优先按教务系统常见单元格结构解析：课程名 / 老师 / 周次 / 教室
                        val structured = parseHtmlCell(segments, clean, day, slotStart, slotEnd)
                        if (structured != null) {
                            courses.add(structured)
                        } else {
                            val whole = parseTextWithForce(clean, day, slotStart, slotEnd)
                            if (whole != null) courses.add(whole)
                            else {
                                combined.chunked(4).forEach { chunk ->
                                    val piece = chunk.joinToString(" ")
                                    parseTextWithForce(piece, day, slotStart, slotEnd)?.let { courses.add(it) }
                                }
                            }
                        }
                    }
                }
                if (skippedRows.isNotEmpty()) {
                    warnings.add("已跳过非正课行：${skippedRows.joinToString("、")}（如需要可手动添加）")
                }
            }
            // 如果表格没解析出来，尝试整页按文本解析
            if (courses.isEmpty()) {
                val pageText = doc.text()
                val textResult = parseText(pageText, semesterStart)
                courses.addAll(textResult.courses)
                warnings.addAll(textResult.warnings)
            }
        }.onFailure {
            AppLogger.e("ScheduleImport", "HTML 解析失败", it)
            warnings.add("网页解析失败：${it.message}")
        }
        return ScheduleParseResult(dedupe(courses), warnings, FORMAT_HTML)
    }

    /**
     * 从行首的节次文字里读真实节次。
     * 教务系统经常在第一节前插“早自习/晨读/上午”等行，不能按表格行号硬推，否则第 1 节会整体后移。
     */
    private fun parseRowSlots(rowText: String): Pair<Int, Int>? {
        val compact = rowText.replace(Regex("\\s+"), " ").trim()
        if (compact.isBlank()) return null
        val firstLine = rowText.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()

        Regex("第?\\s*([一二三四五六七八九十]{1,3})\\s*[-~至到、,，]\\s*第?\\s*([一二三四五六七八九十]{1,3})\\s*节?")
            .find(compact)?.let { m ->
                val a = cnSectionToInt(m.groupValues[1])
                val b = cnSectionToInt(m.groupValues[2])
                if (a != null && b != null && a in 1..12 && b in a..12) return a to b
            }
        Regex("第?\\s*([一二三四五六七八九十]{1,3})\\s*节").find(firstLine)?.let { m ->
            cnSectionToInt(m.groupValues[1])?.takeIf { it in 1..12 }?.let { return it to it }
        }
        Regex("第?\\s*(\\d{1,2})\\s*[-~至到、,，]\\s*(\\d{1,2})\\s*节").find(compact)?.let { m ->
            val a = m.groupValues[1].toIntOrNull()
            val b = m.groupValues[2].toIntOrNull()
            if (a != null && b != null && a in 1..12 && b in a..12) return a to b
        }
        Regex("(?<![\\d:])(\\d{1,2})\\s*[-~至到]\\s*(\\d{1,2})(?![\\d:])").find(firstLine)?.let { m ->
            val a = m.groupValues[1].toIntOrNull()
            val b = m.groupValues[2].toIntOrNull()
            if (a != null && b != null && a in 1..12 && b in a..12) return a to b
        }
        Regex("第\\s*(\\d{1,2})\\s*节").find(compact)?.let { m ->
            m.groupValues[1].toIntOrNull()?.takeIf { it in 1..12 }?.let { return it to it }
        }
        Regex("^(\\d{1,2})$").find(firstLine)?.let { m ->
            m.groupValues[1].toIntOrNull()?.takeIf { it in 1..12 }?.let { return it to it }
        }
        Regex("^(\\d{1,2})\\s+").find(firstLine)?.let { m ->
            m.groupValues[1].toIntOrNull()?.takeIf { it in 1..12 }?.let { return it to it }
        }
        return null
    }

    private fun isNonSectionRow(rowText: String): Boolean {
        val norm = rowText.replace(Regex("\\s+"), "")
        if (norm.isBlank()) return true
        val labels = listOf(
            "早自习", "晨读", "早读", "早操", "晚自习", "晚修",
            "午休", "午间", "课间", "休息", "节次", "时间",
            "上午", "下午", "晚上"
        )
        return labels.any { norm.contains(it) }
    }

    private fun cnSectionToInt(text: String): Int? {
        if (text.isBlank()) return null
        val map = mapOf(
            '一' to 1, '二' to 2, '三' to 3, '四' to 4, '五' to 5,
            '六' to 6, '七' to 7, '八' to 8, '九' to 9, '十' to 10
        )
        return when {
            text == "十" -> 10
            text.length == 1 -> map[text[0]]
            text.length == 2 && text[0] == '十' -> 10 + (map[text[1]] ?: return null)
            text.length == 2 && text[1] == '十' -> (map[text[0]] ?: return null) * 10
            else -> null
        }
    }

    private fun parseHtmlCell(
        lines: List<String>,
        fullText: String,
        day: Int,
        slotStart: Int,
        slotEnd: Int
    ): ParsedCourse? {
        if (lines.isEmpty()) return null
        if (fullText.matches(Regex("^[\\d\\s.\\-]+$"))) return null
        val normalized = lines.map {
            it.replace(Regex("^(课程名称|课程|上课地点|地点|教室|教师|老师)[:：]"), "").trim()
        }.filter { it.isNotBlank() }
        if (normalized.isEmpty()) return null

        val weekRange = Regex("(\\d{1,2})\\s*[-~至]\\s*(\\d{1,2})\\s*周").find(fullText)
        val weekSingle = Regex("(?:第)?\\s*(\\d{1,2})\\s*周").find(fullText)
        val startWeek = weekRange?.groupValues?.get(1)?.toIntOrNull()
            ?: weekSingle?.groupValues?.get(1)?.toIntOrNull() ?: 1
        val endWeek = weekRange?.groupValues?.get(2)?.toIntOrNull() ?: startWeek.coerceAtLeast(16)
        val weekType = when {
            fullText.contains("单周") -> "ODD"
            fullText.contains("双周") -> "EVEN"
            else -> "ALL"
        }

        val labeledTeacher = Regex("(?:教师|老师|授课教师)[:：]\\s*([^\\s,，;；()（）]{2,8})")
            .find(fullText)?.groupValues?.get(1)
        val labeledLocation = Regex("(?:地点|教室|上课地点)[:：]\\s*([^\\s,，;；()（）]{2,20})")
            .find(fullText)?.groupValues?.get(1)
        val bracketLocation = Regex("[【\\[]([^】\\]]{2,20})[】\\]]").find(fullText)?.groupValues?.get(1)

        val location = labeledLocation
            ?: bracketLocation
            ?: normalized.drop(1).firstOrNull {
                it.length in 3..24 && !it.contains("周") && !it.contains("节") &&
                    (it.contains("教") || it.contains("楼") || it.contains("室") || it.contains("馆") ||
                        it.contains("场") || it.contains("校区") || it.matches(Regex(".*[A-Za-z]\\s?\\d{2,4}.*")))
            }
            ?: ""

        val teacher = labeledTeacher
            ?: normalized.drop(1).firstOrNull {
                it != location && it.length in 2..4 && it.matches(Regex("[\\u4e00-\\u9fa5]{2,4}")) &&
                    !it.contains("周") && !it.contains("节") && !it.contains("课")
            }
            ?: Regex("[（(]([\\u4e00-\\u9fa5]{2,4})[)）]").find(fullText)?.groupValues?.get(1)
            ?: ""

        val name = normalized.firstOrNull {
            it.length >= 2 && it != location && it != teacher &&
                !it.contains("周") && !it.contains("节") &&
                !it.matches(Regex("^[\\d\\s.\\-]+$"))
        }?.take(30)
            ?: parseTextWithForce(fullText, day, slotStart, slotEnd)?.name
            ?: return null
        if (name.length < 2) return null
        return ParsedCourse(
            name = name,
            teacher = teacher,
            location = location,
            dayOfWeek = day,
            startSlot = slotStart,
            endSlot = slotEnd,
            startWeek = startWeek.coerceIn(1, 30),
            endWeek = endWeek.coerceIn(startWeek, 30),
            weekType = weekType
        )
    }

    private fun parseTextWithForce(text: String, day: Int, slotStart: Int, slotEnd: Int): ParsedCourse? {
        val hasDay = parseDay(text) != null
        val hasSlot = Regex("\\d{1,2}\\s*[-~至]\\s*\\d{1,2}\\s*节").containsMatchIn(text)
        val enriched = buildString {
            if (!hasDay) append("周${"一二三四五六日"[day - 1]} ")
            if (!hasSlot) append("第${slotStart}-${slotEnd}节 ")
            append(text)
        }
        return parseTextBlock(enriched, "")?.firstOrNull()
    }

    // ---------------- JSON ----------------

    private fun parseJson(raw: String, semesterStart: String): ScheduleParseResult {
        val warnings = mutableListOf<String>()
        val courses = mutableListOf<ParsedCourse>()
        runCatching {
            val trimmed = raw.trim()
            val array: JSONArray = if (trimmed.startsWith("[")) JSONArray(trimmed)
            else {
                val obj = JSONObject(trimmed)
                obj.optJSONArray("courses") ?: obj.optJSONArray("data") ?: obj.optJSONArray("items") ?: JSONArray()
            }
            for (i in 0 until array.length()) {
                val o = array.optJSONObject(i) ?: continue
                val name = o.optString("name").ifBlank { o.optString("courseName") }
                    .ifBlank { o.optString("title") }.ifBlank { o.optString("course") }
                if (name.isBlank()) continue
                val dayRaw = o.optString("dayOfWeek").ifBlank { o.optString("weekday") }.ifBlank { o.optString("day") }
                val day = parseDay("周$dayRaw")
                    ?: dayRaw.toIntOrNull()?.takeIf { it in 1..7 }
                    ?: parseDay(dayRaw)
                    ?: 1
                val startSlot = o.optInt("startSlot", o.optInt("start", o.optInt("periodStart", 1))).coerceIn(1, 12)
                val endSlot = o.optInt("endSlot", o.optInt("end", o.optInt("periodEnd", startSlot + 1))).coerceIn(startSlot, 12)
                val weeksRaw = o.optString("weeks")
                val range = Regex("(\\d{1,2})\\s*[-~至]\\s*(\\d{1,2})").find(weeksRaw)
                val startWeek = o.optInt("startWeek", range?.groupValues?.get(1)?.toIntOrNull() ?: 1)
                val endWeek = o.optInt("endWeek", range?.groupValues?.get(2)?.toIntOrNull() ?: startWeek + 15)
                val weekType = o.optString("weekType", if (weeksRaw.contains("单")) "ODD" else if (weeksRaw.contains("双")) "EVEN" else "ALL")
                courses.add(
                    ParsedCourse(
                        name = name,
                        teacher = o.optString("teacher"),
                        location = o.optString("location").ifBlank { o.optString("room") },
                        dayOfWeek = day,
                        startSlot = startSlot,
                        endSlot = endSlot,
                        startWeek = startWeek.coerceIn(1, 30),
                        endWeek = endWeek.coerceIn(startWeek, 30),
                        weekType = weekType,
                        note = o.optString("note")
                    )
                )
            }
        }.onFailure {
            AppLogger.e("ScheduleImport", "JSON 解析失败", it)
            warnings.add("JSON 格式不识别：${it.message}")
        }
        if (courses.isEmpty()) warnings.add("没有解析出课程")
        return ScheduleParseResult(dedupe(courses), warnings, FORMAT_JSON)
    }

    // ---------------- 通用 ----------------

    private fun weekOfDay(date: LocalDate, semesterStart: String): Int = runCatching {
        val start = LocalDate.parse(semesterStart, DateUtils.dayFmt)
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val d = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        (ChronoUnit.WEEKS.between(start, d) + 1).toInt()
    }.getOrDefault(1)

    private fun cleanCourseName(summary: String): String {
        var s = summary.trim()
        val idx = s.indexOf('(')
        if (idx > 0 && s.endsWith(")")) {
            val inside = s.substring(idx + 1, s.length - 1)
            if (inside.length <= 6 && !inside.contains("周")) s = s.substring(0, idx).trim()
        }
        return s.take(30)
    }

    private fun dedupe(list: List<ParsedCourse>): List<ParsedCourse> {
        val palette = (0..7).toList()
        return list.distinctBy { "${it.name}|${it.dayOfWeek}|${it.startSlot}|${it.endSlot}|${it.startWeek}|${it.endWeek}|${it.location}" }
            .map { it.copy(color = it.color.takeIf { c -> c != 0 } ?: (it.name.hashCode().let { h -> (h and Int.MAX_VALUE) % palette.size } + 1)) }
    }
}
