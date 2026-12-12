@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.xiaoman.campus.ui.journal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.db.CountdownEntity
import com.xiaoman.campus.ui.components.PageHeader
import com.xiaoman.campus.ui.components.PillSwitch
import com.xiaoman.campus.ui.components.SegmentedTabs
import com.xiaoman.campus.ui.components.Tag
import com.xiaoman.campus.ui.components.XiaomanCard
import com.xiaoman.campus.ui.theme.XColor
import com.xiaoman.campus.ui.util.SimpleVmFactory
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

class CountdownViewModel(private val container: AppContainer) : ViewModel() {
    val countdowns = container.countdownRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun save(item: CountdownEntity) {
        viewModelScope.launch {
            if (item.id == 0L) container.countdownRepository.add(item)
            else container.countdownRepository.update(item)
            com.xiaoman.campus.data.widget.WidgetRefresh.refreshCountdown(container.appContext)
        }
    }

    fun delete(item: CountdownEntity) {
        viewModelScope.launch {
            container.countdownRepository.delete(item)
            com.xiaoman.campus.data.widget.WidgetRefresh.refreshCountdown(container.appContext)
        }
    }
}

@Composable
fun CountdownScreen(container: AppContainer, onBack: () -> Unit) {
    val vm: CountdownViewModel = viewModel(factory = SimpleVmFactory { CountdownViewModel(container) })
    val items by vm.countdowns.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<CountdownEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader(
                title = "倒数日 / 纪念日",
                subtitle = "把期待和值得记住的日子放在这里",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { editing = null; showEditor = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = "新增", tint = XColor.Pine)
                    }
                }
            )
        }
        if (items.isEmpty()) {
            item {
                XiaomanCard {
                    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("⏳", fontSize = 36.sp)
                        Spacer(Modifier.height(8.dp))
                        Text("还没有倒数日", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                        Text(
                            "考试、放假、生日、在一起的第几天，都可以放进来。也可以直接和小满说。",
                            style = MaterialTheme.typography.bodySmall,
                            color = XColor.InkSecondary
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = { editing = null; showEditor = true },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine)
                        ) { Text("添加一个") }
                    }
                }
            }
        }
        items(items, key = { it.id }) { item ->
            CountdownCard(item) {
                editing = item
                showEditor = true
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }

    if (showEditor) {
        CountdownEditor(
            initial = editing,
            onDismiss = { showEditor = false; editing = null },
            onSave = {
                vm.save(it)
                showEditor = false
                editing = null
            },
            onDelete = {
                vm.delete(it)
                showEditor = false
                editing = null
            }
        )
    }
}

@Composable
private fun CountdownCard(item: CountdownEntity, onClick: () -> Unit) {
    val date = runCatching { LocalDate.parse(item.date) }.getOrDefault(LocalDate.now())
    val today = LocalDate.now()
    val diff = ChronoUnit.DAYS.between(today, date)
    val isAnniversary = item.type == "anniversary"
    val mainText = when {
        diff > 0 -> "还有 $diff 天"
        diff == 0L -> "就是今天"
        else -> if (isAnniversary) "已经 ${-diff} 天" else "已过去 ${-diff} 天"
    }
    val accent = when {
        diff == 0L -> XColor.Wheat
        diff in 1..7 -> XColor.Danger
        isAnniversary -> XColor.Berry
        else -> XColor.Pine
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = XColor.Surface,
        border = BorderStroke(1.dp, XColor.Line.copy(alpha = 0.8f))
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier.width(52.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("${date.monthValue}月", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
                Text(
                    date.dayOfMonth.toString().padStart(2, '0'),
                    style = MaterialTheme.typography.headlineSmall,
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        item.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = XColor.Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(6.dp))
                    Tag(
                        if (isAnniversary) "纪念日" else "倒数日",
                        if (isAnniversary) XColor.BerrySoft else XColor.PineSoft,
                        if (isAnniversary) XColor.Berry else XColor.PineDeep
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(mainText, style = MaterialTheme.typography.titleSmall, color = accent)
                val sub = buildString {
                    append(item.date)
                    if (item.repeatYearly) append(" · 每年重复")
                    if (isAnniversary && item.repeatYearly) {
                        val next = nextYearly(date, today)
                        append(" · 下次还差 ${ChronoUnit.DAYS.between(today, next)} 天")
                    }
                    if (item.note.isNotBlank()) append(" · ${item.note.take(24)}")
                }
                Text(sub, style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private fun nextYearly(date: LocalDate, today: LocalDate): LocalDate {
    var next = runCatching { date.withYear(today.year) }.getOrDefault(date)
    if (next.isBefore(today)) next = runCatching { next.plusYears(1) }.getOrDefault(next.plusYears(1))
    return next
}

@Composable
private fun CountdownEditor(
    initial: CountdownEntity?,
    onDismiss: () -> Unit,
    onSave: (CountdownEntity) -> Unit,
    onDelete: (CountdownEntity) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var date by remember { mutableStateOf(initial?.date ?: LocalDate.now().plusDays(30).toString()) }
    var type by remember { mutableStateOf(initial?.type ?: "countdown") }
    var note by remember { mutableStateOf(initial?.note.orEmpty()) }
    var repeatYearly by remember { mutableStateOf(initial?.repeatYearly ?: false) }
    var showDatePicker by remember { mutableStateOf(false) }
    val dateObj = runCatching { LocalDate.parse(date) }.getOrDefault(LocalDate.now())

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = XColor.Paper,
        dragHandle = { Box(Modifier.padding(top = 10.dp, bottom = 4.dp).width(36.dp).height(4.dp).clip(CircleShape).background(XColor.Line)) }
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding()
                .padding(horizontal = 20.dp).padding(bottom = 28.dp)
        ) {
            Text(if (initial == null) "新增倒数日" else "编辑倒数日", style = MaterialTheme.typography.headlineSmall, color = XColor.Ink)
            Spacer(Modifier.height(4.dp))
            Text("可以自己记，也可以直接在聊天里告诉小满", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(30) },
                label = { Text("名称，比如：期末考试 / 在一起第 1000 天") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            SegmentedTabs(
                options = listOf("倒数日", "纪念日"),
                selected = if (type == "anniversary") "纪念日" else "倒数日",
                onSelect = { type = if (it == "纪念日") "anniversary" else "countdown" },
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
                    Text("${dateObj.year}年${dateObj.monthValue}月${dateObj.dayOfMonth}日", style = MaterialTheme.typography.bodyLarge, color = XColor.Ink)
                    Spacer(Modifier.weight(1f))
                    Text("更改", style = MaterialTheme.typography.labelMedium, color = XColor.Pine)
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (type == "anniversary") "每年重复" else "每年重复提醒", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                    Text(
                        if (type == "anniversary") "生日、在一起纪念日可以打开" else "比如每年都要记得的日子",
                        style = MaterialTheme.typography.labelSmall,
                        color = XColor.InkSecondary
                    )
                }
                PillSwitch(repeatYearly) { repeatYearly = it }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("备注（可选）") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    onSave(
                        CountdownEntity(
                            id = initial?.id ?: 0L,
                            title = title.trim(),
                            date = date,
                            type = type,
                            note = note.trim(),
                            repeatYearly = repeatYearly,
                            color = initial?.color ?: 0,
                            pinned = initial?.pinned ?: false,
                            createdAt = initial?.createdAt ?: System.currentTimeMillis(),
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                },
                enabled = title.isNotBlank(),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) { Text("保存") }
            if (initial != null) {
                TextButton(onClick = { onDelete(initial) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = XColor.Danger, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("删除这个日子", color = XColor.Danger)
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = dateObj.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()
                    }
                    showDatePicker = false
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("取消") } }
        ) { DatePicker(state = pickerState, showModeToggle = false) }
    }
}
