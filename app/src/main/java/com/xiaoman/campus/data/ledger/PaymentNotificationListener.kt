package com.xiaoman.campus.data.ledger

import android.app.Notification
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.xiaoman.campus.XiaomanApp
import com.xiaoman.campus.data.AppLogger
import com.xiaoman.campus.data.db.AutoLedgerCandidateEntity
import com.xiaoman.campus.data.db.TransactionEntity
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
        val key = "${sbn.packageName}|${title.take(40)}|${text.take(80)}|$amount|$direction".hashCode().toString()

        scope.launch {
            runCatching {
                val container = app.container
                val settings = container.settingsStore.current()
                if (!settings.notificationLedgerEnabled) return@runCatching
                if (container.autoLedgerRepository.isDuplicate(key, sbn.postTime)) return@runCatching
                val appName = AppLabelResolver.resolve(container.appContext, sbn.packageName)
                val autoConfirm = settings.notificationLedgerAutoConfirm
                val candidate = AutoLedgerCandidateEntity(
                    packageName = sbn.packageName,
                    appName = appName,
                    title = title.take(80),
                    text = text.take(160),
                    amount = amount,
                    direction = direction,
                    time = sbn.postTime,
                    status = if (autoConfirm) "confirmed" else "pending",
                    externalKey = key
                )
                container.autoLedgerRepository.add(candidate)
                if (autoConfirm) {
                    container.ledgerRepository.add(
                        TransactionEntity(
                            type = direction,
                            amount = amount.coerceIn(0.01, 200000.0),
                            category = "其他",
                            account = appName,
                            tags = "通知自动记账",
                            note = listOf(title, text).filter { it.isNotBlank() }.joinToString(" · ").take(80),
                            time = sbn.postTime,
                            source = "notification",
                            externalId = key
                        )
                    )
                }
                AppLogger.i(
                    "AutoLedger",
                    "通知${if (autoConfirm) "直接入账" else "候选"}：$appName $direction ¥$amount"
                )
            }.onFailure { AppLogger.w("AutoLedger", "解析通知失败：${it.message}") }
        }
    }

    private fun parseAmount(text: String): Double? {
        // 通知标题/正文里的「【5条】」「[3笔]」不是金额，先整段去掉，避免把条数当钱。
        val cleaned = text
            .replace(Regex("[【\\[][^】\\]]{0,30}[】\\]]"), " ")
            .replace(Regex("(?<=\\d),(?=\\d{3})"), "")
        val patterns = listOf(
            Regex("[¥￥]\\s*([0-9]+(?:\\.[0-9]{1,2})?)"),
            Regex("([0-9]+(?:\\.[0-9]{1,2})?)\\s*元"),
            Regex("(?:金额|支付|付款|收款|消费|支出|收入|到账|转账|扣款|退款)[^0-9]{0,6}([0-9]+(?:\\.[0-9]{1,2})?)")
        )
        for (regex in patterns) {
            for (match in regex.findAll(cleaned)) {
                val value = match.groupValues.getOrNull(1)?.toDoubleOrNull() ?: continue
                val suffix = cleaned.getOrNull(match.range.last + 1)
                // 「5条」「3笔」这类数量不是金额。
                if (suffix != null && suffix in "条笔个次件份人位折") continue
                if (value > 0.0 && value <= 200000) return value
            }
        }
        return null
    }
}

/** 把通知来源包名解析成用户看得懂的应用名。 */
object AppLabelResolver {
    private val known = mapOf(
        "com.tencent.mm" to "微信",
        "com.eg.android.AlipayGphone" to "支付宝",
        "com.unionpay" to "云闪付",
        "com.tencent.mobileqq" to "QQ",
        "com.jd.jrapp" to "京东金融",
        "com.sankuai.meituan" to "美团",
        "me.ele" to "饿了么",
        "com.taobao.taobao" to "淘宝",
        "com.jingdong.app.mall" to "京东"
    )

    fun resolve(context: Context, packageName: String): String {
        if (packageName.isBlank()) return "通知"
        known[packageName]?.let { return it }
        val label = runCatching {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
        }.getOrNull()
        return label?.takeIf { it.isNotBlank() && it != packageName } ?: "其他应用"
    }

    /** 旧版本可能把包名当成应用名存下来了，展示时重新解析。 */
    fun display(context: Context, storedName: String, packageName: String): String =
        if (storedName.isBlank() || storedName == packageName || storedName.startsWith("com.")) {
            resolve(context, packageName)
        } else {
            storedName
        }
}
