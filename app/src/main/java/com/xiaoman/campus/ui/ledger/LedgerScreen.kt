@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class
)
package com.xiaoman.campus.ui.ledger

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.DateUtils
import com.xiaoman.campus.data.MoneyUtils
import com.xiaoman.campus.data.db.TransactionEntity
import com.xiaoman.campus.data.toLocalDate
import com.xiaoman.campus.data.model.EXPENSE_CATEGORIES
import com.xiaoman.campus.data.model.EXPENSE_CATEGORY_GROUPS
import com.xiaoman.campus.data.model.INCOME_CATEGORIES
import com.xiaoman.campus.data.model.INCOME_CATEGORY_GROUPS
import com.xiaoman.campus.data.model.ledgerChildOf
import com.xiaoman.campus.data.model.ledgerGroupOf
import com.xiaoman.campus.ui.components.AmountText
import com.xiaoman.campus.ui.components.DailyBarChart
import com.xiaoman.campus.ui.components.DividerLine
import com.xiaoman.campus.ui.components.DonutChart
import com.xiaoman.campus.ui.components.EmptyHint
import com.xiaoman.campus.ui.components.MiniDot
import com.xiaoman.campus.ui.components.RingProgress
import com.xiaoman.campus.ui.components.SectionTitle
import com.xiaoman.campus.ui.components.SegmentedTabs
import com.xiaoman.campus.ui.components.Tag
import com.xiaoman.campus.ui.components.XiaomanCard
import com.xiaoman.campus.ui.theme.XColor
import com.xiaoman.campus.ui.util.SimpleVmFactory
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val categoryPalette = listOf(
    XColor.Pine, XColor.Wheat, XColor.Info, XColor.Berry, XColor.Danger, Color(0xFF9A8A6B), Color(0xFF6F8D8D)
)

private val ledgerTabs = listOf("明细", "统计", "预算")

@Composable
fun LedgerScreen(
    container: AppContainer,
    initialAdd: Boolean = false,
    onOpenSocial: () -> Unit = {},
    onOpenAutoLedger: () -> Unit = {}
) {
    val vm: LedgerViewModel = viewModel(factory = SimpleVmFactory { LedgerViewModel(container) })
    val state by vm.state.collectAsStateWithLifecycle()
    val pendingAutoLedger by vm.pendingAutoLedger.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var tab by remember { mutableStateOf("明细") }
    var sheetVisible by remember { mutableStateOf(initialAdd) }
    var editing by remember { mutableStateOf<TransactionEntity?>(null) }
    var showBillImport by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().statusBarsPadding()) {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("账本", style = MaterialTheme.typography.headlineMedium, color = XColor.Ink)
                        Text(
                            if (state.summary.expense > 0) "本月已花 ¥${MoneyUtils.formatShort(state.summary.expense)}"
                            else "把每一笔都过明白",
                            style = MaterialTheme.typography.bodySmall,
                            color = XColor.InkSecondary
                        )
                    }
                    IconButton(onClick = onOpenSocial) {
                        Icon(Icons.Rounded.People, contentDescription = "人情账", tint = XColor.Berry, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = { showBillImport = true }) {
                        Icon(Icons.Rounded.ReceiptLong, contentDescription = "导入账单", tint = XColor.InkSecondary, modifier = Modifier.size(20.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MonthSelector(state.month) { delta -> vm.changeMonth(delta) }
                    Spacer(Modifier.weight(1f))
                    Text(
                        if (state.transactions.isNotEmpty()) "${state.transactions.size} 笔记录" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = XColor.InkTertiary
                    )
                }
                if (pendingAutoLedger > 0) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        onClick = onOpenAutoLedger,
                        shape = RoundedCornerShape(12.dp),
                        color = XColor.WheatSoft.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, XColor.Wheat.copy(alpha = 0.3f))
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = XColor.WheatDeep,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "有 $pendingAutoLedger 条支付通知待确认",
                                style = MaterialTheme.typography.bodySmall,
                                color = XColor.Ink
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                "去核对",
                                style = MaterialTheme.typography.labelMedium,
                                color = XColor.WheatDeep
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                SegmentedTabs(ledgerTabs, tab, { tab = it }, Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
            }
            when (tab) {
                "统计" -> StatsTab(state)
                "预算" -> BudgetTab(state, vm, context)
                else -> DetailTab(
                    state = state,
                    onEdit = { editing = it; sheetVisible = true },
                    onRecordAllowance = {
                        vm.recordAllowanceNow()
                        Toast.makeText(context, "赈灾粮已记入", Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }
        FloatingActionButton(
            onClick = { editing = null; sheetVisible = true },
            containerColor = XColor.Pine,
            contentColor = Color.White,
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 22.dp, bottom = 22.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "记一笔")
        }
    }

    if (showBillImport) {
        BillImportSheet(
            onDismiss = { showBillImport = false },
            onImport = { list ->
                vm.importBills(list) { count ->
                    Toast.makeText(context, "导入了 $count 笔新记录", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }
    if (sheetVisible) {
        AddTransactionSheet(
            initial = editing,
            accounts = state.settings.accounts,
            onDismiss = { sheetVisible = false; editing = null },
            onSave = { entity ->
                vm.save(entity)
                sheetVisible = false
                editing = null
                Toast.makeText(context, "记好了", Toast.LENGTH_SHORT).show()
            },
            onDelete = { entity ->
                vm.delete(entity)
                sheetVisible = false
                editing = null
                Toast.makeText(context, "已删除", Toast.LENGTH_SHORT).show()
            }
        )
    }
}

@Composable
private fun MonthSelector(month: String, onShift: (Int) -> Unit) {
    val label = runCatching {
        val d = LocalDate.parse("$month-01")
        "${d.year}年${d.monthValue}月"
    }.getOrDefault(month)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = XColor.Surface,
        border = BorderStroke(1.dp, XColor.Line)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onShift(-1) }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.ChevronLeft, contentDescription = "上月", tint = XColor.InkSecondary, modifier = Modifier.size(18.dp))
            }
            Text(label, style = MaterialTheme.typography.labelLarge, color = XColor.Ink)
            IconButton(onClick = { onShift(1) }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.ChevronRight, contentDescription = "下月", tint = XColor.InkSecondary, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun DetailTab(
    state: LedgerUiState,
    onEdit: (TransactionEntity) -> Unit,
    onRecordAllowance: () -> Unit
) {
    var filterGroup by remember { mutableStateOf("全部") }
    var filterChild by remember { mutableStateOf("全部") }
    val filtered = remember(state.transactions, filterGroup, filterChild) {
        state.transactions.filter { tx ->
            when {
                filterGroup == "全部" -> true
                filterGroup == "收入" -> tx.type == "income"
                tx.type != "expense" -> false
                ledgerGroupOf(tx.category) != filterGroup -> false
                filterChild != "全部" -> ledgerChildOf(tx.category) == filterChild
                else -> true
            }
        }
    }
    val progress = if (state.budget > 0) (state.summary.expense / state.budget).toFloat().coerceIn(0f, 1f) else 0f
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            XiaomanCard(padding = PaddingValues(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("本月支出", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                        Spacer(Modifier.height(2.dp))
                        AmountText(state.summary.expense, textStyle = MaterialTheme.typography.headlineLarge)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "收入 ¥${MoneyUtils.formatShort(state.summary.income)} · 结余 ¥${MoneyUtils.formatShort(state.summary.balance)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = XColor.InkSecondary
                        )
                    }
                    RingProgress(progress, 66.dp, 7.dp, if (progress > 1f) XColor.Danger else XColor.Pine) {
                        Text("${(progress * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = XColor.Ink)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().height(7.dp).clip(CircleShape).background(XColor.Track)) {
                    Box(Modifier.fillMaxWidth(progress).height(7.dp).clip(CircleShape).background(if (progress > 0.9f) XColor.Wheat else XColor.Pine))
                }
                Spacer(Modifier.height(7.dp))
                Row {
                    Text("预算 ¥${MoneyUtils.formatShort(state.budget)}", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary, modifier = Modifier.weight(1f))
                    Text("剩 ¥${MoneyUtils.formatShort((state.budget - state.summary.expense).coerceAtLeast(0.0))}", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
                }
            }
        }
        if (state.transactions.isNotEmpty()) {
            item {
                Column {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SelectChip("全部", filterGroup == "全部") {
                            filterGroup = "全部"; filterChild = "全部"
                        }
                        SelectChip("收入", filterGroup == "收入") {
                            filterGroup = "收入"; filterChild = "全部"
                        }
                        EXPENSE_CATEGORY_GROUPS.forEach { group ->
                            SelectChip("${group.emoji} ${group.name}", filterGroup == group.name) {
                                filterGroup = group.name; filterChild = "全部"
                            }
                        }
                    }
                    val group = EXPENSE_CATEGORY_GROUPS.firstOrNull { it.name == filterGroup }
                    if (group != null) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SelectChip("全部", filterChild == "全部") { filterChild = "全部" }
                            group.children.forEach { child ->
                                SelectChip(child, filterChild == child) { filterChild = child }
                            }
                        }
                    }
                    if (filterGroup != "全部") {
                        val spent = filtered.filter { it.type == "expense" }.sumOf { it.amount }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "筛选出 ${filtered.size} 笔 · 支出 ¥${MoneyUtils.formatShort(spent)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = XColor.InkTertiary
                        )
                    }
                }
            }
        }
        if (!state.allowanceReceived && state.month == DateUtils.monthKey()) {
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(XColor.WheatSoft.copy(alpha = 0.65f))
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("🌾", fontSize = 18.sp)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text("赈灾粮还没到账？", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                        Text("每月 ¥${MoneyUtils.formatShort(state.settings.monthAllowance)}，点一下先记上", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                    }
                    Text(
                        "记入",
                        style = MaterialTheme.typography.labelLarge,
                        color = XColor.WheatDeep,
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onRecordAllowance).padding(8.dp)
                    )
                }
            }
        }
        if (filtered.isEmpty()) {
            item {
                XiaomanCard {
                    EmptyHint(
                        "🪙",
                        if (state.transactions.isEmpty()) "这个月还没有记录" else "这个分类还没有记录",
                        if (state.transactions.isEmpty()) "点右下角的加号，记下第一笔吧" else "换一个分类看看"
                    )
                }
            }
        } else {
            val groups = filtered.groupBy { it.time.toLocalDate() }.toSortedMap(compareByDescending { it })
            groups.forEach { (date, list) ->
                item(key = "h-$date") {
                    val dailyExpense = list.filter { it.type == "expense" }.sumOf { it.amount }
                    val dailyIncome = list.filter { it.type == "income" }.sumOf { it.amount }
                    Row(Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            when (date) {
                                LocalDate.now() -> "今天"
                                LocalDate.now().minusDays(1) -> "昨天"
                                else -> "${date.monthValue}月${date.dayOfMonth}日 ${DateUtils.weekdayCn(date)}"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = XColor.Ink
                        )
                        Spacer(Modifier.weight(1f))
                        if (dailyExpense > 0) Text("支出 ${MoneyUtils.formatShort(dailyExpense)}", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
                        if (dailyIncome > 0) {
                            if (dailyExpense > 0) Text(" · ", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
                            Text("收入 ${MoneyUtils.formatShort(dailyIncome)}", style = MaterialTheme.typography.labelSmall, color = XColor.Pine)
                        }
                    }
                }
                items(list, key = { it.id }) { tx ->
                    TransactionRow(tx) { onEdit(tx) }
                }
            }
        }
    }
}

@Composable
private fun TransactionRow(tx: TransactionEntity, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = XColor.Surface,
        border = BorderStroke(1.dp, XColor.Line.copy(alpha = 0.8f))
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(
                    if (tx.type == "income") XColor.PineSoft else XColor.Track.copy(alpha = 0.6f)
                ),
                contentAlignment = Alignment.Center
            ) {
                Text(categoryEmoji(tx.category, tx.type), fontSize = 19.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tx.category, style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                    if (tx.source == "ai") {
                        Spacer(Modifier.width(5.dp))
                        Tag("AI", XColor.WheatSoft, XColor.WheatDeep)
                    } else if (tx.source == "bill") {
                        Spacer(Modifier.width(5.dp))
                        Tag("导入", XColor.InfoSoft, XColor.Info)
                    }
                }
                Text(
                    buildString {
                        append(tx.account)
                        if (tx.tags.isNotBlank()) append(" · ").append(tx.tags.replace(",", " "))
                        if (tx.note.isNotBlank()) append(" · ").append(tx.note)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = XColor.InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                (if (tx.type == "income") "+" else "-") + MoneyUtils.formatShort(tx.amount),
                style = MaterialTheme.typography.titleMedium,
                color = if (tx.type == "income") XColor.Pine else XColor.Ink
            )
        }
    }
}

@Composable
private fun StatsTab(state: LedgerUiState) {
    val summary = state.summary
    val prevLabel = state.prevLabel
    val top = summary.byCategory.take(5)
    val rest = summary.byCategory.drop(5).sumOf { it.second }
    val donutData = if (rest > 0) top + ("其他" to rest) else top
    val days = runCatching { LocalDate.parse("${state.month}-01").lengthOfMonth() }.getOrDefault(30)
    val isCurrent = state.month == DateUtils.monthKey()
    val prev = state.prevSummary.expense
    val delta = summary.expense - prev

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            XiaomanCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DonutChart(donutData, categoryPalette, size = 140.dp, stroke = 22.dp) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("总支出", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
                            Text("¥${MoneyUtils.formatShort(summary.expense)}", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                        }
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        if (summary.byCategory.isEmpty()) {
                            Text("还没有支出", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                        }
                        summary.byCategory.take(4).forEachIndexed { i, pair ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                MiniDot(categoryPalette[i % categoryPalette.size], 8.dp)
                                Spacer(Modifier.width(8.dp))
                                Text(pair.first, style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary, modifier = Modifier.weight(1f))
                                Text("${(pair.second / summary.expense * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = XColor.Ink)
                            }
                        }
                    }
                }
            }
        }
        item {
            SectionTitle("花钱排行", subtitle = "按分类看这个月")
            Spacer(Modifier.height(10.dp))
            XiaomanCard {
                if (summary.byCategory.isEmpty()) {
                    EmptyHint("🍃", "还没有数据", "记几笔之后这里就有故事了")
                } else {
                    summary.byCategory.forEachIndexed { index, (cat, amount) ->
                        if (index > 0) Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(categoryEmoji(cat, "expense"), fontSize = 17.sp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Row {
                                    Text(cat, style = MaterialTheme.typography.bodyMedium, color = XColor.Ink, modifier = Modifier.weight(1f))
                                    Text("¥${MoneyUtils.formatShort(amount)}", style = MaterialTheme.typography.labelLarge, color = XColor.Ink)
                                }
                                Spacer(Modifier.height(5.dp))
                                Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(XColor.Track)) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth((amount / summary.expense).toFloat())
                                            .height(5.dp)
                                            .clip(CircleShape)
                                            .background(categoryPalette[index % categoryPalette.size])
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        item {
            SectionTitle("每日支出", subtitle = "看哪天手最松")
            Spacer(Modifier.height(10.dp))
            XiaomanCard {
                DailyBarChart(
                    values = summary.byDay,
                    days = days,
                    highlightDay = if (isCurrent) LocalDate.now().dayOfMonth else -1
                )
                Spacer(Modifier.height(6.dp))
                Row {
                    Text("1日", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
                    Spacer(Modifier.weight(1f))
                    Text("${days}日", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
                }
            }
        }
        item {
            SectionTitle("账户", subtitle = "钱从哪出去的")
            Spacer(Modifier.height(10.dp))
            XiaomanCard {
                if (summary.byAccount.isEmpty()) {
                    Text("还没有支出", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                } else {
                    summary.byAccount.forEachIndexed { i, (account, amount) ->
                        if (i > 0) Spacer(Modifier.height(10.dp))
                        Row {
                            Text(account, style = MaterialTheme.typography.bodyMedium, color = XColor.Ink, modifier = Modifier.weight(1f))
                            Text("¥${MoneyUtils.formatShort(amount)}", style = MaterialTheme.typography.bodyMedium, color = XColor.InkSecondary)
                        }
                    }
                }
            }
        }
        item {
            XiaomanCard(background = XColor.PineSoft.copy(alpha = 0.5f), borderColor = Color.Transparent) {
                Text("和上月比", style = MaterialTheme.typography.labelMedium, color = XColor.PineDeep)
                Spacer(Modifier.height(4.dp))
                Text(
                    when {
                        prev <= 0.0 -> "上月还没有记账记录"
                        delta > 0 -> "多花了 ¥${MoneyUtils.formatShort(delta)}，${prevLabel}花了 ¥${MoneyUtils.formatShort(prev)}"
                        delta < 0 -> "比${prevLabel}少花 ¥${MoneyUtils.formatShort(-delta)}，保持住"
                        else -> "和${prevLabel}花得一样"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = XColor.Ink
                )
            }
        }
    }
}

private val LedgerUiState.prevLabel: String
    get() = prevMonthLabel

@Composable
private fun BudgetTab(state: LedgerUiState, vm: LedgerViewModel, context: android.content.Context) {
    var monthlyBudget by remember(state.settings) { mutableStateOf(state.settings.monthlyBudget.toString()) }
    var allowance by remember(state.settings) { mutableStateOf(state.settings.monthAllowance.toString()) }
    var allowanceDay by remember(state.settings) { mutableStateOf(state.settings.allowanceDay.toString()) }
    var autoAllowance by remember(state.settings) { mutableStateOf(state.settings.allowanceAutoRecord) }
    val categoryBudgets = remember(state.settings) {
        mutableStateOf(
            EXPENSE_CATEGORIES.associateWith { state.settings.categoryBudgets[it]?.takeIf { v -> v > 0 }?.toString().orEmpty() }
        )
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            XiaomanCard(background = XColor.WheatSoft.copy(alpha = 0.4f), borderColor = Color.Transparent) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("🌾", fontSize = 26.sp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("赈灾粮", style = MaterialTheme.typography.titleLarge, color = XColor.Ink)
                        Text("爸妈给的生活费，每月固定到账", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                    }
                    if (state.allowanceReceived) Tag("本月已到账", XColor.PineSoft, XColor.PineDeep)
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = allowance,
                        onValueChange = { allowance = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("每月金额") },
                        prefix = { Text("¥") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = allowanceDay,
                        onValueChange = { allowanceDay = it.filter { c -> c.isDigit() }.take(2) },
                        label = { Text("到账日") },
                        suffix = { Text("号") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(110.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("每月自动记一笔收入", style = MaterialTheme.typography.bodyMedium, color = XColor.Ink)
                        Text("到日子了小满会帮你记上", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                    }
                    com.xiaoman.campus.ui.components.PillSwitch(autoAllowance) { autoAllowance = it }
                }
            }
        }
        item {
            XiaomanCard {
                Text("本月总预算", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                Text("整月花钱上限，下面再按分类拆开", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = monthlyBudget,
                    onValueChange = { monthlyBudget = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("月预算") },
                    prefix = { Text("¥") },
                    textStyle = MaterialTheme.typography.titleLarge,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                val typedBudget = monthlyBudget.toDoubleOrNull() ?: 0.0
                if (typedBudget > 0) {
                    Spacer(Modifier.height(10.dp))
                    val ratio = (state.summary.expense / typedBudget).toFloat().coerceIn(0f, 1f)
                    Box(Modifier.fillMaxWidth().height(7.dp).clip(CircleShape).background(XColor.Track)) {
                        Box(
                            Modifier.fillMaxWidth(ratio).height(7.dp).clip(CircleShape)
                                .background(if (ratio > 0.9f) XColor.Danger else XColor.Pine)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row {
                        Text(
                            "已花 ¥${MoneyUtils.formatShort(state.summary.expense)} · ${(ratio * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = XColor.InkTertiary
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            "剩 ¥${MoneyUtils.formatShort((typedBudget - state.summary.expense).coerceAtLeast(0.0))}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (ratio > 0.9f) XColor.Danger else XColor.Pine
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                DividerLine()
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("分类预算", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                        Text("不填就不单独限制", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                    }
                    val allocated = categoryBudgets.value.values.sumOf { it.toDoubleOrNull() ?: 0.0 }
                    Text(
                        "已分配 ¥${MoneyUtils.formatShort(allocated)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = XColor.InkTertiary
                    )
                }
                Spacer(Modifier.height(10.dp))
                val spentByGroup = remember(state.summary.byCategory) {
                    state.summary.byCategory.groupBy({ ledgerGroupOf(it.first) }, { it.second })
                        .mapValues { entry -> entry.value.sum() }
                }
                EXPENSE_CATEGORIES.forEachIndexed { index, cat ->
                    if (index > 0) DividerLine()
                    val spent = spentByGroup[cat] ?: 0.0
                    val limitText = categoryBudgets.value[cat].orEmpty()
                    val limit = limitText.toDoubleOrNull() ?: 0.0
                    Column(Modifier.padding(vertical = 9.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(XColor.Track.copy(alpha = 0.55f)),
                                contentAlignment = Alignment.Center
                            ) { Text(categoryEmoji(cat, "expense"), fontSize = 16.sp) }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(cat, style = MaterialTheme.typography.bodyMedium, color = XColor.Ink)
                                Text(
                                    "已花 ¥${MoneyUtils.formatShort(spent)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = XColor.InkTertiary
                                )
                            }
                            OutlinedTextField(
                                value = limitText,
                                onValueChange = { v ->
                                    categoryBudgets.value = categoryBudgets.value.toMutableMap().apply {
                                        put(cat, v.filter { c -> c.isDigit() || c == '.' })
                                    }
                                },
                                placeholder = { Text("不限") },
                                prefix = { Text("¥") },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.width(108.dp)
                            )
                        }
                        if (limit > 0) {
                            Spacer(Modifier.height(7.dp))
                            val ratio = (spent / limit).toFloat().coerceIn(0f, 1f)
                            Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(XColor.Track)) {
                                Box(
                                    Modifier.fillMaxWidth(ratio).height(5.dp).clip(CircleShape)
                                        .background(if (spent > limit) XColor.Danger else XColor.Pine)
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                if (spent > limit) "超出 ¥${MoneyUtils.formatShort(spent - limit)}"
                                else "还剩 ¥${MoneyUtils.formatShort(limit - spent)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (spent > limit) XColor.Danger else XColor.InkTertiary,
                                modifier = Modifier.padding(start = 44.dp)
                            )
                        }
                    }
                }
            }
        }
        item {
            Button(
                onClick = {
                    vm.saveBudget(
                        monthlyBudget = monthlyBudget.toDoubleOrNull() ?: 0.0,
                        allowance = allowance.toDoubleOrNull() ?: 0.0,
                        allowanceDay = allowanceDay.toIntOrNull() ?: 1,
                        autoAllowance = autoAllowance,
                        categoryBudgets = categoryBudgets.value.mapNotNull { (k, v) ->
                            v.toDoubleOrNull()?.takeIf { it > 0 }?.let { k to it }
                        }.toMap()
                    )
                    Toast.makeText(context, "预算已保存", Toast.LENGTH_SHORT).show()
                },
                colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text("保存设置", style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

@Composable
private fun AddTransactionSheet(
    initial: TransactionEntity?,
    accounts: List<String>,
    onDismiss: () -> Unit,
    onSave: (TransactionEntity) -> Unit,
    onDelete: (TransactionEntity) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var type by remember(initial) { mutableStateOf(initial?.type ?: "expense") }
    var amount by remember(initial) { mutableStateOf(initial?.amount?.let { MoneyUtils.formatShort(it) } ?: "") }
    var categoryGroup by remember(initial) {
        mutableStateOf(initial?.category?.let { ledgerGroupOf(it) } ?: "餐饮")
    }
    var category by remember(initial) {
        mutableStateOf(initial?.category?.let { ledgerChildOf(it) } ?: "午餐")
    }
    var account by remember(initial) { mutableStateOf(initial?.account ?: accounts.firstOrNull() ?: "微信") }
    var tags by remember(initial) { mutableStateOf(initial?.tags?.split(",")?.filter { it.isNotBlank() } ?: emptyList()) }
    var customTags by remember(initial) { mutableStateOf("") }
    var note by remember(initial) { mutableStateOf(initial?.note ?: "") }
    var date by remember(initial) {
        mutableStateOf(initial?.time?.toLocalDate() ?: LocalDate.now())
    }
    var showDatePicker by remember { mutableStateOf(false) }
    val groups = if (type == "income") INCOME_CATEGORY_GROUPS else EXPENSE_CATEGORY_GROUPS
    val baseChildren = groups.firstOrNull { it.name == categoryGroup }?.children ?: groups.first().children
    val currentChildren = if (category !in baseChildren && category == categoryGroup) baseChildren + category else baseChildren
    LaunchedEffect(type) {
        if (groups.none { it.name == categoryGroup }) categoryGroup = groups.first().name
        val children = groups.firstOrNull { it.name == categoryGroup }?.children ?: groups.first().children
        if (category !in children && category != categoryGroup) category = children.first()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = XColor.Paper,
        dragHandle = { Box(Modifier.padding(top = 10.dp, bottom = 4.dp).width(36.dp).height(4.dp).clip(CircleShape).background(XColor.Line)) }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 30.dp)
        ) {
            Text(if (initial == null) "记一笔" else "改一笔", style = MaterialTheme.typography.headlineSmall, color = XColor.Ink)
            Spacer(Modifier.height(12.dp))
            SegmentedTabs(listOf("支出", "收入"), if (type == "expense") "支出" else "收入", { tab ->
                type = if (tab == "支出") "expense" else "income"
            }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = amount,
                onValueChange = { v -> amount = v.filter { c -> c.isDigit() || c == '.' }.let { if (it.count { c -> c == '.' } > 1) it.dropLast(1) else it } },
                label = { Text("金额") },
                prefix = { Text("¥", style = MaterialTheme.typography.titleLarge) },
                textStyle = MaterialTheme.typography.headlineMedium,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(14.dp))
            Text("一级分类", style = MaterialTheme.typography.labelLarge, color = XColor.InkSecondary)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                groups.forEach { group ->
                    SelectChip(
                        text = "${group.emoji} ${group.name}",
                        selected = categoryGroup == group.name,
                        onClick = {
                            categoryGroup = group.name
                            category = group.children.first()
                        }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text("二级分类", style = MaterialTheme.typography.labelLarge, color = XColor.InkSecondary)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                currentChildren.forEach { child ->
                    SelectChip(
                        text = child,
                        selected = category == child,
                        onClick = { category = child }
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("账户", style = MaterialTheme.typography.labelLarge, color = XColor.InkSecondary)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                accounts.forEach { acc ->
                    SelectChip(text = acc, selected = account == acc, onClick = { account = acc })
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("标签", style = MaterialTheme.typography.labelLarge, color = XColor.InkSecondary)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("早饭", "午饭", "晚饭", "奶茶", "网购", "聚会", "学习", "刚需").forEach { tag ->
                    SelectChip(
                        text = tag,
                        selected = tags.contains(tag),
                        onClick = { tags = if (tags.contains(tag)) tags - tag else tags + tag }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = customTags,
                onValueChange = { customTags = it },
                label = { Text("自定义标签（用逗号分隔）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("备注") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            Surface(
                onClick = { showDatePicker = true },
                shape = RoundedCornerShape(14.dp),
                color = XColor.Surface,
                border = BorderStroke(1.dp, XColor.Line)
            ) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Event, contentDescription = null, tint = XColor.Pine, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "${date.year}年${date.monthValue}月${date.dayOfMonth}日 ${DateUtils.weekdayCn(date)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = XColor.Ink
                    )
                    Spacer(Modifier.weight(1f))
                    Text("更改", style = MaterialTheme.typography.labelMedium, color = XColor.Pine)
                }
            }
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = {
                    val value = amount.toDoubleOrNull() ?: 0.0
                    if (value <= 0) return@Button
                    val allTags = (tags + customTags.split(",", "，").map { it.trim() }).filter { it.isNotBlank() }.distinct()
                    val timeOfDay = initial?.let {
                        Instant.ofEpochMilli(it.time).atZone(ZoneId.systemDefault()).toLocalTime()
                    } ?: LocalTime.now()
                    val time = LocalDateTime.of(date, timeOfDay)
                        .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    onSave(
                        TransactionEntity(
                            id = initial?.id ?: 0L,
                            type = type,
                            amount = value,
                            category = if (categoryGroup == category) categoryGroup else "$categoryGroup / $category",
                            account = account,
                            tags = allTags.joinToString(","),
                            note = note,
                            time = time,
                            source = initial?.source ?: "manual"
                        )
                    )
                },
                enabled = (amount.toDoubleOrNull() ?: 0.0) > 0,
                colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text(if (initial == null) "记下这笔" else "保存修改", style = MaterialTheme.typography.titleSmall)
            }
            if (initial != null) {
                TextButton(
                    onClick = { onDelete(initial) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = XColor.Danger, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("删除这笔", color = XColor.Danger)
                }
            }
        }
    }

    if (showDatePicker) {
        val initialMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    showDatePicker = false
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("取消") } }
        ) {
            DatePicker(state = pickerState, showModeToggle = false)
        }
    }
}

@Composable
private fun SelectChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(11.dp),
        color = if (selected) XColor.Pine else XColor.Surface,
        border = BorderStroke(1.dp, if (selected) XColor.Pine else XColor.Line)
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) Color.White else XColor.InkSecondary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

fun categoryEmoji(category: String, type: String): String {
    val key = category.substringBefore(" / ").substringBefore("·")
    if (type == "income") {
        return when (key) {
            "赈灾粮" -> "🌾"; "兼职" -> "💼"; "奖学金" -> "🏆"; "红包" -> "🧧"; "退款" -> "↩️"; else -> "💰"
        }
    }
    return when (key) {
        "餐饮" -> "🍚"; "购物" -> "🛍️"; "交通" -> "🚌"; "学习" -> "📚"; "娱乐" -> "🎬"
        "住宿" -> "🏠"; "通讯" -> "📱"; "医疗" -> "💊"; "人情" -> "🎁"; else -> "🧾"
    }
}
