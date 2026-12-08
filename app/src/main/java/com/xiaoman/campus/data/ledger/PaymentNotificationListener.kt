package com.xiaoman.campus.data.ledger

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.xiaoman.campus.XiaomanApp
import com.xiaoman.campus.data.AppLogger
import com.xiaoman.campus.data.db.AutoLedgerCandidateEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * 可选的通知自动记账。
 * 只读取包含明确支付/收款关键词和金额的通知，生成“待确认”候选，不直接写入账本。
 * 通知内容因 App、系统和机型不同，准确率有限，可能和聊天记账重复。
 */
class PaymentNotificationListener : NotificationListenerService() {
    private val scope = CoroutineScope(Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val app = applicationContext as? XiaomanApp ?: return
        if (sbn.packageName == packageName) return
        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = buildString {
            append(extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty())
            append(' ')
            append(extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty())
            append(' ')
            append(extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString().orEmpty())
        }.trim()
        if (title.isBlank() && text.isBlank()) return
        val combined = "$title $text"
        val lower = combined.lowercase(Locale.CHINA)
        val paymentWords = listOf("支付成功", "付款成功", "已支付", "消费", "付款", "收款", "到账", "转账", "退款", "扣款", "收入", "支出")
        if (paymentWords.none { lower.contains(it) }) return
        val amount = parseAmount(combined) ?: return
        if (amount <= 0.0 || amount > 200000) return
        val direction = when {
            listOf("收款", "到账", "收入", "退款", "收到").any { lower.contains(it) } -> "income"
            else -> "expense"
        }
        val appName = runCatching {
            val info = packageManager.getApplicationInfo(sbn.packageName, 0)
            packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(sbn.packageName)
        val key = "${sbn.packageName}|${title.take(40)}|${text.take(80)}|$amount|$direction".hashCode().toString()

        scope.launch {
            runCatching {
                val settings = app.container.settingsStore.current()
                if (!settings.notificationLedgerEnabled) return@runCatching
                if (app.container.autoLedgerRepository.isDuplicate(key, sbn.postTime)) return@runCatching
                app.container.autoLedgerRepository.add(
                    AutoLedgerCandidateEntity(
                        packageName = sbn.packageName,
                        appName = appName,
                        title = title.take(80),
                        text = text.take(160),
                        amount = amount,
                        direction = direction,
                        time = sbn.postTime,
                        externalKey = key
                    )
                )
                AppLogger.i("AutoLedger", "通知候选：$appName $direction ¥$amount")
            }.onFailure { AppLogger.w("AutoLedger", "解析通知失败：${it.message}") }
        }
    }

    private fun parseAmount(text: String): Double? {
        val patterns = listOf(
            Regex("[¥￥]\\s*([0-9]+(?:\\.[0-9]{1,2})?)"),
            Regex("(?:金额|支付|付款|收款|消费|到账|转账|扣款|退款)[^0-9]{0,8}([0-9]+(?:\\.[0-9]{1,2})?)")
        )
        patterns.forEach { regex ->
            regex.find(text)?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.let { return it }
        }
        return null
    }
}
