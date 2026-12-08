@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class
)
package com.xiaoman.campus.ui.schedule

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.DateUtils
import com.xiaoman.campus.data.ScheduleRepository
import com.xiaoman.campus.data.db.CourseEntity
import com.xiaoman.campus.data.db.ScheduleExceptionEntity
import com.xiaoman.campus.data.schedule.ParsedCourse
import com.xiaoman.campus.data.schedule.ScheduleParseResult
import com.xiaoman.campus.data.schedule.SectionTimes
import com.xiaoman.campus.ui.components.PageHeader
import com.xiaoman.campus.ui.components.PillSwitch
import com.xiaoman.campus.ui.components.Tag
import com.xiaoman.campus.ui.components.XiaomanCard
import com.xiaoman.campus.ui.theme.XColor
import com.xiaoman.campus.ui.util.SimpleVmFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.roundToInt

@Composable
fun ScheduleScreen(container: AppContainer, onBack: () -> Unit) {
    val vm: ScheduleViewModel = viewModel(factory = SimpleVmFactory { ScheduleViewModel(container) })
    val state by vm.state.collectAsStateWithLifecycle()
    val importState by vm.importState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showImport by remember { mutableStateOf(false) }
    var showWeekend by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<CourseEntity?>(null) }
    var prefill by remember { mutableStateOf(1 to 1) }
    var showCourseSheet by remember { mutableStateOf(false) }
    var showAdjustments by remember { mutableStateOf(false) }
    var moveRequest by remember { mutableStateOf<CourseMoveRequest?>(null) }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Rounded.ArrowBackIosNew, contentDescription = "返回", tint = XColor.Ink, modifier = Modifier.size(19.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text("课表", style = MaterialTheme.typography.headlineSmall, color = XColor.Ink)
                    Text(
                        "第 ${state.selectedWeek} 周 · 本周 ${state.courses.count { courseActive(it, state.selectedWeek) }} 门课 · 左右滑动切周",
                        style = MaterialTheme.typography.bodySmall,
                        color = XColor.InkSecondary
                    )
                }
                Surface(
                    onClick = { showAdjustments = true },
                    shape = RoundedCornerShape(12.dp),
                    color = XColor.WheatSoft
                ) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, tint = XColor.WheatDeep, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("调整", style = MaterialTheme.typography.labelMedium, color = XColor.WheatDeep)
                    }
                }
                Spacer(Modifier.width(6.dp))
                Surface(
                    onClick = { showImport = true },
                    shape = RoundedCornerShape(12.dp),
                    color = XColor.PineSoft
                ) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = null, tint = XColor.PineDeep, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("导入", style = MaterialTheme.typography.labelMedium, color = XColor.PineDeep)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            WeekStrip(state, onSelect = vm::selectWeek, onCurrent = vm::resetToCurrent)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val dates = DateUtils.weekDates(state.selectedWeek, state.settings.semesterStart)
                Text(
                    "${dates.first().monthValue}.${dates.first().dayOfMonth} - ${dates.last().monthValue}.${dates.last().dayOfMonth}",
                    style = MaterialTheme.typography.labelSmall,
                    color = XColor.InkTertiary,
                    modifier = Modifier.weight(1f)
                )
                if (!showWeekend && state.courses.any { it.dayOfWeek >= 6 && courseActive(it, state.selectedWeek) }) {
                    Text(
                        "周末有课",
                        style = MaterialTheme.typography.labelSmall,
                        color = XColor.WheatDeep,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
                Surface(
                    onClick = { showWeekend = !showWeekend },
                    shape = RoundedCornerShape(9.dp),
                    color = if (showWeekend) XColor.Pine else XColor.Surface,
                    border = BorderStroke(1.dp, if (showWeekend) XColor.Pine else XColor.Line)
                ) {
                    Text(
                        "周末",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (showWeekend) Color.White else XColor.InkSecondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp)
                .padding(bottom = 24.dp)
        ) {
            TodayScheduleCard(container = container, state = state)
            val specials = SectionTimes.specialPeriods
            if (specials.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    specials.forEach { period ->
                        val emoji = when (period.label) {
                            "早自习" -> "🌅"
                            "午休" -> "😴"
                            "晚自习" -> "🌙"
                            else -> "⏰"
                        }
                        Surface(shape = RoundedCornerShape(10.dp), color = XColor.WheatSoft) {
                            Row(Modifier.padding(horizontal = 9.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("$emoji ${period.label}", style = MaterialTheme.typography.labelSmall, color = XColor.WheatDeep)
                                Spacer(Modifier.width(4.dp))
                                Text("${period.start}-${period.end}", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Crossfade(targetState = state.selectedWeek, animationSpec = tween(150), label = "week") { week ->
                TimetableGrid(
                    container = container,
                    state = state,
                    week = week,
                    showWeekend = showWeekend,
                    onEmpty = { day, slot ->
                        prefill = day to slot
                        editing = null
                        showCourseSheet = true
                    },
                    onCourse = { course ->
                        editing = course
                        showCourseSheet = true
                    },
                    onMove = { course, sourceDay, targetDay, targetStart ->
                        val span = (course.endSlot - course.startSlot).coerceAtLeast(0)
                        val targetEnd = (targetStart + span).coerceAtMost(SectionTimes.sections.size)
                        val dates = DateUtils.weekDates(week, state.settings.semesterStart)
                        val sourceDate = dates.getOrNull(sourceDay - 1)
                        val targetDate = dates.getOrNull(targetDay - 1)
                        if (sourceDate != null && targetDate != null) {
                            moveRequest = CourseMoveRequest(
                                course = course,
                                sourceDay = sourceDay,
                                targetDay = targetDay,
                                targetStart = targetStart,
                                targetEnd = targetEnd,
                                sourceDate = sourceDate,
                                targetDate = targetDate
                            )
                        }
                    }
                )
            }
            if (state.courses.isEmpty()) {
                Spacer(Modifier.height(12.dp))
                XiaomanCard {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Text("📅", fontSize = 32.sp)
                        Spacer(Modifier.height(8.dp))
                        Text("课表还是空的", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                        Text(
                            "支持 WakeUp、星链课表、ICS 日历和教务系统导出，点右上角导入",
                            style = MaterialTheme.typography.bodySmall,
                            color = XColor.InkSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = { showImport = true },
                            colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine),
                            shape = RoundedCornerShape(14.dp)
                        ) { Text("导入课表") }
                    }
                }
            } else {
                Spacer(Modifier.height(10.dp))
                Text(
                    "点空白格加课，点课程可修改 · 长按课程可以拖到新的时间或星期",
                    style = MaterialTheme.typography.labelSmall,
                    color = XColor.InkTertiary,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
            }
        }
    }

    if (showImport) {
        ImportSheet(
            settingsStart = state.settings.semesterStart,
            settingsWeeks = state.settings.totalWeeks,
            importState = importState,
            onDismiss = { showImport = false; vm.clearImport() },
            onParse = { content, name, start -> vm.parse(content, name, start) },
            onImport = { result, replace, start, weeks ->
                vm.importParsed(result, replace, start, weeks) {
                    Toast.makeText(context, "课表导入成功", Toast.LENGTH_SHORT).show()
                    showImport = false
                }
            }
        )
    }
    if (showAdjustments) {
        AdjustmentSheet(
            exceptions = state.exceptions,
            courses = state.courses,
            onDismiss = { showAdjustments = false },
            onAdd = { vm.addException(it) },
            onDelete = { vm.deleteException(it) }
        )
    }
    if (showCourseSheet) {
        CourseEditorSheet(
            initial = editing,
            prefillDay = prefill.first,
            prefillSlot = prefill.second,
            totalWeeks = state.settings.totalWeeks,
            onDismiss = { showCourseSheet = false; editing = null },
            onSave = { course ->
                vm.saveCourse(course)
                showCourseSheet = false
                editing = null
            },
            onDelete = { course ->
                vm.deleteCourse(course)
                showCourseSheet = false
                editing = null
            }
        )
    }
    moveRequest?.let { req ->
        AlertDialog(
            onDismissRequest = { moveRequest = null },
            title = {
                Text(
                    "「${req.course.name}」挪到周${"一二三四五六日"[req.targetDay - 1]} 第${req.targetStart}-${req.targetEnd}节？",
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Text(
                    "这次拖动只改本周，还是以后每周都按新时间上课？\n只改本周会生成一条临时窜课记录，不会动原课表。",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.saveCourse(
                        req.course.copy(
                            dayOfWeek = req.targetDay,
                            startSlot = req.targetStart,
                            endSlot = req.targetEnd
                        )
                    )
                    Toast.makeText(context, "以后每周都按新时间上课", Toast.LENGTH_SHORT).show()
                    moveRequest = null
                }) { Text("以后每周") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(onClick = {
                        if (req.targetDay == req.sourceDay) {
                            vm.addException(
                                ScheduleExceptionEntity(
                                    date = req.sourceDate.toString(),
                                    type = "MOVE",
                                    sourceCourseId = req.course.id,
                                    name = req.course.name,
                                    teacher = req.course.teacher,
                                    location = req.course.location,
                                    startSlot = req.targetStart,
                                    endSlot = req.targetEnd,
                                    note = "拖动调课"
                                )
                            )
                        } else {
                            vm.addException(
                                ScheduleExceptionEntity(
                                    date = req.sourceDate.toString(),
                                    type = "CANCEL",
                                    sourceCourseId = req.course.id,
                                    name = req.course.name,
                                    note = "拖动调课"
                                )
                            )
                            vm.addException(
                                ScheduleExceptionEntity(
                                    date = req.targetDate.toString(),
                                    type = "ADD",
                                    name = req.course.name,
                                    teacher = req.course.teacher,
                                    location = req.course.location,
                                    startSlot = req.targetStart,
                                    endSlot = req.targetEnd,
                                    note = "拖动调课"
                                )
                            )
                        }
                        Toast.makeText(context, "只改了本周这一次", Toast.LENGTH_SHORT).show()
                        moveRequest = null
                    }) { Text("只改这一周") }
                    TextButton(onClick = { moveRequest = null }) { Text("取消") }
                }
            }
        )
    }
}

private data class CourseMoveRequest(
    val course: CourseEntity,
    val sourceDay: Int,
    val targetDay: Int,
    val targetStart: Int,
    val targetEnd: Int,
    val sourceDate: LocalDate,
    val targetDate: LocalDate
)

@Composable
private fun TodayScheduleCard(container: AppContainer, state: ScheduleUiState) {
    val today = LocalDate.now()
    val courses = container.scheduleRepository.effectiveCoursesForDate(
        today, state.courses, state.exceptions, state.settings.semesterStart, state.settings.totalWeeks
    )
    val todayExceptions = state.exceptions.filter { it.date == today.toString() }
    XiaomanCard(padding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("今日安排", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
            Spacer(Modifier.width(6.dp))
            Text(DateUtils.cnDate(today), style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
            Spacer(Modifier.weight(1f))
            if (todayExceptions.isNotEmpty()) {
                Tag("有调整", XColor.WheatSoft, XColor.WheatDeep)
            }
        }
        Spacer(Modifier.height(5.dp))
        if (courses.isEmpty()) {
            Text(
                if (todayExceptions.any { it.type == "DAY_MAP" && it.mappedDayOfWeek == 0 }) "今天放假，没有课"
                else "今天没有课",
                style = MaterialTheme.typography.bodySmall,
                color = XColor.InkSecondary
            )
        } else {
            courses.take(4).forEach { course ->
                val start = SectionTimes.sections.getOrNull(course.startSlot - 1)?.start.orEmpty()
                val end = SectionTimes.sections.getOrNull(course.endSlot - 1)?.end.orEmpty()
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "$start-$end",
                        style = MaterialTheme.typography.labelSmall,
                        color = XColor.InkTertiary,
                        modifier = Modifier.width(82.dp)
                    )
                    Column(Modifier.weight(1f)) {
                        Text(course.name, style = MaterialTheme.typography.bodyMedium, color = XColor.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            buildString {
                                if (course.location.isNotBlank()) append(course.location)
                                if (course.teacher.isNotBlank()) {
                                    if (isNotEmpty()) append(" · ")
                                    append(course.teacher)
                                }
                            }.ifBlank { "第${course.startSlot}-${course.endSlot}节" },
                            style = MaterialTheme.typography.labelSmall,
                            color = XColor.InkTertiary
                        )
                    }
                }
            }
            if (courses.size > 4) {
                Text("还有 ${courses.size - 4} 门课", style = MaterialTheme.typography.labelSmall, color = XColor.Pine, modifier = Modifier.padding(top = 3.dp))
            }
        }
    }
}

@Composable
private fun AdjustmentSheet(
    exceptions: List<ScheduleExceptionEntity>,
    courses: List<CourseEntity>,
    onDismiss: () -> Unit,
    onAdd: (ScheduleExceptionEntity) -> Unit,
    onDelete: (ScheduleExceptionEntity) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var kind by remember { mutableStateOf("DAY_MAP") }
    var sourceDate by remember { mutableStateOf(LocalDate.now().toString()) }
    var targetDate by remember { mutableStateOf(LocalDate.now().plusDays(1).toString()) }
    var mappedWeekday by remember { mutableStateOf(1) }
    var courseName by remember { mutableStateOf("") }
    var teacher by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var startSlot by remember { mutableStateOf(1) }
    var endSlot by remember { mutableStateOf(2) }
    var note by remember { mutableStateOf("") }
    var datePickerFor by remember { mutableStateOf<String?>(null) }

    val courseNames = remember(courses) { courses.map { it.name }.distinct().take(12) }

    fun build(exceptionKind: String, date: String, name: String, start: Int, end: Int): ScheduleExceptionEntity =
        ScheduleExceptionEntity(
            date = date,
            type = exceptionKind,
            name = name,
            teacher = teacher,
            location = location,
            mappedDayOfWeek = if (kind == "DAY_OFF") 0 else mappedWeekday,
            startSlot = start,
            endSlot = end,
            note = note
        )

    fun add() {
        when (kind) {
            "DAY_MAP", "DAY_OFF" -> {
                if (courseName.isNotBlank() && kind == "DAY_MAP") { /* 补课不需要课程名 */ }
                onAdd(
                    ScheduleExceptionEntity(
                        date = sourceDate,
                        type = "DAY_MAP",
                        mappedDayOfWeek = if (kind == "DAY_OFF") 0 else mappedWeekday,
                        note = note.ifBlank { if (kind == "DAY_OFF") "调休放假" else "调休补课" }
                    )
                )
            }
            "CANCEL" -> onAdd(build("CANCEL", sourceDate, courseName, 0, 0).copy(note = note.ifBlank { "停课" }))
            "MOVE" -> onAdd(build("MOVE", sourceDate, courseName, startSlot, endSlot))
            "ADD" -> if (courseName.isNotBlank()) onAdd(build("ADD", sourceDate, courseName, startSlot, endSlot))
            "SWAP_DATE" -> {
                if (courseName.isNotBlank()) {
                    val base = courses.firstOrNull { it.name.contains(courseName) || courseName.contains(it.name) }
                    val finalTeacher = teacher.ifBlank { base?.teacher.orEmpty() }
                    val finalLocation = location.ifBlank { base?.location.orEmpty() }
                    onAdd(
                        ScheduleExceptionEntity(
                            date = sourceDate, type = "CANCEL", name = courseName,
                            note = "换天到 $targetDate"
                        )
                    )
                    onAdd(
                        ScheduleExceptionEntity(
                            date = targetDate, type = "ADD", name = courseName,
                            teacher = finalTeacher, location = finalLocation,
                            startSlot = startSlot, endSlot = endSlot,
                            note = note.ifBlank { "换天补课" }
                        )
                    )
                }
            }
        }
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
            Text("调休 / 窜课", style = MaterialTheme.typography.headlineSmall, color = XColor.Ink)
            Text("临时调整当天实际要上的课，周网格仍保留原课表", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    "DAY_MAP" to "调休补课",
                    "DAY_OFF" to "放假",
                    "CANCEL" to "停课",
                    "MOVE" to "窜课",
                    "SWAP_DATE" to "换天",
                    "ADD" to "加课"
                ).forEach { (value, label) ->
                    val active = kind == value
                    Surface(
                        onClick = { kind = value },
                        shape = RoundedCornerShape(9.dp),
                        color = if (active) XColor.Pine else XColor.Surface,
                        border = BorderStroke(1.dp, if (active) XColor.Pine else XColor.Line)
                    ) {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) Color.White else XColor.InkSecondary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DateField("日期", sourceDate, Modifier.weight(1f)) { datePickerFor = "source" }
                if (kind == "SWAP_DATE") {
                    DateField("换到", targetDate, Modifier.weight(1f)) { datePickerFor = "target" }
                }
            }
            when (kind) {
                "DAY_MAP" -> {
                    Spacer(Modifier.height(8.dp))
                    Text("那天按周几的课表上课", style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary)
                    Spacer(Modifier.height(5.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        (1..7).forEach { day ->
                            val active = mappedWeekday == day
                            Surface(
                                onClick = { mappedWeekday = day },
                                shape = RoundedCornerShape(9.dp),
                                color = if (active) XColor.Pine else XColor.Surface,
                                border = BorderStroke(1.dp, if (active) XColor.Pine else XColor.Line)
                            ) {
                                Text(ScheduleRepository.dayLabel(day), style = MaterialTheme.typography.labelSmall, color = if (active) Color.White else XColor.InkSecondary, modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp))
                            }
                        }
                    }
                }
                "CANCEL" -> {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = courseName, onValueChange = { courseName = it }, label = { Text("停哪门课（留空=全部）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                "MOVE", "SWAP_DATE", "ADD" -> {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = courseName, onValueChange = { courseName = it }, label = { Text(if (kind == "ADD") "临时课程名" else "哪门课") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (courseNames.isNotEmpty()) {
                        Spacer(Modifier.height(5.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            courseNames.take(6).forEach { name ->
                                Surface(onClick = { courseName = name }, shape = RoundedCornerShape(8.dp), color = XColor.PineSoft) {
                                    Text(name, style = MaterialTheme.typography.labelSmall, color = XColor.PineDeep, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = startSlot.toString(), onValueChange = { v -> v.toIntOrNull()?.let { n -> val max = SectionTimes.sections.size.coerceAtLeast(1); startSlot = n.coerceIn(1, max); if (endSlot < startSlot) endSlot = startSlot } }, label = { Text("开始节") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = endSlot.toString(), onValueChange = { v -> v.toIntOrNull()?.let { n -> endSlot = n.coerceIn(startSlot, SectionTimes.sections.size.coerceAtLeast(1)) } }, label = { Text("结束节") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("教室") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = teacher, onValueChange = { teacher = it }, label = { Text("老师") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("备注") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { add(); note = ""; courseName = "" },
                colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) { Text("添加调整") }
            if (exceptions.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Text("已有调整", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                Spacer(Modifier.height(5.dp))
                exceptions.sortedByDescending { it.date }.take(20).forEach { ex ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(exceptionLabel(ex), style = MaterialTheme.typography.bodyMedium, color = XColor.Ink)
                            Text(
                                ex.date + if (ex.note.isNotBlank()) " · ${ex.note}" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = XColor.InkTertiary
                            )
                        }
                        IconButton(onClick = { onDelete(ex) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除调整", tint = XColor.InkTertiary, modifier = Modifier.size(17.dp))
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(XColor.Line.copy(alpha = 0.6f)))
                }
            }
        }
    }

    datePickerFor?.let { target ->
        val initial = runCatching { LocalDate.parse(if (target == "source") sourceDate else targetDate) }.getOrNull()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initial?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { datePickerFor = null },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        val d = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()
                        if (target == "source") sourceDate = d else targetDate = d
                    }
                    datePickerFor = null
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { datePickerFor = null }) { Text("取消") } }
        ) { DatePicker(state = pickerState, showModeToggle = false) }
    }
}

@Composable
private fun DateField(label: String, value: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(10.dp), color = XColor.Surface, border = BorderStroke(1.dp, XColor.Line), modifier = modifier) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
            Text(value, style = MaterialTheme.typography.labelMedium, color = XColor.Ink)
        }
    }
}

private fun exceptionLabel(ex: ScheduleExceptionEntity): String = when (ex.type) {
    "DAY_MAP" -> if (ex.mappedDayOfWeek == 0) "调休放假" else "调休：按${ScheduleRepository.dayLabel(ex.mappedDayOfWeek)}课表"
    "CANCEL" -> if (ex.name.isBlank()) "停课（全部）" else "停课：${ex.name}"
    "MOVE" -> "窜课：${ex.name} → 第${ex.startSlot}-${ex.endSlot}节"
    "ADD" -> "加课：${ex.name} 第${ex.startSlot}-${ex.endSlot}节"
    else -> ex.type
}

@Composable
private fun WeekStrip(state: ScheduleUiState, onSelect: (Int) -> Unit, onCurrent: () -> Unit) {
    val total = state.settings.totalWeeks.coerceAtLeast(1)
    val week = state.selectedWeek.coerceIn(1, total)
    val isCurrent = week == state.currentWeek
    val density = LocalDensity.current
    val threshold = with(density) { 48.dp.toPx() }
    Row(
        Modifier
            .fillMaxWidth()
            .pointerInput(week, total) {
                // 手势累计值放在 pointerInput 内，拖动过程中不触发重组，滑动更跟手。
                var drag = 0f
                detectHorizontalDragGestures(
                    onDragStart = { drag = 0f },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        drag += amount
                    },
                    onDragEnd = {
                        if (drag > threshold && week > 1) onSelect(week - 1)
                        else if (drag < -threshold && week < total) onSelect(week + 1)
                        drag = 0f
                    },
                    onDragCancel = { drag = 0f }
                )
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            onClick = { onSelect(week - 1) },
            enabled = week > 1,
            shape = RoundedCornerShape(10.dp),
            color = XColor.Surface,
            border = BorderStroke(1.dp, XColor.Line)
        ) {
            Text(
                "上一周",
                style = MaterialTheme.typography.labelMedium,
                color = if (week > 1) XColor.InkSecondary else XColor.InkTertiary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
            )
        }
        Column(
            Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("第 $week 周", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
            Text(
                if (isCurrent) "本周" else "回到本周",
                style = MaterialTheme.typography.labelSmall,
                color = if (isCurrent) XColor.Pine else XColor.WheatDeep,
                modifier = if (isCurrent) Modifier else Modifier.clickable { onCurrent() }
            )
        }
        Surface(
            onClick = { onSelect(week + 1) },
            enabled = week < total,
            shape = RoundedCornerShape(10.dp),
            color = XColor.Surface,
            border = BorderStroke(1.dp, XColor.Line)
        ) {
            Text(
                "下一周",
                style = MaterialTheme.typography.labelMedium,
                color = if (week < total) XColor.InkSecondary else XColor.InkTertiary,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun TimetableGrid(
    container: AppContainer,
    state: ScheduleUiState,
    week: Int,
    showWeekend: Boolean,
    onEmpty: (Int, Int) -> Unit,
    onCourse: (CourseEntity) -> Unit,
    onMove: (CourseEntity, Int, Int, Int) -> Unit
) {
    val days = if (showWeekend) 7 else 5
    val slots = SectionTimes.sections
    val slotCount = slots.size
    val cellHeight = 54.dp
    val density = LocalDensity.current
    val cellHeightPx = with(density) { cellHeight.toPx() }
    var draggingId by remember { mutableStateOf<Long?>(null) }
    var draggingDay by remember { mutableStateOf<Int?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var lastDragAt by remember { mutableStateOf(0L) }
    val weekDates = DateUtils.weekDates(week, state.settings.semesterStart)
    XiaomanCard(padding = PaddingValues(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.width(30.dp))
            for (day in 1..days) {
                val date = weekDates.getOrNull(day - 1)
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "周${"一二三四五六日"[day - 1]}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (day == LocalDate.now().dayOfWeek.value) XColor.Pine else XColor.InkSecondary,
                        fontWeight = if (day == LocalDate.now().dayOfWeek.value) FontWeight.SemiBold else FontWeight.Normal
                    )
                    if (date != null) {
                        Text(
                            "${date.monthValue}/${date.dayOfMonth}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                            color = XColor.InkTertiary
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
        val dayWidthPx = with(density) { ((maxWidth - 30.dp) / days.toFloat()).toPx() }
        Row {
            Column(Modifier.width(30.dp)) {
                repeat(slotCount) { i ->
                    val section = slots.getOrNull(i) ?: return@repeat
                    Column(
                        Modifier.height(cellHeight).fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("${i + 1}", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = XColor.InkSecondary)
                        Text(section.start, style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp), color = XColor.InkTertiary)
                    }
                }
            }
            for (day in 1..days) {
                val date = weekDates.getOrNull(day - 1)
                val dayCourses = if (date != null) {
                    container.scheduleRepository.effectiveCoursesForDate(
                        date, state.courses, state.exceptions,
                        state.settings.semesterStart, state.settings.totalWeeks
                    )
                } else emptyList()
                Box(
                    Modifier
                        .weight(1f)
                        .zIndex(if (draggingDay == day) 3f else 0f)
                        .height(cellHeight * slotCount)
                        .background(
                            if (day == LocalDate.now().dayOfWeek.value && week == state.currentWeek)
                                XColor.PineSoft.copy(alpha = 0.35f) else Color.Transparent
                        )
                ) {
                    Column {
                        repeat(slotCount) { i ->
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(cellHeight)
                                    .border(0.5.dp, XColor.Line.copy(alpha = 0.55f))
                                    .clickable { onEmpty(day, i + 1) }
                            )
                        }
                    }
                    dayCourses.forEach { course ->
                        val height = cellHeight * (course.endSlot - course.startSlot + 1) - 3.dp
                        val color = XColor.courseColors[(course.color - 1).coerceIn(0, XColor.courseColors.size - 1)]
                        val isDragging = draggingId == course.id
                        Box(
                            Modifier
                                .offset(y = cellHeight * (course.startSlot - 1) + 1.5.dp)
                                .zIndex(if (isDragging) 4f else 0f)
                                .offset {
                                    if (isDragging) {
                                        IntOffset(dragOffset.x.roundToInt(), dragOffset.y.roundToInt())
                                    } else {
                                        IntOffset.Zero
                                    }
                                }
                                .fillMaxWidth()
                                .height(height)
                                .padding(horizontal = 1.5.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(color.copy(alpha = 0.18f))
                                .border(1.dp, color.copy(alpha = 0.42f), RoundedCornerShape(8.dp))
                                .pointerInput(course.id, day, days, dayWidthPx, cellHeightPx) {
                                    if (course.id <= 0) return@pointerInput
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            draggingId = course.id
                                            draggingDay = day
                                            dragOffset = Offset.Zero
                                            lastDragAt = System.currentTimeMillis()
                                        },
                                        onDrag = { change, amount ->
                                            change.consume()
                                            dragOffset += amount
                                        },
                                        onDragEnd = {
                                            val dayDelta = (dragOffset.x / dayWidthPx).roundToInt()
                                            val slotDelta = (dragOffset.y / cellHeightPx).roundToInt()
                                            val span = (course.endSlot - course.startSlot).coerceAtLeast(0)
                                            val targetDay = (day + dayDelta).coerceIn(1, days)
                                            val targetStart = (course.startSlot + slotDelta)
                                                .coerceIn(1, (slotCount - span).coerceAtLeast(1))
                                            draggingId = null
                                            draggingDay = null
                                            dragOffset = Offset.Zero
                                            lastDragAt = System.currentTimeMillis()
                                            if (targetDay != day || targetStart != course.startSlot) {
                                                onMove(course, day, targetDay, targetStart)
                                            }
                                        },
                                        onDragCancel = {
                                            draggingId = null
                                            draggingDay = null
                                            dragOffset = Offset.Zero
                                            lastDragAt = System.currentTimeMillis()
                                        }
                                    )
                                }
                                .clickable {
                                    if (course.id > 0 && System.currentTimeMillis() - lastDragAt > 500L) {
                                        onCourse(course)
                                    }
                                }
                                .padding(horizontal = 3.dp, vertical = 3.dp)
                        ) {
                            Column {
                                Text(
                                    course.name,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, lineHeight = 11.sp),
                                    color = XColor.Ink,
                                    maxLines = if (course.endSlot - course.startSlot >= 1) 3 else 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (course.endSlot - course.startSlot >= 1 && course.location.isNotBlank()) {
                                    Text(
                                        course.location,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, lineHeight = 9.5.sp),
                                        color = XColor.InkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

private fun courseActive(course: CourseEntity, week: Int): Boolean {
    if (week !in course.startWeek..course.endWeek) return false
    return when (course.weekType) {
        "ODD" -> week % 2 == 1
        "EVEN" -> week % 2 == 0
        else -> true
    }
}

@Composable
private fun CourseEditorSheet(
    initial: CourseEntity?,
    prefillDay: Int,
    prefillSlot: Int,
    totalWeeks: Int,
    onDismiss: () -> Unit,
    onSave: (CourseEntity) -> Unit,
    onDelete: (CourseEntity) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var teacher by remember { mutableStateOf(initial?.teacher ?: "") }
    var location by remember { mutableStateOf(initial?.location ?: "") }
    var day by remember { mutableStateOf(initial?.dayOfWeek ?: prefillDay) }
    val slotMax = SectionTimes.sections.size.coerceAtLeast(1)
    var startSlot by remember { mutableStateOf(initial?.startSlot ?: prefillSlot) }
    var endSlot by remember { mutableStateOf(initial?.endSlot ?: (prefillSlot + 1).coerceAtMost(slotMax)) }
    var startWeek by remember { mutableStateOf(initial?.startWeek ?: 1) }
    var endWeek by remember { mutableStateOf(initial?.endWeek ?: totalWeeks) }
    var weekType by remember { mutableStateOf(initial?.weekType ?: "ALL") }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var confirmDelete by remember { mutableStateOf(false) }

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
            Text(if (initial == null) "添加课程" else "编辑课程", style = MaterialTheme.typography.headlineSmall, color = XColor.Ink)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("课程名") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = teacher, onValueChange = { teacher = it }, label = { Text("老师") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("地点") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Text("星期", style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary)
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                (1..7).forEach { d ->
                    ChoiceChip("周${"一二三四五六日"[d - 1]}", day == d) { day = d }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text("节次", style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = startSlot.toString(),
                    onValueChange = {
                        it.toIntOrNull()?.let { v -> startSlot = v.coerceIn(1, slotMax); if (endSlot < startSlot) endSlot = startSlot }
                    },
                    label = { Text("开始节") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = endSlot.toString(),
                    onValueChange = { it.toIntOrNull()?.let { v -> endSlot = v.coerceIn(startSlot, slotMax) } },
                    label = { Text("结束节") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                SectionTimes.timeRange(startSlot, endSlot),
                style = MaterialTheme.typography.labelSmall,
                color = XColor.InkTertiary,
                modifier = Modifier.padding(top = 3.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text("周次", style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = startWeek.toString(),
                    onValueChange = { it.toIntOrNull()?.let { v -> startWeek = v.coerceIn(1, 30); if (endWeek < startWeek) endWeek = startWeek } },
                    label = { Text("起始周") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = endWeek.toString(),
                    onValueChange = { it.toIntOrNull()?.let { v -> endWeek = v.coerceIn(startWeek, 30) } },
                    label = { Text("结束周") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ChoiceChip("每周", weekType == "ALL") { weekType = "ALL" }
                ChoiceChip("单周", weekType == "ODD") { weekType = "ODD" }
                ChoiceChip("双周", weekType == "EVEN") { weekType = "EVEN" }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("备注") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    if (name.isBlank()) return@Button
                    onSave(
                        CourseEntity(
                            id = initial?.id ?: 0L,
                            name = name.trim(),
                            teacher = teacher.trim(),
                            location = location.trim(),
                            dayOfWeek = day,
                            startSlot = startSlot,
                            endSlot = endSlot,
                            startWeek = startWeek,
                            endWeek = endWeek,
                            weekType = weekType,
                            color = initial?.color ?: 0,
                            note = note
                        )
                    )
                },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text("保存课程") }
            if (initial != null) {
                TextButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = XColor.Danger, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("删除这门课", color = XColor.Danger)
                }
            }
        }
    }
    if (confirmDelete && initial != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("删除这门课？") },
            text = { Text("只会删掉课表里的这一门，不影响别的。") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete(initial) }) { Text("删除", color = XColor.Danger) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("算了") } }
        )
    }
}

@Composable
private fun ChoiceChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) XColor.Pine else XColor.Surface,
        border = BorderStroke(1.dp, if (selected) XColor.Pine else XColor.Line)
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) Color.White else XColor.InkSecondary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun CourseFixDialog(
    initial: ParsedCourse,
    onDismiss: () -> Unit,
    onSave: (ParsedCourse) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial.name) }
    var teacher by remember(initial) { mutableStateOf(initial.teacher) }
    var location by remember(initial) { mutableStateOf(initial.location) }
    var day by remember(initial) { mutableStateOf(initial.dayOfWeek) }
    var start by remember(initial) { mutableStateOf(initial.startSlot.toString()) }
    var end by remember(initial) { mutableStateOf(initial.endSlot.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("核对这门课") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("课程名") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = teacher, onValueChange = { teacher = it }, label = { Text("老师") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("教室") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("星期", style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    (1..7).forEach { d ->
                        Surface(
                            onClick = { day = d },
                            shape = RoundedCornerShape(9.dp),
                            color = if (day == d) XColor.Pine else XColor.Surface,
                            border = BorderStroke(1.dp, if (day == d) XColor.Pine else XColor.Line)
                        ) {
                            Text(
                                "周${"一二三四五六日"[d - 1]}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (day == d) Color.White else XColor.InkSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = start,
                        onValueChange = { start = it.filter(Char::isDigit).take(2) },
                        label = { Text("开始节") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = end,
                        onValueChange = { end = it.filter(Char::isDigit).take(2) },
                        label = { Text("结束节") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val maxSlot = SectionTimes.sections.size.coerceAtLeast(1)
                val s = start.toIntOrNull()?.coerceIn(1, maxSlot) ?: initial.startSlot
                val e = end.toIntOrNull()?.coerceIn(s, maxSlot) ?: initial.endSlot.coerceAtLeast(s)
                onSave(initial.copy(name = name.trim(), teacher = teacher.trim(), location = location.trim(), dayOfWeek = day, startSlot = s, endSlot = e))
            }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun ImportSheet(
    settingsStart: String,
    settingsWeeks: Int,
    importState: ImportUiState,
    onDismiss: () -> Unit,
    onParse: (String, String, String) -> Unit,
    onImport: (ScheduleParseResult, Boolean, String, Int) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var semesterStart by remember { mutableStateOf(settingsStart) }
    var totalWeeks by remember { mutableStateOf(settingsWeeks.toString()) }
    var pasteText by remember { mutableStateOf("") }
    var replace by remember { mutableStateOf(true) }
    var showDatePicker by remember { mutableStateOf(false) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val content = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
            }
            if (content.isNullOrBlank()) {
                Toast.makeText(context, "文件读取失败", Toast.LENGTH_SHORT).show()
            } else {
                val name = uri.lastPathSegment ?: "import.ics"
                onParse(content, name, semesterStart)
            }
        }
    }

    val eduLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val html = result.data?.getStringExtra("html")
            if (html.isNullOrBlank()) {
                Toast.makeText(context, "这次没读到页面内容", Toast.LENGTH_SHORT).show()
            } else {
                onParse(html, "edu.html", semesterStart)
            }
        }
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
                    Text("导入课表", style = MaterialTheme.typography.headlineSmall, color = XColor.Ink)
                    Text("WakeUp / 星链课表 / ICS / 教务系统", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "关闭", tint = XColor.InkSecondary)
                }
            }
            Spacer(Modifier.height(8.dp))
            XiaomanCard(padding = PaddingValues(14.dp), background = XColor.PineSoft.copy(alpha = 0.4f), borderColor = Color.Transparent) {
                Text("· 直接登录教务系统，小满会读取当前页面并自动识别课程、教室、老师、时间", style = MaterialTheme.typography.bodySmall, color = XColor.Ink)
                Text("· 也支持 WakeUp、星链课表导出的 ICS，或把课表网页/文字粘贴进来", style = MaterialTheme.typography.bodySmall, color = XColor.Ink)
                Text("· 支持 JSON 课表，小满会自动识别格式", style = MaterialTheme.typography.bodySmall, color = XColor.Ink)
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { eduLauncher.launch(Intent(context, EduWebActivity::class.java)) },
                colors = ButtonDefaults.buttonColors(containerColor = XColor.PineDeep),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("登录教务系统，自动读取课表")
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("开学第一周", style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary)
                    Surface(
                        onClick = { showDatePicker = true },
                        shape = RoundedCornerShape(10.dp),
                        color = XColor.Surface,
                        border = BorderStroke(1.dp, XColor.Line)
                    ) {
                        Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = XColor.Pine, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(semesterStart.ifBlank { "未设置" }, style = MaterialTheme.typography.labelMedium, color = XColor.Ink)
                        }
                    }
                }
                OutlinedTextField(
                    value = totalWeeks,
                    onValueChange = { totalWeeks = it.filter { c -> c.isDigit() }.take(2) },
                    label = { Text("总周数") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.width(100.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { filePicker.launch(arrayOf("*/*")) },
                    colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("选择文件")
                }
                Button(
                    onClick = {
                        if (pasteText.isNotBlank()) onParse(pasteText, "paste.txt", semesterStart)
                    },
                    enabled = pasteText.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = XColor.Wheat, disabledContainerColor = XColor.Track),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) { Text("解析粘贴内容") }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = pasteText,
                onValueChange = { pasteText = it },
                label = { Text("粘贴课表文字 / 教务系统内容（可留空）") },
                minLines = 5,
                modifier = Modifier.fillMaxWidth()
            )
            if (importState.loading) {
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(Modifier.fillMaxWidth(), color = XColor.Pine, trackColor = XColor.Track)
                Spacer(Modifier.height(6.dp))
                Text("正在识别课表…", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
            }
            importState.error?.let { error ->
                Spacer(Modifier.height(10.dp))
                Text(error, style = MaterialTheme.typography.bodySmall, color = XColor.Danger)
            }
            val result = importState.result
            if (result != null) {
                var editedCourses by remember(result) { mutableStateOf(result.courses) }
                var editingIndex by remember { mutableStateOf(-1) }
                var editingCourse by remember { mutableStateOf<ParsedCourse?>(null) }
                val missing = editedCourses.count { it.teacher.isBlank() || it.location.isBlank() }
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "识别到 ${editedCourses.size} 门课",
                        style = MaterialTheme.typography.titleMedium,
                        color = XColor.Ink,
                        modifier = Modifier.weight(1f)
                    )
                    Tag(result.format, XColor.PineSoft, XColor.PineDeep)
                }
                result.warnings.forEach {
                    Text("· $it", style = MaterialTheme.typography.labelSmall, color = XColor.WheatDeep, modifier = Modifier.padding(top = 3.dp))
                }
                Text(
                    if (missing > 0) "请核对一遍：有 $missing 门课缺老师或教室，点课程就能改"
                    else "请核对一下每门课的老师、教室和节次，点课程可直接改",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (missing > 0) XColor.WheatDeep else XColor.InkSecondary,
                    modifier = Modifier.padding(top = 5.dp)
                )
                Spacer(Modifier.height(6.dp))
                if (editedCourses.isNotEmpty()) {
                    Column(
                        Modifier
                            .heightIn(max = 250.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(XColor.Surface)
                            .padding(10.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        editedCourses.forEachIndexed { index, c ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                                    .clickable { editingIndex = index; editingCourse = c }
                                    .padding(vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "周${"一二三四五六日"[c.dayOfWeek - 1]} ${c.startSlot}-${c.endSlot}节",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = XColor.InkTertiary,
                                    modifier = Modifier.width(86.dp)
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(c.name, style = MaterialTheme.typography.bodySmall, color = XColor.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        listOf(
                                            c.teacher.ifBlank { "老师待核对" },
                                            c.location.ifBlank { "教室待核对" },
                                            "${c.startWeek}-${c.endWeek}周"
                                        ).joinToString(" · "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (c.teacher.isBlank() || c.location.isBlank()) XColor.WheatDeep else XColor.InkTertiary
                                    )
                                }
                                Icon(Icons.Rounded.Edit, contentDescription = "修改", tint = XColor.InkTertiary, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                    if (editingCourse != null && editingIndex in editedCourses.indices) {
                        CourseFixDialog(
                            initial = editingCourse!!,
                            onDismiss = { editingCourse = null; editingIndex = -1 },
                            onSave = { fixed ->
                                editedCourses = editedCourses.toMutableList().also { it[editingIndex] = fixed }
                                editingCourse = null
                                editingIndex = -1
                            }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("替换现有课表", style = MaterialTheme.typography.bodyMedium, color = XColor.Ink, modifier = Modifier.weight(1f))
                        PillSwitch(replace) { replace = it }
                    }
                    Button(
                        onClick = {
                            onImport(result.copy(courses = editedCourses), replace, semesterStart, totalWeeks.toIntOrNull() ?: settingsWeeks)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) { Text("导入这 ${editedCourses.size} 门课") }
                }
            }
        }
    }
    if (showDatePicker) {
        val millis = runCatching {
            LocalDate.parse(semesterStart).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }.getOrNull()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = millis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        semesterStart = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()
                    }
                    showDatePicker = false
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("取消") } }
        ) { DatePicker(state = pickerState, showModeToggle = false) }
    }
}
