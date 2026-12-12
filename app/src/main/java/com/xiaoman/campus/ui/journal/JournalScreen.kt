@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class
)
package com.xiaoman.campus.ui.journal

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Today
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.DateUtils
import com.xiaoman.campus.data.model.MOODS
import com.xiaoman.campus.data.model.WEATHERS
import com.xiaoman.campus.data.db.DiaryEntity
import com.xiaoman.campus.data.db.NoteEntity
import com.xiaoman.campus.data.db.TodoEntity
import com.xiaoman.campus.data.toLocalDate
import com.xiaoman.campus.ui.components.EmptyHint
import com.xiaoman.campus.ui.components.SectionTitle
import com.xiaoman.campus.ui.components.SegmentedTabs
import com.xiaoman.campus.ui.components.Tag
import com.xiaoman.campus.ui.components.XiaomanCard
import com.xiaoman.campus.ui.theme.XColor
import com.xiaoman.campus.ui.util.SimpleVmFactory
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

/** 便签纸色跟随深浅主题，避免深色模式下浅纸配浅字看不清。 */
@Composable
private fun noteColors(): List<Color> = if (XColor.isDark) {
    listOf(XColor.Surface, XColor.PineSoft, XColor.WheatSoft, XColor.InfoSoft, XColor.BerrySoft, XColor.Track)
} else {
    listOf(
        XColor.Surface, Color(0xFFFBF3E3), Color(0xFFEDF4EC),
        Color(0xFFEDF1F7), Color(0xFFF8EEF0), Color(0xFFF3F1E7)
    )
}

@Composable
fun JournalScreen(
    container: AppContainer,
    initialAdd: Boolean = false,
    initialTab: String = "diary",
    onOpenCountdown: () -> Unit = {}
) {
    val vm: JournalViewModel = viewModel(factory = SimpleVmFactory { JournalViewModel(container) })
    val diaries by vm.diaries.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val todos by vm.todos.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var tab by remember {
        mutableStateOf(
            when (initialTab) {
                "notes", "todo" -> "作业"
                else -> "日记"
            }
        )
    }
    var searchOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var editingDiary by remember { mutableStateOf<DiaryEntity?>(null) }
    var editingNote by remember { mutableStateOf<NoteEntity?>(null) }
    var showDiaryEditor by remember { mutableStateOf(initialAdd && initialTab == "diary") }
    var showNoteEditor by remember { mutableStateOf(false) }
    var showTodoEditor by remember { mutableStateOf(initialAdd && initialTab == "todo") }
    var editingTodo by remember { mutableStateOf<TodoEntity?>(null) }
    var filterDate by remember { mutableStateOf<LocalDate?>(null) }
    var presetDate by remember { mutableStateOf<LocalDate?>(null) }

    val filteredDiaries = remember(diaries, filterDate, query) {
        diaries.filter { d ->
            (filterDate == null || d.date == filterDate.toString()) &&
                (query.isBlank() || d.title.contains(query, true) || d.content.contains(query, true) || d.tags.contains(query, true))
        }.sortedWith(compareByDescending<DiaryEntity> { it.pinned }.thenByDescending { it.date }.thenByDescending { it.updatedAt })
    }

    val filteredNotes = remember(notes, query) {
        notes.filter { n ->
            query.isBlank() || n.title.contains(query, true) || n.content.contains(query, true) || n.tags.contains(query, true)
        }.sortedWith(compareByDescending<NoteEntity> { it.pinned }.thenByDescending { it.updatedAt })
    }

    val filteredTodos = remember(todos, query) {
        todos.filter { t ->
            query.isBlank() || t.title.contains(query, true) || t.detail.contains(query, true) || t.courseName.contains(query, true)
        }
    }

    val streakDays = remember(diaries) { container.journalRepository.streakDays(diaries) }
    val daysTogether = remember(settings.firstOpen) { DateUtils.daysTogether(settings.firstOpen) }

    Box(Modifier.fillMaxSize().statusBarsPadding()) {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("手账", style = MaterialTheme.typography.headlineMedium, color = XColor.Ink)
                        Text(
                            "陪你 $daysTogether 天 · 连续记录 $streakDays 天",
                            style = MaterialTheme.typography.bodySmall,
                            color = XColor.InkSecondary
                        )
                    }
                    IconButton(onClick = onOpenCountdown) {
                        Icon(Icons.Rounded.EventNote, contentDescription = "倒数日 / 纪念日", tint = XColor.WheatDeep)
                    }
                    IconButton(onClick = { searchOpen = !searchOpen; if (!searchOpen) query = "" }) {
                        Icon(Icons.Rounded.Search, contentDescription = "搜索", tint = XColor.InkSecondary)
                    }
                }
                Spacer(Modifier.height(10.dp))
                SegmentedTabs(listOf("日记", "作业"), tab, { tab = it }, Modifier.fillMaxWidth())
                if (searchOpen) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = {
                            Text(
                                when (tab) {
                                    "日记" -> "搜日记内容或标签"
                                    else -> "搜作业、课程或截止日期"
                                }
                            )
                        },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = XColor.InkTertiary, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            if (query.isNotBlank()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "清空", tint = XColor.InkTertiary, modifier = Modifier.size(18.dp))
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
            when (tab) {
                "日记" -> DiaryList(
                    diaries = filteredDiaries,
                    allDiaries = diaries,
                    filterDate = filterDate,
                    onClearFilter = { filterDate = null },
                    onOpen = { d -> editingDiary = d; showDiaryEditor = true },
                    onOpenDate = { date ->
                        val existing = diaries.firstOrNull { it.date == date.toString() }
                        presetDate = date
                        editingDiary = existing
                        showDiaryEditor = true
                    }
                )
                else -> TodoList(
                    todos = filteredTodos,
                    queryEmpty = query.isBlank(),
                    onToggle = vm::toggleTodo,
                    onOpen = { t -> editingTodo = t; showTodoEditor = true },
                    onDelete = vm::deleteTodo
                )
            }
        }
        FloatingActionButton(
            onClick = {
                when (tab) {
                    "日记" -> {
                        presetDate = null
                        editingDiary = null
                        showDiaryEditor = true
                    }
                    else -> {
                        editingTodo = null
                        showTodoEditor = true
                    }
                }
            },
            containerColor = XColor.Pine,
            contentColor = Color.White,
            shape = CircleShape,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 22.dp, bottom = 22.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = if (tab == "日记") "写日记" else "新建作业")
        }
    }

    if (showDiaryEditor) {
        DiaryEditor(
            initial = editingDiary,
            presetDate = presetDate,
            onDismiss = { showDiaryEditor = false; editingDiary = null; presetDate = null },
            onSave = { diary ->
                vm.saveDiary(diary)
                showDiaryEditor = false
                editingDiary = null
            },
            onDelete = { diary ->
                vm.deleteDiary(diary)
                showDiaryEditor = false
                editingDiary = null
            },
            loadSummary = { date -> vm.dailySummary(date) }
        )
    }
    if (showNoteEditor) {
        NoteEditor(
            initial = editingNote,
            onDismiss = { showNoteEditor = false; editingNote = null },
            onSave = { note ->
                vm.saveNote(note)
                showNoteEditor = false
                editingNote = null
            },
            onDelete = { note ->
                vm.deleteNote(note)
                showNoteEditor = false
                editingNote = null
            }
        )
    }
    if (showTodoEditor) {
        TodoEditor(
            initial = editingTodo,
            onDismiss = { showTodoEditor = false; editingTodo = null },
            onSave = { todo ->
                vm.saveTodo(todo)
                showTodoEditor = false
                editingTodo = null
            },
            onDelete = { todo ->
                vm.deleteTodo(todo)
                showTodoEditor = false
                editingTodo = null
            }
        )
    }
}

@Composable
private fun TodoList(
    todos: List<TodoEntity>,
    queryEmpty: Boolean,
    onToggle: (TodoEntity) -> Unit,
    onOpen: (TodoEntity) -> Unit,
    onDelete: (TodoEntity) -> Unit
) {
    val pending = todos.filter { !it.done }
    val done = todos.filter { it.done }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("待办", style = MaterialTheme.typography.titleLarge, color = XColor.Ink)
                Spacer(Modifier.weight(1f))
                Text(
                    "${pending.size} 件没做 · ${done.size} 件完成",
                    style = MaterialTheme.typography.labelSmall,
                    color = XColor.InkTertiary
                )
            }
        }
        if (todos.isEmpty()) {
            item {
                XiaomanCard {
                    EmptyHint("📝", if (queryEmpty) "还没有待办" else "没搜到", "作业、要交的表、约好的事，都可以记这里")
                }
            }
        }
        items(pending, key = { it.id }) { todo ->
            TodoRow(todo, onToggle, onOpen, onDelete)
        }
        if (done.isNotEmpty()) {
            item {
                Text("已完成", style = MaterialTheme.typography.labelMedium, color = XColor.InkTertiary, modifier = Modifier.padding(top = 4.dp))
            }
            items(done, key = { it.id }) { todo ->
                TodoRow(todo, onToggle, onOpen, onDelete)
            }
        }
    }
}

@Composable
private fun TodoRow(
    todo: TodoEntity,
    onToggle: (TodoEntity) -> Unit,
    onOpen: (TodoEntity) -> Unit,
    onDelete: (TodoEntity) -> Unit
) {
    val overdue = !todo.done && todo.dueDate.isNotBlank() &&
        runCatching { LocalDate.parse(todo.dueDate).isBefore(LocalDate.now()) }.getOrDefault(false)
    XiaomanCard(padding = PaddingValues(horizontal = 14.dp, vertical = 10.dp), onClick = { onOpen(todo) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (todo.done) XColor.Pine else Color.Transparent)
                    .border(1.5.dp, if (todo.done) XColor.Pine else XColor.Line, CircleShape)
                    .clickable { onToggle(todo) },
                contentAlignment = Alignment.Center
            ) {
                if (todo.done) {
                    Icon(Icons.Rounded.Check, contentDescription = "完成", tint = Color.White, modifier = Modifier.size(14.dp))
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    todo.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (todo.done) XColor.InkTertiary else XColor.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (todo.detail.isNotBlank()) {
                    Text(todo.detail, style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 3.dp)) {
                    if (todo.dueDate.isNotBlank()) {
                        Text(
                            "截止 ${todo.dueDate}" + if (overdue) " · 已过期" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (overdue) XColor.Danger else XColor.InkTertiary
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    if (todo.courseName.isNotBlank()) {
                        Tag(todo.courseName, XColor.PineSoft, XColor.PineDeep)
                    }
                    if (todo.priority == "high" && !todo.done) {
                        Spacer(Modifier.width(5.dp))
                        Tag("重要", XColor.WheatSoft, XColor.WheatDeep)
                    }
                    if (todo.source == "ai") {
                        Spacer(Modifier.width(5.dp))
                        Tag("AI", XColor.InfoSoft, XColor.Info)
                    }
                }
            }
            IconButton(onClick = { onDelete(todo) }, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除", tint = XColor.InkTertiary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun TodoEditor(
    initial: TodoEntity?,
    onDismiss: () -> Unit,
    onSave: (TodoEntity) -> Unit,
    onDelete: (TodoEntity) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var detail by remember { mutableStateOf(initial?.detail.orEmpty()) }
    var dueDate by remember { mutableStateOf(initial?.dueDate.orEmpty()) }
    var courseName by remember { mutableStateOf(initial?.courseName.orEmpty()) }
    var priority by remember { mutableStateOf(initial?.priority ?: "normal") }
    var showDatePicker by remember { mutableStateOf(false) }
    var images by remember { mutableStateOf(initial?.images?.split(",")?.filter { it.isNotBlank() } ?: emptyList()) }
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            copyJournalImage(context, uri)?.let { images = images + it }
        }
    }

    fun quickDate(offsetDays: Long) {
        dueDate = LocalDate.now().plusDays(offsetDays).toString()
    }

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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (initial == null) "新增待办" else "编辑待办", style = MaterialTheme.typography.headlineSmall, color = XColor.Ink)
                    Text(
                        "作业、要交的东西、答应别人的事，都可以先放这里",
                        style = MaterialTheme.typography.labelSmall,
                        color = XColor.InkTertiary
                    )
                }
                Surface(
                    onClick = {
                        if (title.isNotBlank()) {
                            onSave(
                                TodoEntity(
                                    id = initial?.id ?: 0L,
                                    title = title.trim(),
                                    detail = detail.trim(),
                                    dueDate = dueDate.trim(),
                                    courseName = courseName.trim(),
                                    priority = priority,
                                    images = images.joinToString(","),
                                    done = initial?.done ?: false,
                                    source = initial?.source ?: "manual",
                                    createdAt = initial?.createdAt ?: System.currentTimeMillis(),
                                    completedAt = initial?.completedAt ?: 0L
                                )
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = if (title.isBlank()) XColor.Track else XColor.Pine
                ) {
                    Text(
                        "保存",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (title.isBlank()) XColor.InkTertiary else Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(80) },
                label = { Text("要做什么") },
                placeholder = { Text("例如：周五交高数作业") },
                textStyle = MaterialTheme.typography.titleMedium,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Text("截止日期", style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary)
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("今天" to 0L, "明天" to 1L, "三天后" to 3L, "一周后" to 7L).forEach { (label, days) ->
                    Surface(
                        onClick = { quickDate(days) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (dueDate == LocalDate.now().plusDays(days).toString()) XColor.PineSoft else XColor.Surface,
                        border = BorderStroke(1.dp, if (dueDate == LocalDate.now().plusDays(days).toString()) XColor.Pine else XColor.Line)
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (dueDate == LocalDate.now().plusDays(days).toString()) XColor.PineDeep else XColor.InkSecondary,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                        )
                    }
                }
                Surface(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(10.dp),
                    color = XColor.WheatSoft,
                    border = BorderStroke(1.dp, XColor.Wheat.copy(alpha = 0.4f))
                ) {
                    Row(Modifier.padding(horizontal = 11.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Today, contentDescription = null, tint = XColor.WheatDeep, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            dueDate.ifBlank { "选日期" },
                            style = MaterialTheme.typography.labelMedium,
                            color = XColor.WheatDeep
                        )
                    }
                }
                if (dueDate.isNotBlank()) {
                    Surface(
                        onClick = { dueDate = "" },
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, XColor.Line)
                    ) {
                        Text("清除", style = MaterialTheme.typography.labelMedium, color = XColor.InkTertiary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = detail,
                onValueChange = { detail = it },
                label = { Text("补充说明（可选）") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("重要程度", style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary, modifier = Modifier.weight(1f))
                listOf("normal" to "普通", "high" to "重要").forEach { (value, label) ->
                    Surface(
                        onClick = { priority = value },
                        shape = RoundedCornerShape(10.dp),
                        color = if (priority == value) XColor.WheatSoft else Color.Transparent,
                        border = BorderStroke(1.dp, if (priority == value) XColor.Wheat else XColor.Line),
                        modifier = Modifier.padding(start = 6.dp)
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (priority == value) XColor.WheatDeep else XColor.InkSecondary,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = courseName,
                onValueChange = { courseName = it },
                label = { Text("相关课程（可选）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("图片", style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary)
                Spacer(Modifier.width(8.dp))
                Surface(
                    onClick = { imagePicker.launch("image/*") },
                    shape = RoundedCornerShape(10.dp),
                    color = XColor.PineSoft
                ) {
                    Text("添加图片", style = MaterialTheme.typography.labelMedium, color = XColor.PineDeep, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                }
                Spacer(Modifier.weight(1f))
                Text("${images.size} 张", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
            }
            if (images.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    images.forEach { path ->
                        JournalImageThumb(path) { images = images - path }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    onSave(
                        TodoEntity(
                            id = initial?.id ?: 0L,
                            title = title.trim(),
                            detail = detail.trim(),
                            dueDate = dueDate.trim(),
                            courseName = courseName.trim(),
                            priority = priority,
                            images = images.joinToString(","),
                            done = initial?.done ?: false,
                            source = initial?.source ?: "manual",
                            createdAt = initial?.createdAt ?: System.currentTimeMillis(),
                            completedAt = initial?.completedAt ?: 0L
                        )
                    )
                },
                enabled = title.isNotBlank(),
                shape = RoundedCornerShape(15.dp),
                colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text("保存待办") }
            if (initial != null) {
                TextButton(onClick = { onDelete(initial) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = XColor.Danger, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("删除这条待办", color = XColor.Danger)
                }
            }
        }
    }
    if (showDatePicker) {
        val initialMillis = runCatching {
            LocalDate.parse(dueDate.ifBlank { LocalDate.now().toString() })
                .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }.getOrNull() ?: System.currentTimeMillis()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        dueDate = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()
                    }
                    showDatePicker = false
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("取消") } }
        ) { DatePicker(state = pickerState, showModeToggle = false) }
    }
}

@Composable
private fun DiaryList(
    diaries: List<DiaryEntity>,
    allDiaries: List<DiaryEntity>,
    filterDate: LocalDate?,
    onClearFilter: () -> Unit,
    onOpen: (DiaryEntity) -> Unit,
    onOpenDate: (LocalDate) -> Unit
) {
    var month by remember { mutableStateOf(YearMonth.now()) }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            XiaomanCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("这个月", style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary)
                        Text(
                            "${month.year}年${month.monthValue}月 · ${allDiaries.count { it.date.startsWith(month.toString()) }} 篇",
                            style = MaterialTheme.typography.titleMedium,
                            color = XColor.Ink
                        )
                    }
                    IconButton(onClick = { month = month.minusMonths(1) }) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "上个月", tint = XColor.InkSecondary, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = { month = month.plusMonths(1) }) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "下个月", tint = XColor.InkSecondary, modifier = Modifier.size(20.dp))
                    }
                }
                Spacer(Modifier.height(10.dp))
                val firstOffset = month.atDay(1).dayOfWeek.value - 1
                val days = month.lengthOfMonth()
                Row {
                    listOf("一", "二", "三", "四", "五", "六", "日").forEach { d ->
                        Text(d, style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
                Spacer(Modifier.height(6.dp))
                val cells = List(firstOffset) { null } + (1..days).toList()
                cells.chunked(7).forEach { week ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        week.forEach { day ->
                            if (day == null) {
                                Box(Modifier.weight(1f).height(36.dp))
                            } else {
                                val date = month.atDay(day)
                                val entry = allDiaries.firstOrNull { it.date == date.toString() }
                                val selected = filterDate == date
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .height(36.dp)
                                        .padding(2.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            when {
                                                selected -> XColor.Pine
                                                entry != null -> XColor.PineSoft
                                                date == LocalDate.now() -> XColor.WheatSoft
                                                else -> Color.Transparent
                                            }
                                        )
                                        .clickable { onOpenDate(date) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            "$day",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) Color.White else if (entry != null) XColor.PineDeep else XColor.InkSecondary
                                        )
                                        if (entry != null) {
                                            Box(Modifier.size(3.dp).clip(CircleShape).background(if (selected) Color.White else moodColor(entry.mood)))
                                        }
                                    }
                                }
                            }
                        }
                        repeat(7 - week.size) { Box(Modifier.weight(1f)) }
                    }
                }
            }
        }
        if (filterDate != null) {
            item {
                Row(
                    Modifier.clip(RoundedCornerShape(12.dp)).background(XColor.PineSoft).padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "只看 ${filterDate.monthValue}月${filterDate.dayOfMonth}日",
                        style = MaterialTheme.typography.labelMedium,
                        color = XColor.PineDeep
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "取消筛选",
                        tint = XColor.PineDeep,
                        modifier = Modifier.size(14.dp).clickable(onClick = onClearFilter)
                    )
                }
            }
        }
        if (diaries.isEmpty()) {
            item {
                XiaomanCard {
                    EmptyHint(
                        "📖",
                        if (filterDate != null) "这天没有日记" else "手账还是空的",
                        "右下角写一篇，把今天收好"
                    )
                }
            }
        }
        items(diaries, key = { it.id }) { diary ->
            DiaryCard(diary) { onOpen(diary) }
        }
    }
}

@Composable
private fun DiaryCard(diary: DiaryEntity, onClick: () -> Unit) {
    val date = runCatching { LocalDate.parse(diary.date) }.getOrDefault(LocalDate.now())
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = XColor.Surface,
        border = BorderStroke(1.dp, XColor.Line.copy(alpha = 0.8f))
    ) {
        Row(Modifier.padding(15.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(46.dp)) {
                Text("${date.monthValue}月", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
                Text(
                    date.dayOfMonth.toString().padStart(2, '0'),
                    style = MaterialTheme.typography.headlineSmall,
                    color = XColor.Pine,
                    fontWeight = FontWeight.Bold
                )
                Text(DateUtils.weekdayCn(date).removePrefix("周"), style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        diary.title.ifBlank { "无题" },
                        style = MaterialTheme.typography.titleMedium,
                        color = XColor.Ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (diary.pinned) {
                        Icon(Icons.Rounded.PushPin, contentDescription = "已置顶", tint = XColor.Wheat, modifier = Modifier.size(15.dp))
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    diary.content,
                    style = MaterialTheme.typography.bodySmall,
                    color = XColor.InkSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${moodEmoji(diary.mood)} ${diary.mood}", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
                    Text(" · ${diary.weather}", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
                    if (diary.content.isNotBlank()) {
                        Text(" · ${diary.content.length} 字", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
                    }
                    Spacer(Modifier.weight(1f))
                    if (diary.tags.isNotBlank()) {
                        Text("#" + diary.tags.replace(",", " #"), style = MaterialTheme.typography.labelSmall, color = XColor.Pine.copy(alpha = 0.8f))
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteList(notes: List<NoteEntity>, queryEmpty: Boolean, onOpen: (NoteEntity) -> Unit) {
    val palette = noteColors()
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("便签", style = MaterialTheme.typography.titleLarge, color = XColor.Ink)
                Spacer(Modifier.weight(1f))
                Text(
                    "${notes.size} 条 · 不会自己消失",
                    style = MaterialTheme.typography.labelSmall,
                    color = XColor.InkTertiary
                )
            }
        }
        if (notes.isEmpty()) {
            item {
                XiaomanCard {
                    EmptyHint("📝", if (queryEmpty) "还没有便签" else "没搜到", "怕忘的事，写下来就丢不了")
                }
            }
        }
        items(notes, key = { it.id }) { note ->
            Surface(
                onClick = { onOpen(note) },
                shape = RoundedCornerShape(18.dp),
                color = palette[(note.color % palette.size + palette.size) % palette.size],
                border = BorderStroke(1.dp, XColor.Line.copy(alpha = 0.6f))
            ) {
                Column(Modifier.padding(15.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            note.title.ifBlank { note.content.lineSequence().firstOrNull()?.take(18).orEmpty() },
                            style = MaterialTheme.typography.titleMedium,
                            color = XColor.Ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (note.pinned) {
                            Icon(Icons.Rounded.PushPin, contentDescription = "已置顶", tint = XColor.Wheat, modifier = Modifier.size(15.dp))
                        }
                    }
                    if (note.title.isNotBlank() && note.content.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            note.content,
                            style = MaterialTheme.typography.bodySmall,
                            color = XColor.InkSecondary,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            com.xiaoman.campus.data.DateUtils.formatDateTime(note.updatedAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = XColor.InkTertiary
                        )
                        Spacer(Modifier.weight(1f))
                        if (note.tags.isNotBlank()) {
                            Tag("#" + note.tags.split(",").first(), XColor.Surface.copy(alpha = 0.7f), XColor.InkSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiaryEditor(
    initial: DiaryEntity?,
    presetDate: LocalDate?,
    onDismiss: () -> Unit,
    onSave: (DiaryEntity) -> Unit,
    onDelete: (DiaryEntity) -> Unit,
    loadSummary: suspend (LocalDate) -> String
) {
    var date by remember { mutableStateOf(initial?.date ?: (presetDate ?: LocalDate.now()).toString()) }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var content by remember { mutableStateOf(initial?.content ?: "") }
    var mood by remember { mutableStateOf(initial?.mood ?: "平静") }
    var weather by remember { mutableStateOf(initial?.weather ?: "晴") }
    var tags by remember { mutableStateOf(initial?.tags ?: "") }
    var images by remember { mutableStateOf(initial?.images?.split(",")?.filter { it.isNotBlank() } ?: emptyList()) }
    var pinned by remember { mutableStateOf(initial?.pinned ?: false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showChatImages by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            copyJournalImage(context, uri)?.let { images = images + it }
        }
    }
    val dateObj = runCatching { LocalDate.parse(date) }.getOrDefault(LocalDate.now())

    fun build(): DiaryEntity = DiaryEntity(
        id = initial?.id ?: 0L,
        date = date,
        title = title.trim(),
        content = content.trim(),
        mood = mood,
        weather = weather,
        tags = tags.trim(),
        images = images.joinToString(","),
        pinned = pinned,
        createdAt = initial?.createdAt ?: System.currentTimeMillis(),
        updatedAt = System.currentTimeMillis()
    )

    fun saveAndClose() {
        val d = build()
        if (d.title.isBlank() && d.content.isBlank() && d.images.isBlank() && initial == null) {
            onDismiss()
        } else {
            onSave(d)
        }
    }

    BackHandler { saveAndClose() }

    Surface(Modifier.fillMaxSize(), color = XColor.Cream) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { saveAndClose() }) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "返回", tint = XColor.Ink)
                }
                Column(Modifier.weight(1f)) {
                    Text("日记", style = MaterialTheme.typography.titleLarge, color = XColor.Ink)
                    Text(
                        "${dateObj.year}年${dateObj.monthValue}月${dateObj.dayOfMonth}日 ${DateUtils.weekdayCn(dateObj)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = XColor.InkSecondary
                    )
                }
                Surface(
                    onClick = { saveAndClose() },
                    shape = RoundedCornerShape(12.dp),
                    color = XColor.Pine
                ) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("保存", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                }
            }
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MOODS.forEach { (m, emoji) ->
                            Surface(
                                onClick = { mood = m },
                                shape = RoundedCornerShape(11.dp),
                                color = if (mood == m) XColor.Pine else XColor.Surface,
                                border = BorderStroke(1.dp, if (mood == m) XColor.Pine else XColor.Line)
                            ) {
                                Text(
                                    "$emoji $m",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (mood == m) Color.White else XColor.InkSecondary,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                    IconButton(onClick = { pinned = !pinned }) {
                        Icon(Icons.Rounded.PushPin, contentDescription = "置顶", tint = if (pinned) XColor.Wheat else XColor.InkTertiary)
                    }
                }
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    WEATHERS.forEach { w ->
                        Surface(
                            onClick = { weather = w },
                            shape = RoundedCornerShape(9.dp),
                            color = if (weather == w) XColor.WheatSoft else Color.Transparent,
                            border = BorderStroke(1.dp, if (weather == w) XColor.Wheat else XColor.Line)
                        ) {
                            Text(
                                w,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (weather == w) XColor.WheatDeep else XColor.InkSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                    Surface(
                        onClick = { showDatePicker = true },
                        shape = RoundedCornerShape(9.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, XColor.Line)
                    ) {
                        Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Today, contentDescription = null, tint = XColor.InkTertiary, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("改日期", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 40) title = it },
                    placeholder = { Text("给今天起个标题", style = MaterialTheme.typography.titleMedium, color = XColor.InkTertiary) },
                    textStyle = MaterialTheme.typography.titleMedium,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    placeholder = { Text("今天发生了什么，想记住什么…", color = XColor.InkTertiary) },
                    textStyle = MaterialTheme.typography.bodyLarge,
                    minLines = 12,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        onClick = {
                            scope.launch {
                                val summary = loadSummary(dateObj)
                                content = (content.trimEnd() + "\n\n" + summary).trimStart()
                            }
                        },
                        shape = RoundedCornerShape(11.dp),
                        color = XColor.PineSoft
                    ) {
                        Text(
                            "插入今日小结",
                            style = MaterialTheme.typography.labelMedium,
                            color = XColor.PineDeep,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text("${content.length} 字 · 仅保存在本机", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = tags,
                    onValueChange = { tags = it },
                    label = { Text("标签（用逗号分隔）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("图片", style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary)
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        onClick = { imagePicker.launch("image/*") },
                        shape = RoundedCornerShape(10.dp),
                        color = XColor.PineSoft
                    ) {
                        Text("添加图片", style = MaterialTheme.typography.labelMedium, color = XColor.PineDeep, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        onClick = { showChatImages = true },
                        shape = RoundedCornerShape(10.dp),
                        color = XColor.WheatSoft
                    ) {
                        Text("从聊天选图", style = MaterialTheme.typography.labelMedium, color = XColor.WheatDeep, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    Text("${images.size} 张", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
                }
                if (images.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        images.forEach { path ->
                            JournalImageThumb(path) { images = images - path }
                        }
                    }
                }
                if (initial != null) {
                    Spacer(Modifier.height(16.dp))
                    TextButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = XColor.Danger, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("删除这篇日记", color = XColor.Danger)
                    }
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
    if (showDeleteConfirm && initial != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("删除这篇日记？") },
            text = { Text("删了就找不回来了。") },
            confirmButton = {
                TextButton(onClick = { showDeleteConfirm = false; onDelete(initial) }) {
                    Text("删除", color = XColor.Danger)
                }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("算了") } }
        )
    }
    if (showChatImages) {
        val chatImages = remember {
            java.io.File(context.filesDir, "chat_images").listFiles()
                ?.filter { it.isFile }
                ?.sortedByDescending { it.lastModified() }
                ?.take(24)
                ?.map { it.absolutePath }
                ?: emptyList()
        }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showChatImages = false },
            title = { Text("从聊天图片里选") },
            text = {
                if (chatImages.isEmpty()) {
                    Text(
                        "还没有和小满发过图片。去聊天里发一张，再回来就能选了。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = XColor.InkSecondary
                    )
                } else {
                    FlowRow(
                        Modifier.height(300.dp).verticalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        chatImages.forEach { path ->
                            val bmp = remember(path) { runCatching { BitmapFactory.decodeFile(path) }.getOrNull() }
                            Box(
                                Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(XColor.Line.copy(alpha = 0.25f))
                                    .clickable {
                                        if (path !in images) images = images + path
                                        showChatImages = false
                                    }
                            ) {
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "聊天图片",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showChatImages = false }) { Text("关闭") } }
        )
    }
}

@Composable
private fun NoteEditor(
    initial: NoteEntity?,
    onDismiss: () -> Unit,
    onSave: (NoteEntity) -> Unit,
    onDelete: (NoteEntity) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var content by remember { mutableStateOf(initial?.content ?: "") }
    var color by remember { mutableStateOf(initial?.color ?: 1) }
    var pinned by remember { mutableStateOf(initial?.pinned ?: false) }
    var tags by remember { mutableStateOf(initial?.tags ?: "") }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    fun build(): NoteEntity = NoteEntity(
        id = initial?.id ?: 0L,
        title = title.trim(),
        content = content.trim(),
        color = color,
        pinned = pinned,
        tags = tags.trim(),
        createdAt = initial?.createdAt ?: System.currentTimeMillis(),
        updatedAt = System.currentTimeMillis()
    )

    fun saveAndClose() {
        val n = build()
        if (n.title.isBlank() && n.content.isBlank() && initial == null) onDismiss() else onSave(n)
    }

    BackHandler { saveAndClose() }

    val palette = noteColors()
    Surface(Modifier.fillMaxSize(), color = palette[(color % palette.size + palette.size) % palette.size]) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { saveAndClose() }) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "返回", tint = XColor.Ink)
                }
                Text(if (initial == null) "新便签" else "便签", style = MaterialTheme.typography.titleLarge, color = XColor.Ink, modifier = Modifier.weight(1f))
                IconButton(onClick = { pinned = !pinned }) {
                    Icon(Icons.Rounded.PushPin, contentDescription = "置顶", tint = if (pinned) XColor.Wheat else XColor.InkTertiary)
                }
                Surface(onClick = { saveAndClose() }, shape = RoundedCornerShape(12.dp), color = XColor.Pine) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("保存", style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                }
            }
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = { Text("标题（可以不写）", color = XColor.InkTertiary) },
                    textStyle = MaterialTheme.typography.titleLarge,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    placeholder = { Text("要记住的事、要买的东西、突然的想法…", color = XColor.InkTertiary) },
                    textStyle = MaterialTheme.typography.bodyLarge,
                    minLines = 14,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("纸色", style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary)
                    Spacer(Modifier.width(8.dp))
                    palette.forEachIndexed { index, c ->
                        Box(
                            Modifier
                                .padding(end = 8.dp)
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(if (color == index) 2.dp else 1.dp, if (color == index) XColor.Pine else XColor.Line, CircleShape)
                                .clickable { color = index }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = tags,
                    onValueChange = { tags = it },
                    label = { Text("标签（用逗号分隔）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (initial != null) {
                    Spacer(Modifier.height(16.dp))
                    TextButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = XColor.Danger, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("删除这条便签", color = XColor.Danger)
                    }
                }
            }
        }
    }
    if (showDeleteConfirm && initial != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("删除这条便签？") },
            text = { Text("删了就找不回来了。") },
            confirmButton = {
                TextButton(onClick = { showDeleteConfirm = false; onDelete(initial) }) {
                    Text("删除", color = XColor.Danger)
                }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("算了") } }
        )
    }
}

/** 把用户选择的图片复制到应用私有目录，返回本地路径。 */
private fun copyJournalImage(context: Context, uri: Uri): String? = runCatching {
    val dir = java.io.File(context.filesDir, "journal_images").apply { mkdirs() }
    val file = java.io.File(dir, "img_${System.currentTimeMillis()}_${uri.hashCode()}.jpg")
    context.contentResolver.openInputStream(uri)?.use { input ->
        file.outputStream().use { output -> input.copyTo(output) }
    } ?: return null
    file.absolutePath
}.getOrNull()

@Composable
private fun JournalImageThumb(path: String, onRemove: () -> Unit) {
    val bitmap = remember(path) { runCatching { BitmapFactory.decodeFile(path) }.getOrNull() }
    Box(
        Modifier
            .size(72.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(XColor.Line.copy(alpha = 0.25f))
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "图片",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(3.dp)
                .size(18.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f))
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Close, contentDescription = "移除图片", tint = Color.White, modifier = Modifier.size(12.dp))
        }
    }
}

private fun moodEmoji(mood: String): String = MOODS.firstOrNull { it.first == mood }?.second ?: "😌"

private fun moodColor(mood: String): Color = when (mood) {
    "开心", "兴奋" -> XColor.Wheat
    "平静" -> XColor.Pine
    "疲惫" -> XColor.Info
    "emo" -> XColor.Berry
    "烦" -> XColor.Danger
    else -> XColor.Pine
}
