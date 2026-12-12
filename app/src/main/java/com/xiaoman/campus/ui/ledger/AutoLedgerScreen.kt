package com.xiaoman.campus.ui.ledger

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.DateUtils
import com.xiaoman.campus.data.SK
import com.xiaoman.campus.data.db.AutoLedgerCandidateEntity
import com.xiaoman.campus.data.db.TransactionEntity
import com.xiaoman.campus.data.ledger.AppLabelResolver
import com.xiaoman.campus.ui.components.PageHeader
import com.xiaoman.campus.ui.components.PillSwitch
import com.xiaoman.campus.ui.components.SegmentedTabs
import com.xiaoman.campus.ui.components.XiaomanCard
import com.xiaoman.campus.ui.theme.XColor
import com.xiaoman.campus.ui.util.SimpleVmFactory
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AutoLedgerViewModel(private val container: AppContainer) : ViewModel() {
    val pending = container.autoLedgerRepository.pending()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun confirm(item: AutoLedgerCandidateEntity) {
        viewModelScope.launch {
            container.ledgerRepository.add(
                TransactionEntity(
                    type = item.direction,
                    amount = item.amount,
                    category = "其他",
                    account = AppLabelResolver.display(container.appContext, item.appName, item.packageName),
                    tags = "通知自动记账",
                    note = listOf(item.title, item.text).filter { it.isNotBlank() }.joinToString(" · ").take(80),
                    time = item.time,
                    source = "notification",
                    externalId = item.externalKey
                )
            )
            container.autoLedgerRepository.update(item.copy(status = "confirmed"))
        }
    }

    fun reject(item: AutoLedgerCandidateEntity) {
        viewModelScope.launch {
            container.autoLedgerRepository.update(item.copy(status = "rejected"))
        }
    }
}

@Composable
fun AutoLedgerScreen(container: AppContainer, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val vm: AutoLedgerViewModel = viewModel(factory = SimpleVmFactory { AutoLedgerViewModel(container) })
    val pending by vm.pending.collectAsStateWithLifecycle()
    val settings by container.settingsStore.flow.collectAsStateWithLifecycle(initialValue = com.xiaoman.campus.data.AppSettings())
    var warning by remember { mutableStateOf(false) }
    var accessEnabled by remember {
        mutableStateOf(NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName))
    }
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                accessEnabled = NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader(
                "通知自动记账",
                if (settings.notificationLedgerAutoConfirm) "已开启 · 支付通知直接写入账本"
                else "默认关闭；可先审核，也可以直接入账",
                onBack
            )
        }
        item {
            XiaomanCard(background = XColor.WheatSoft.copy(alpha = 0.45f), borderColor = XColor.Wheat.copy(alpha = 0.25f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = XColor.WheatDeep)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text("先看清楚再打开", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                        Text(
                            "不同 App 的通知格式不一样，小满只能猜金额和收支方向，可能漏记、误记，也可能和你聊天里已经记过的账重复。所有结果只进入待确认列表，不会直接改账本。",
                            style = MaterialTheme.typography.bodySmall,
                            color = XColor.InkSecondary
                        )
                    }
                    PillSwitch(settings.notificationLedgerEnabled) {
                        if (it) warning = true else scope.launch { container.settingsStore.setBool(SK.NOTIFICATION_LEDGER, false) }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    if (accessEnabled) "通知读取权限：已开启" else "通知读取权限：未开启，需要去系统设置授权",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (accessEnabled) XColor.Pine else XColor.Danger
                )
                Spacer(Modifier.height(10.dp))
                Text("入账方式", style = MaterialTheme.typography.labelMedium, color = XColor.Ink)
                Spacer(Modifier.height(6.dp))
                SegmentedTabs(
                    listOf("先审核", "直接入账"),
                    if (settings.notificationLedgerAutoConfirm) "直接入账" else "先审核",
                    { mode ->
                        scope.launch {
                            container.settingsStore.setBool(SK.NOTIFICATION_LEDGER_AUTO, mode == "直接入账")
                        }
                    },
                    Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    if (settings.notificationLedgerAutoConfirm) "通知里的收支会直接写进账本，不再逐条确认。"
                    else "通知里的收支会先进入待确认，确认后才写进账本。",
                    style = MaterialTheme.typography.labelSmall,
                    color = XColor.InkSecondary
                )
                Spacer(Modifier.height(6.dp))
                TextButton(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    }
                ) { Text("打开通知读取设置") }
            }
        }
        item {
            Text("待确认（${pending.size}）", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
            Text("确认后才会写入账本；不确认可以直接忽略。", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
        }
        if (pending.isEmpty()) {
            item {
                XiaomanCard {
                    Text("还没有待确认的支付通知", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                    Text(
                        if (settings.notificationLedgerAutoConfirm) "当前是直接入账模式，支付通知不会在这里停留；想逐条核对可以在上方切回「先审核」。"
                        else "开启后，支付/收款通知里有金额的，会先出现在这里。",
                        style = MaterialTheme.typography.bodySmall,
                        color = XColor.InkSecondary
                    )
                }
            }
        } else {
            items(pending, key = { it.id }) { item ->
                val appLabel = remember(item.id, item.appName, item.packageName) {
                    AppLabelResolver.display(context, item.appName, item.packageName)
                }
                XiaomanCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(appLabel, style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
                            Text(
                                "${if (item.direction == "income") "收入" else "支出"} ¥${"%.2f".format(item.amount)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = XColor.Ink,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                listOf(item.title, item.text).filter { it.isNotBlank() }.joinToString(" · ").take(120),
                                style = MaterialTheme.typography.labelSmall,
                                color = XColor.InkSecondary
                            )
                        }
                        IconButton(onClick = { vm.reject(item) }) {
                            Icon(Icons.Rounded.Close, contentDescription = "忽略", tint = XColor.InkTertiary)
                        }
                        IconButton(onClick = { vm.confirm(item) }) {
                            Icon(Icons.Rounded.Check, contentDescription = "确认记账", tint = XColor.Pine)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(18.dp)) }
    }

    if (warning) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { warning = false },
            title = { Text("开启通知自动记账？") },
            text = {
                Text(
                    "它需要读取通知权限，只能从通知文字里猜金额和收支方向，准确性有限。开启后可以选「先审核」或「直接入账」：先审核会把每条通知放进待确认列表；直接入账会立刻写进账本。",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch { container.settingsStore.setBool(SK.NOTIFICATION_LEDGER, true) }
                        warning = false
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine)
                ) { Text("去授权") }
            },
            dismissButton = { TextButton(onClick = { warning = false }) { Text("取消") } }
        )
    }
}
