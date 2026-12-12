package com.xiaoman.campus.data.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.xiaoman.campus.XiaomanApp
import com.xiaoman.campus.data.AppLogger
import com.xiaoman.campus.data.AppSettings
import com.xiaoman.campus.data.DateUtils
import com.xiaoman.campus.data.NotificationUtils
import com.xiaoman.campus.data.SK
import com.xiaoman.campus.data.schedule.SectionTimes
import com.xiaoman.campus.data.widget.WidgetRefresh
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

class ProactiveWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        return runCatching {
            val app = applicationContext as XiaomanApp
            app.container.proactiveService.generate(force = false, foreground = false)
            Result.success()
        }.onFailure {
            AppLogger.e("Worker", "主动消息任务失败", it)
        }.getOrDefault(Result.retry())
    }

    companion object {
        private const val NAME = "xiaoman_proactive_periodic"

        fun schedule(context: Context, settings: AppSettings) {
            val wm = WorkManager.getInstance(context)
            if (!settings.proactiveEnabled) {
                wm.cancelUniqueWork(NAME)
                return
            }
            val request = PeriodicWorkRequestBuilder<ProactiveWorker>(15, TimeUnit.MINUTES)
                .setInitialDelay(3, TimeUnit.MINUTES)
                .build()
            wm.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }
}

class ClassReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        return runCatching {
            val app = applicationContext as XiaomanApp
            val settings = app.container.settingsStore.current()
            if (!settings.classReminderEnabled || !NotificationUtils.canPost(applicationContext)) {
                return Result.success()
            }
            val repo = app.container.scheduleRepository
            val courses = repo.getAll()
            val exceptions = repo.getExceptions()
            val today = LocalDate.now()
            val list = repo.effectiveCoursesForDate(
                today, courses, exceptions, settings.semesterStart, settings.totalWeeks
            )
            val now = LocalDateTime.now()
            val notified = parseNotified(settings.lastClassNotice, today.toString())
            val newly = mutableSetOf<String>()
            list.forEach { course ->
                if (course.startSlot < 1) return@forEach
                val section = SectionTimes.sections.getOrNull(course.startSlot - 1) ?: return@forEach
                val start = runCatching { LocalTime.parse(section.start) }.getOrNull() ?: return@forEach
                val minutes = Duration.between(now, today.atTime(start)).toMinutes()
                if (minutes in 0..20) {
                    val key = "${course.name}|${course.startSlot}"
                    if (key !in notified && key !in newly) {
                        val title = if (minutes <= 5) "${course.name} 马上上课" else "还有 $minutes 分钟上课"
                        val message = "第${course.startSlot}-${course.endSlot}节 · ${course.name}" +
                            if (course.location.isNotBlank()) " @${course.location}" else ""
                        NotificationUtils.postClassReminder(applicationContext, title, message)
                        AppLogger.i("ClassReminder", "提醒：$message（$minutes 分钟）")
                        newly.add(key)
                    }
                }
            }
            if (newly.isNotEmpty()) {
                val merged = (notified + newly).toList().takeLast(30)
                app.container.settingsStore.setString(
                    SK.LAST_CLASS_NOTICE,
                    "${today}#" + merged.joinToString("|")
                )
            }
            Result.success()
        }.onFailure {
            AppLogger.e("Worker", "上课提醒任务失败", it)
        }.getOrDefault(Result.retry())
    }

    private fun parseNotified(raw: String, date: String): MutableSet<String> {
        val parts = raw.split("#", limit = 2)
        if (parts.size != 2 || parts[0] != date) return mutableSetOf()
        return parts[1].split("|").filter { it.isNotBlank() }.toMutableSet()
    }

    companion object {
        private const val NAME = "xiaoman_class_reminder"

        fun schedule(context: Context, settings: AppSettings) {
            val wm = WorkManager.getInstance(context)
            if (!settings.classReminderEnabled) {
                wm.cancelUniqueWork(NAME)
                return
            }
            val request = PeriodicWorkRequestBuilder<ClassReminderWorker>(15, TimeUnit.MINUTES)
                .setInitialDelay(1, TimeUnit.MINUTES)
                .build()
            wm.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }
}

class XiaomanDiaryWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        return runCatching {
            val app = applicationContext as XiaomanApp
            val settings = app.container.settingsStore.current()
            if (settings.maxMode) {
                app.container.xiaomanDiaryService.generateFor(LocalDate.now(), force = false)
            }
            Result.success()
        }.onFailure {
            AppLogger.e("Worker", "小满日记生成失败", it)
        }.getOrDefault(Result.retry())
    }

    companion object {
        private const val NAME = "xiaoman_daily_diary"

        fun schedule(context: Context, settings: AppSettings) {
            val wm = WorkManager.getInstance(context)
            if (!settings.maxMode) {
                wm.cancelUniqueWork(NAME)
                return
            }
            val now = LocalDateTime.now()
            var next = now.toLocalDate().atTime(23, 30)
            if (!next.isAfter(now)) next = next.plusDays(1)
            val delay = Duration.between(now, next).toMillis().coerceAtLeast(60_000)
            val request = PeriodicWorkRequestBuilder<XiaomanDiaryWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .build()
            wm.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }
}

/** 保持桌面小组件和数据同步；系统桌面自己的 30 分钟更新经常被省电策略推迟。 */
class WidgetRefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        return runCatching {
            WidgetRefresh.updateAll(applicationContext)
            Result.success()
        }.getOrElse {
            AppLogger.w("Worker", "小组件定时刷新失败：${it.message}")
            Result.retry()
        }
    }

    companion object {
        private const val NAME = "xiaoman_widget_refresh"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<WidgetRefreshWorker>(15, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }
}

class BackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        return runCatching {
            val app = applicationContext as XiaomanApp
            app.container.backupManager.runAutoBackupIfNeeded(force = false)
            Result.success()
        }.onFailure {
            AppLogger.e("Worker", "自动备份任务失败", it)
            Result.retry()
        }.getOrDefault(Result.retry())
    }

    companion object {
        private const val NAME = "xiaoman_daily_backup"

        fun schedule(context: Context, settings: AppSettings) {
            val wm = WorkManager.getInstance(context)
            if (!settings.autoBackupEnabled) {
                wm.cancelUniqueWork(NAME)
                return
            }
            val now = LocalDateTime.now()
            var next = now.toLocalDate().atTime(settings.autoBackupHour, 0)
            if (!next.isAfter(now)) next = next.plusDays(1)
            val delay = Duration.between(now, next).toMillis().coerceAtLeast(60_000)
            val request = PeriodicWorkRequestBuilder<BackupWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .build()
            wm.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }
}
