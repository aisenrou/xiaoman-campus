package com.xiaoman.campus.data.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.xiaoman.campus.MainActivity
import com.xiaoman.campus.R
import com.xiaoman.campus.XiaomanApp
import com.xiaoman.campus.data.DateUtils
import com.xiaoman.campus.data.MoneyUtils
import com.xiaoman.campus.data.schedule.SectionTimes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

class TodayWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        refresh(context)
    }

    override fun onEnabled(context: Context) {
        refresh(context)
    }

    companion object {
        fun refresh(context: Context) {
            CoroutineScope(Dispatchers.IO).launch {
                runCatching {
                    val app = context.applicationContext as XiaomanApp
                    val c = app.container
                    val settings = c.settingsStore.current()
                    val today = LocalDate.now()
                    val courses = c.scheduleRepository.getAll()
                    val exceptions = c.scheduleRepository.getExceptions()
                    val todayCourses = c.scheduleRepository.effectiveCoursesForDate(
                        today, courses, exceptions, settings.semesterStart, settings.totalWeeks
                    )
                    val now = LocalTime.now()
                    val next = todayCourses.firstOrNull { course ->
                        val start = SectionTimes.sections.getOrNull(course.startSlot - 1)?.start
                        runCatching { LocalTime.parse(start ?: "23:59") }.getOrDefault(LocalTime.MAX).isAfter(now)
                    } ?: todayCourses.firstOrNull()
                    val startOfDay = today.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                    val endOfDay = startOfDay + 86_400_000L
                    val expense = c.ledgerRepository.getBetween(startOfDay, endOfDay)
                        .filter { it.type == "expense" }.sumOf { it.amount }
                    val budget = if (settings.monthlyBudget > 0) settings.monthlyBudget else settings.monthAllowance
                    val monthExpense = c.ledgerRepository.getBetween(
                        DateUtils.monthRange(DateUtils.monthKey()).first,
                        DateUtils.monthRange(DateUtils.monthKey()).second
                    ).filter { it.type == "expense" }.sumOf { it.amount }
                    val remaining = (budget - monthExpense).coerceAtLeast(0.0)
                    val views = RemoteViews(context.packageName, R.layout.widget_today)
                    views.setTextViewText(R.id.widget_date, "小满 · ${today.monthValue}月${today.dayOfMonth}日")
                    views.setTextViewText(R.id.widget_week, "第 ${DateUtils.weekOf(today, settings.semesterStart, settings.totalWeeks)} 周")
                    views.setTextViewText(
                        R.id.widget_next,
                        when {
                            next == null -> "今天没有课，慢慢来"
                            else -> {
                                val time = SectionTimes.sections.getOrNull(next.startSlot - 1)?.start.orEmpty()
                                val loc = if (next.location.isNotBlank()) " @${next.location}" else ""
                                "下一节 $time ${next.name}$loc"
                            }
                        }
                    )
                    views.setTextViewText(R.id.widget_expense, "今日 ¥${MoneyUtils.formatShort(expense)}")
                    views.setTextViewText(R.id.widget_budget, "本月剩余 ¥${MoneyUtils.formatShort(remaining)}")
                    val intent = Intent(context, MainActivity::class.java)
                    val pi = PendingIntent.getActivity(
                        context, 4501, intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.widget_date, pi)
                    views.setOnClickPendingIntent(R.id.widget_next, pi)
                    views.setOnClickPendingIntent(R.id.widget_expense, pi)
                    val manager = AppWidgetManager.getInstance(context)
                    val ids = manager.getAppWidgetIds(ComponentName(context, TodayWidgetProvider::class.java))
                    if (ids.isNotEmpty()) manager.updateAppWidget(ids, views)
                }
            }
        }
    }
}
