package com.xiaoman.campus.ui.ledger

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.People
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.DateUtils
import com.xiaoman.campus.data.MoneyUtils
import com.xiaoman.campus.data.db.SocialLedgerEntity
import com.xiaoman.campus.ui.components.SegmentedTabs
import com.xiaoman.campus.ui.components.XiaomanCard
import com.xiaoman.campus.ui.theme.XColor
import com.xiaoman.campus.ui.util.SimpleVmFactory
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SocialLedgerViewModel(private val container: AppContainer) : ViewModel() {
    val items = container.socialLedgerRepository.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun add(item: SocialLedgerEntity) {
        viewModelScope.launch { container.socialLedgerRepository.add(item) }
    }

    fun delete(item: SocialLedgerEntity) {
        viewModelScope.launch { container.socialLedgerRepository.delete(item) }
    }
}

@Composable
fun SocialLedgerScreen(container: AppContainer, onBack: () -> Unit) {
    val vm: SocialLedgerViewModel = viewModel(factory = SimpleVmFactory { SocialLedgerViewModel(container) })
    val items by vm.items.collectAsStateWithLifecycle()
    var tab by remember { mutableStateOf("人情往来") }
    var showAdd by remember { mutableStateOf(false) }
    val filtered = items.filter { if (tab == "AA分账") it.type == "aa" else it.type == "gift" }
    val given = items.filter { it.type == "gift" && it.direction == "out" }.sumOf { it.amount }
    val received = items.filter { it.type == "gift" && it.direction == "in" }.sumOf { it.amount }
    val aaShare = items.filter { it.type == "aa" }.sumOf { it.share }

    Box(Modifier.fillMaxSize().statusBarsPadding()) {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.ArrowBackIosNew, contentDescription = "返回", tint = XColor.Ink, modifier = Modifier.size(19.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text("人情账", style = MaterialTheme.typography.headlineSmall, color = XColor.Ink)
                        Text("只记人情往来，不动普通账本", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                    }
                    Icon(Icons.Rounded.People, contentDescription = null, tint = XColor.Berry)
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SocialStat("我给出", given, XColor.Wheat, Modifier.weight(1f))
                    SocialStat("我收到", received, XColor.Pine, Modifier.weight(1f))
                    SocialStat("AA 我这份", aaShare, XColor.Info, Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                SegmentedTabs(listOf("人情往来", "AA分账"), tab, { tab = it }, Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
            }
            if (filtered.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("🌿", style = MaterialTheme.typography.headlineLarge)
                        Text("还没有记录", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                        Text(
                            if (tab == "AA分账") "一起吃饭、拼单、合买，都可以记在这里" else "红包、礼物、随礼，只记往来，不影响支出",
                            style = MaterialTheme.typography.bodySmall,
                            color = XColor.InkSecondary
                        )
                    }
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        SocialCard(item, onDelete = { vm.delete(item) })
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }
        FloatingActionButton(
            onClick = { showAdd = true },
            containerColor = XColor.Berry,
            contentColor = Color.White,
            shape = CircleShape,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 22.dp, bottom = 22.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "记人情")
        }
    }
    if (showAdd) {
        SocialAddDialog(defaultType = if (tab == "AA分账") "aa" else "gift", onDismiss = { showAdd = false }, onAdd = { vm.add(it); showAdd = false })
    }
}

@Composable
private fun SocialStat(label: String, amount: Double, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = 0.10f)).padding(10.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
        Text("¥${MoneyUtils.formatShort(amount)}", style = MaterialTheme.typography.titleSmall, color = XColor.Ink, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SocialCard(item: SocialLedgerEntity, onDelete: () -> Unit) {
    XiaomanCard(padding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(item.person.ifBlank { "未写名字" }, style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                    Spacer(Modifier.width(6.dp))
                    Surface(shape = RoundedCornerShape(7.dp), color = if (item.type == "aa") XColor.InfoSoft else XColor.BerrySoft) {
                        Text(
                            if (item.type == "aa") "AA" else if (item.direction == "in") "收到" else "给出",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (item.type == "aa") XColor.Info else XColor.Berry,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    listOf(
                        runCatching { DateUtils.weekdayCn(java.time.LocalDate.parse(item.date)) }.getOrDefault(item.date),
                        item.note.ifBlank { if (item.type == "aa") "${item.participants} 人 · 我这份 ¥${MoneyUtils.formatShort(item.share)}" else "人情往来" }
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = XColor.InkTertiary
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    "¥${MoneyUtils.formatShort(if (item.type == "aa") item.share else item.amount)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = XColor.Ink
                )
                IconButton(onClick = onDelete, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除", tint = XColor.InkTertiary, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun SocialAddDialog(defaultType: String, onDismiss: () -> Unit, onAdd: (SocialLedgerEntity) -> Unit) {
    var type by remember { mutableStateOf(defaultType) }
    var direction by remember { mutableStateOf("out") }
    var person by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var participants by remember { mutableStateOf("2") }
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("记一笔人情账") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                SegmentedTabs(listOf("人情往来", "AA分账"), if (type == "aa") "AA分账" else "人情往来", { type = if (it == "AA分账") "aa" else "gift" }, Modifier.fillMaxWidth())
                if (type == "gift") {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("out" to "我给出", "in" to "我收到").forEach { (key, label) ->
                            Surface(onClick = { direction = key }, shape = RoundedCornerShape(9.dp), color = if (direction == key) XColor.Berry else XColor.Surface, border = BorderStroke(1.dp, if (direction == key) XColor.Berry else XColor.Line)) {
                                Text(label, style = MaterialTheme.typography.labelMedium, color = if (direction == key) Color.White else XColor.InkSecondary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                            }
                        }
                    }
                }
                OutlinedTextField(value = person, onValueChange = { person = it }, label = { Text("对方 / 一起吃饭的人") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = amount, onValueChange = { amount = it.filter { c -> c.isDigit() || c == '.' }.take(8) }, label = { Text(if (type == "aa") "总金额（可选）" else "金额") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                if (type == "aa") {
                    OutlinedTextField(value = participants, onValueChange = { participants = it.filter(Char::isDigit).take(2) }, label = { Text("人数") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                    Text("AA 会按人数自动算你这一份，不进入普通账本。", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
                }
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("备注（可选）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(
                enabled = person.isNotBlank() && (amount.toDoubleOrNull() ?: 0.0) > 0,
                onClick = {
                    val a = amount.toDoubleOrNull() ?: 0.0
                    val p = participants.toIntOrNull()?.coerceAtLeast(2) ?: 2
                    onAdd(
                        SocialLedgerEntity(
                            date = DateUtils.todayKey(),
                            type = type,
                            direction = if (type == "aa") "out" else direction,
                            person = person,
                            amount = a,
                            participants = p,
                            share = if (type == "aa") a / p else a,
                            note = note
                        )
                    )
                }
            ) { Text("记下") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
