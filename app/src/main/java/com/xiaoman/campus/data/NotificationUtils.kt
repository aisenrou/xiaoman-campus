package com.xiaoman.campus.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.xiaoman.campus.MainActivity
import com.xiaoman.campus.R

object NotificationUtils {
    const val CHANNEL_PROACTIVE = "xiaoman_proactive"
    const val CHANNEL_NORMAL = "xiaoman_normal"
    const val CHANNEL_CLASS = "xiaoman_class"
    const val CHANNEL_POMODORO = "xiaoman_pomodoro"
    const val CHANNEL_FOCUS_SERVICE = "xiaoman_focus_service"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        val proactive = NotificationChannel(
            CHANNEL_PROACTIVE, "小满主动消息", NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "小满主动找你聊天时发来的消息"
            enableLights(true)
            setSound(null, null)
        }
        val normal = NotificationChannel(
            CHANNEL_NORMAL, "小满提醒", NotificationManager.IMPORTANCE_LOW
        ).apply { description = "备份、营养达标等提醒" }
        val pomodoro = NotificationChannel(
            CHANNEL_POMODORO, "专注完成提醒", NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "番茄钟专注结束、休息结束提醒"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 260, 160, 300)
        }
        val focusService = NotificationChannel(
            CHANNEL_FOCUS_SERVICE, "悬浮窗专注计时", NotificationManager.IMPORTANCE_LOW
        ).apply { description = "悬浮小窗番茄钟运行时显示的常驻通知"; setSound(null, null) }
        val classChannel = NotificationChannel(
            CHANNEL_CLASS, "上课提醒", NotificationManager.IMPORTANCE_HIGH
        ).apply { description = "课前十五分钟提醒你上课" }
        manager.createNotificationChannel(proactive)
        manager.createNotificationChannel(normal)
        manager.createNotificationChannel(pomodoro)
        manager.createNotificationChannel(focusService)
        manager.createNotificationChannel(classChannel)
    }

    fun canPost(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= 33) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    fun postProactive(context: Context, title: String, message: String) {
        if (!canPost(context)) {
            AppLogger.w("Notify", "没有通知权限，跳过通知")
            return
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra("open_chat", true)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context, 9000 + (System.currentTimeMillis() % 500).toInt(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_PROACTIVE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setAutoCancel(true)
            .setContentIntent(pending)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .build()
        runCatching {
            context.getSystemService(NotificationManager::class.java)
                .notify((System.currentTimeMillis() % 100000).toInt(), notification)
        }.onFailure { AppLogger.e("Notify", "发送通知失败", it) }
    }

    fun postPomodoroDone(context: Context, title: String, message: String) {
        if (!canPost(context)) {
            AppLogger.w("Notify", "没有通知权限，跳过专注提醒")
            return
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context, 8100, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_POMODORO)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setAutoCancel(true)
            .setContentIntent(pending)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        runCatching {
            context.getSystemService(NotificationManager::class.java).notify(6200, notification)
        }.onFailure { AppLogger.e("Notify", "发送专注提醒失败", it) }
    }

    fun buildFocusServiceNotification(context: Context, text: String): android.app.Notification {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context, 8200, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, CHANNEL_FOCUS_SERVICE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("小满专注计时中")
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(pending)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    fun postClassReminder(context: Context, title: String, message: String) {
        if (!canPost(context)) {
            AppLogger.w("Notify", "没有通知权限，跳过上课提醒")
            return
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context, 9100, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_CLASS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setAutoCancel(true)
            .setContentIntent(pending)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .build()
        runCatching {
            context.getSystemService(NotificationManager::class.java).notify(9200, notification)
        }.onFailure { AppLogger.e("Notify", "发送上课提醒失败", it) }
    }

    fun postNormal(context: Context, title: String, message: String) {
        if (!canPost(context)) return
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context, 8000, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_NORMAL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .build()
        runCatching {
            context.getSystemService(NotificationManager::class.java)
                .notify(7000, notification)
        }
    }
}
