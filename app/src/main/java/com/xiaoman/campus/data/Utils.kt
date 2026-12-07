package com.xiaoman.campus.data

import java.security.MessageDigest
import java.security.SecureRandom
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Base64
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object DateUtils {
    val dayFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    val monthFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM")
    val cnDayFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("M月d日", Locale.CHINA)

    fun todayKey(): String = LocalDate.now().format(dayFmt)
    fun monthKey(date: LocalDate = LocalDate.now()): String = date.format(monthFmt)
    fun dayKey(date: LocalDate): String = date.format(dayFmt)

    fun startOfDayMillis(date: LocalDate = LocalDate.now()): Long =
        date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    fun endOfDayMillis(date: LocalDate = LocalDate.now()): Long =
        date.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() - 1

    fun monthRange(month: String): Pair<Long, Long> {
        val year = month.substring(0, 4).toInt()
        val m = month.substring(5, 7).toInt()
        val start = LocalDate.of(year, m, 1)
        val end = start.plusMonths(1)
        return start.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() to
            (end.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() - 1)
    }

    fun formatTime(millis: Long): String = SimpleDateFormat("HH:mm", Locale.CHINA).format(Date(millis))
    fun formatDateTime(millis: Long): String = SimpleDateFormat("MM月dd日 HH:mm", Locale.CHINA).format(Date(millis))
    fun formatFull(millis: Long): String = SimpleDateFormat("yyyy年M月d日 HH:mm", Locale.CHINA).format(Date(millis))

    fun cnDate(date: LocalDate): String = "${date.monthValue}月${date.dayOfMonth}日"
    fun weekdayCn(date: LocalDate): String = when (date.dayOfWeek) {
        DayOfWeek.MONDAY -> "周一"; DayOfWeek.TUESDAY -> "周二"; DayOfWeek.WEDNESDAY -> "周三"
        DayOfWeek.THURSDAY -> "周四"; DayOfWeek.FRIDAY -> "周五"; DayOfWeek.SATURDAY -> "周六"
        else -> "周日"
    }

    fun greeting(): String = when (LocalDateTime.now().hour) {
        in 5..8 -> "早上好"
        in 9..11 -> "上午好"
        in 12..13 -> "中午好"
        in 14..17 -> "下午好"
        in 18..22 -> "晚上好"
        else -> "夜深了"
    }

    fun daysTogether(firstOpen: Long): Long {
        if (firstOpen <= 0) return 1
        val start = java.time.Instant.ofEpochMilli(firstOpen).atZone(ZoneId.systemDefault()).toLocalDate()
        return ChronoUnit.DAYS.between(start, LocalDate.now()).coerceAtLeast(0) + 1
    }

    /** 校历周次：开学日所在周为第 1 周 */
    fun currentWeek(semesterStart: String, totalWeeks: Int): Int =
        weekOf(LocalDate.now(), semesterStart, totalWeeks)

    fun weekOf(date: LocalDate, semesterStart: String, totalWeeks: Int): Int {
        if (semesterStart.isBlank()) return 1
        return runCatching {
            val start = LocalDate.parse(semesterStart, dayFmt)
            val monday = start.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val targetMonday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            (ChronoUnit.WEEKS.between(monday, targetMonday) + 1).toInt()
                .coerceIn(1, totalWeeks.coerceAtLeast(1))
        }.getOrDefault(1)
    }

    fun semesterStartDefault(): String {
        val now = LocalDate.now()
        val year = if (now.monthValue >= 8) now.year else now.year - 1
        var d = LocalDate.of(year, 9, 1)
        while (d.dayOfWeek != DayOfWeek.MONDAY) d = d.plusDays(1)
        return d.format(dayFmt)
    }

    fun monthStart(offset: Int = 0): LocalDate = LocalDate.now().withDayOfMonth(1).plusMonths(offset.toLong())

    fun sameMonth(millis: Long, month: String): Boolean {
        val d = java.time.Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
        return d.format(monthFmt) == month
    }

    fun prevMonth(month: String): String {
        val d = LocalDate.parse("$month-01", dayFmt).minusMonths(1)
        return d.format(monthFmt)
    }

    fun monthDates(month: String): List<LocalDate> {
        val first = LocalDate.parse("$month-01", dayFmt)
        return generateSequence(first) { it.plusDays(1) }
            .takeWhile { it.monthValue == first.monthValue }.toList()
    }

    fun weekDates(week: Int, semesterStart: String): List<LocalDate> {
        val start = if (semesterStart.isBlank()) {
            LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        } else {
            LocalDate.parse(semesterStart, dayFmt).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        }
        return (0..6).map { start.plusWeeks((week - 1).toLong()).plusDays(it.toLong()) }
    }
}

object MoneyUtils {
    private val fmt = DecimalFormat("#,##0.00")
    fun format(v: Double): String = fmt.format(v)
    fun formatShort(v: Double): String =
        if (v == v.toLong().toDouble()) v.toLong().toString() else DecimalFormat("0.##").format(v)
}

object SecurityUtils {
    fun newSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return Base64.getEncoder().encodeToString(bytes)
    }

    fun hash(secret: String, salt: String): String {
        val spec = PBEKeySpec(secret.toCharArray(), Base64.getDecoder().decode(salt), 12000, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val bytes = factory.generateSecret(spec).encoded
        return Base64.getEncoder().encodeToString(bytes)
    }

    fun verify(secret: String, salt: String, expected: String): Boolean {
        if (salt.isBlank() || expected.isBlank()) return false
        return runCatching { MessageDigest.isEqual(hash(secret, salt).toByteArray(), expected.toByteArray()) }
            .getOrDefault(false)
    }
}

fun Double.safeRound(): String = if (this >= 10) String.format("%.0f", this) else String.format("%.1f", this)

fun Long.toLocalDate(): LocalDate =
    java.time.Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()
