package com.xiaoman.campus.data.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.xiaoman.campus.MainActivity
import com.xiaoman.campus.R
import com.xiaoman.campus.XiaomanApp
import com.xiaoman.campus.data.AppLogger
import com.xiaoman.campus.data.DateUtils
import com.xiaoman.campus.data.MoneyUtils
import com.xiaoman.campus.data.schedule.SectionTimes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 三个独立小组件的刷新入口。
 * 使用经典 RemoteViews，不依赖 Glance，Android 8+ 都能用。
 */
object WidgetRefresh {

    fun refreshAll(context: Context) {
        refreshSchedule(context)
        refreshExpense(context)
        refreshCountdown(context)
    }

    fun refreshSchedule(context: Context, ids: IntArray? = null) {
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { updateSchedule(context, ids) }
                .onFailure { AppLogger.e("Widget", "课表小组件刷新失败", it) }
        }
    }

    fun refreshExpense(context: Context, ids: IntArray? = null) {
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { updateExpense(context, ids) }
                .onFailure { AppLogger.e("Widget", "花费小组件刷新失败", it) }
        }
    }

    fun refreshCountdown(context: Context, ids: IntArray? = null) {
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { updateCountdown(context, ids) }
                .onFailure { AppLogger.e("Widget", "倒数日小组件刷新失败", it) }
        }
    }

    suspend fun updateAll(context: Context) {
        runCatching { updateSchedule(context) }
            .onFailure { AppLogger.e("Widget", "课表小组件刷新失败", it) }
        runCatching { updateExpense(context) }
            .onFailure { AppLogger.e("Widget", "花费小组件刷新失败", it) }
        runCatching { updateCountdown(context) }
            .onFailure { AppLogger.e("Widget", "倒数日小组件刷新失败", it) }
    }

    private fun updatedLabel(): String =
        "更新于 " + java.time.LocalTime.now().format(
            java.time.format.DateTimeFormatter.ofPattern("HH:mm")
        )

    suspend fun updateSchedule(context: Context, ids: IntArray? = null) {
        val c = (context.applicationContext as XiaomanApp).container
        val settings = c.settingsStore.current()
        val today = LocalDate.now()
        val courses = c.scheduleRepository.getAll()
        val exceptions = c.scheduleRepository.getExceptions()
        val todayCourses = c.scheduleRepository.effectiveCoursesForDate(
            today, courses, exceptions, settings.semesterStart, settings.totalWeeks
        ).sortedBy { it.startSlot }
        val views = RemoteViews(context.packageName, R.layout.widget_schedule)
        views.setTextViewText(
            R.id.widget_schedule_week,
            "第 ${DateUtils.weekOf(today, settings.semesterStart, settings.totalWeeks)} 周 · ${today.monthValue}月${today.dayOfMonth}日"
        )
        val rowIds = listOf(
            R.id.widget_course_1, R.id.widget_course_2,
            R.id.widget_course_3, R.id.widget_course_4
        )
        rowIds.forEachIndexed { index, id ->
            val course = todayCourses.getOrNull(index)
            if (course == null) {
                views.setTextViewText(id, "")
                views.setViewVisibility(id, View.GONE)
            } else {
                val start = SectionTimes.sections.getOrNull(course.startSlot - 1)?.start.orEmpty()
                val end = SectionTimes.sections.getOrNull(course.endSlot - 1)?.end.orEmpty()
                val time = if (start.isBlank()) "" else "$start-$end"
                val location = if (course.location.isNotBlank()) " @${course.location}" else ""
                views.setTextViewText(id, "$time  ${course.name}$location")
                views.setViewVisibility(id, View.VISIBLE)
            }
        }
        views.setTextViewText(
            R.id.widget_schedule_empty,
            if (todayCourses.isEmpty()) "今天没有课，慢慢来" else if (todayCourses.size > 4) "还有 ${todayCourses.size - 4} 门课" else ""
        )
        views.setViewVisibility(
            R.id.widget_schedule_empty,
            if (todayCourses.isEmpty() || todayCourses.size > 4) View.VISIBLE else View.GONE
        )
        views.setTextViewText(R.id.widget_schedule_updated, updatedLabel())
        update(context, ScheduleWidgetProvider::class.java, views, ids)
    }

    suspend fun updateExpense(context: Context, ids: IntArray? = null) {
        val c = (context.applicationContext as XiaomanApp).container
        val settings = c.settingsStore.current()
        val today = LocalDate.now()
        val start = today.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val todayExpense = c.ledgerRepository.getBetween(start, start + 86_400_000L)
            .filter { it.type == "expense" }.sumOf { it.amount }
        val (ms, me) = DateUtils.monthRange(DateUtils.monthKey())
        val monthExpense = c.ledgerRepository.getBetween(ms, me)
            .filter { it.type == "expense" }.sumOf { it.amount }
        val budget = if (settings.monthlyBudget > 0) settings.monthlyBudget else settings.monthAllowance
        val remaining = (budget - monthExpense).coerceAtLeast(0.0)
        val views = RemoteViews(context.packageName, R.layout.widget_expense)
        views.setTextViewText(R.id.widget_expense_today, "¥${MoneyUtils.formatShort(todayExpense)}")
        views.setTextViewText(R.id.widget_expense_date, "今天 · ${today.monthValue}月${today.dayOfMonth}日")
        views.setTextViewText(R.id.widget_expense_remaining, "本月还剩 ¥${MoneyUtils.formatShort(remaining)}")
        views.setTextViewText(
            R.id.widget_expense_budget,
            "预算 ¥${MoneyUtils.formatShort(budget)} · 已用 ¥${MoneyUtils.formatShort(monthExpense)}"
        )
        views.setTextViewText(R.id.widget_expense_updated, updatedLabel())
        update(context, ExpenseWidgetProvider::class.java, views, ids)
    }

    suspend fun updateCountdown(context: Context, ids: IntArray? = null) {
        val c = (context.applicationContext as XiaomanApp).container
        val today = LocalDate.now()
        val items = c.countdownRepository.getAll()
        val nearest = items.mapNotNull { item ->
            val date = runCatching { LocalDate.parse(item.date) }.getOrNull() ?: return@mapNotNull null
            val target = if (item.repeatYearly) {
                var next = runCatching { date.withYear(today.year) }.getOrNull() ?: date
                if (next.isBefore(today)) next = next.plusYears(1)
                next
            } else date
            Triple(item, target, ChronoUnit.DAYS.between(today, target))
        }.sortedWith(compareBy({ it.third < 0 }, { kotlin.math.abs(it.third) }))
            .firstOrNull()
        val views = RemoteViews(context.packageName, R.layout.widget_countdown)
        if (nearest == null) {
            views.setTextViewText(R.id.widget_countdown_title, "还没有倒数日")
            views.setTextViewText(R.id.widget_countdown_days, "—")
            views.setTextViewText(R.id.widget_countdown_date, "在手账里添加一个吧")
        } else {
            val (item, target, diff) = nearest
            views.setTextViewText(R.id.widget_countdown_title, item.title)
            views.setTextViewText(
                R.id.widget_countdown_days,
                when {
                    diff == 0L -> "就是今天"
                    diff > 0 -> "还有 $diff 天"
                    else -> "已过去 ${-diff} 天"
                }
            )
            views.setTextViewText(
                R.id.widget_countdown_date,
                "${target.monthValue}月${target.dayOfMonth}日" +
                    if (item.type == "anniversary") " · 纪念日" else " · 倒数日"
            )
        }
        views.setTextViewText(R.id.widget_countdown_updated, updatedLabel())
        update(context, CountdownWidgetProvider::class.java, views, ids)
    }

    private fun update(
        context: Context,
        clazz: Class<*>,
        views: RemoteViews,
        ids: IntArray? = null
    ) {
        val intent = Intent(context, MainActivity::class.java)
        val pi = PendingIntent.getActivity(
            context, clazz.simpleName.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_root, pi)
        val manager = AppWidgetManager.getInstance(context)
        val targetIds = ids?.takeIf { it.isNotEmpty() }
            ?: manager.getAppWidgetIds(ComponentName(context, clazz))
        if (targetIds.isNotEmpty()) {
            manager.updateAppWidget(targetIds, views)
            AppLogger.i("Widget", "${clazz.simpleName} 已刷新 ${targetIds.size} 个实例")
        }
    }
}

class ScheduleWidgetProvider : android.appwidget.AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                WidgetRefresh.updateSchedule(context, appWidgetIds)
            } catch (t: Throwable) {
                AppLogger.e("Widget", "课表小组件 onUpdate 失败", t)
            } finally {
                pending.finish()
            }
        }
    }

    override fun onEnabled(context: Context) {
        WidgetRefresh.refreshSchedule(context)
    }
}

class ExpenseWidgetProvider : android.appwidget.AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                WidgetRefresh.updateExpense(context, appWidgetIds)
            } catch (t: Throwable) {
                AppLogger.e("Widget", "花费小组件 onUpdate 失败", t)
            } finally {
                pending.finish()
            }
        }
    }

    override fun onEnabled(context: Context) {
        WidgetRefresh.refreshExpense(context)
    }
}

class CountdownWidgetProvider : android.appwidget.AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                WidgetRefresh.updateCountdown(context, appWidgetIds)
            } catch (t: Throwable) {
                AppLogger.e("Widget", "倒数日小组件 onUpdate 失败", t)
            } finally {
                pending.finish()
            }
        }
    }

    override fun onEnabled(context: Context) {
        WidgetRefresh.refreshCountdown(context)
    }
}
