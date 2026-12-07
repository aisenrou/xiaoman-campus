@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class
)
package com.xiaoman.campus.ui.focus

import android.content.Intent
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import com.xiaoman.campus.data.db.PomodoroSessionEntity
import com.xiaoman.campus.data.pomodoro.PomodoroMode
import com.xiaoman.campus.data.pomodoro.PomodoroPhase
import com.xiaoman.campus.data.pomodoro.PomodoroState
import com.xiaoman.campus.data.schedule.SectionTimes
import com.xiaoman.campus.data.weather.WeatherInfo
import com.xiaoman.campus.ui.components.PageHeader
import com.xiaoman.campus.ui.components.RingProgress
import com.xiaoman.campus.ui.components.SectionTitle
import com.xiaoman.campus.ui.components.SegmentedTabs
import com.xiaoman.campus.ui.components.Tag
import com.xiaoman.campus.ui.components.XiaomanCard
import com.xiaoman.campus.ui.theme.XColor
import com.xiaoman.campus.ui.util.SimpleVmFactory
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val focusTypes = listOf(
    Triple("学习", "📚", XColor.Pine),
    Triple("游戏", "🎮", XColor.Berry),
    Triple("阅读", "📖", XColor.Info),
    Triple("写作", "✍️", XColor.WheatDeep),
    Triple("运动", "🏃", XColor.Danger),
    Triple("其他", "✨", XColor.InkSecondary)
)

@Composable
fun PomodoroScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenWeather: () -> Unit
) {
    val vm: PomodoroViewModel = viewModel(factory = SimpleVmFactory { PomodoroViewModel(container) })
    val timer by vm.timer.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val todayStats by vm.todayStats.collectAsStateWithLifecycle()
    val weekStats by vm.weekStats.collectAsStateWithLifecycle()
    val todaySessions by vm.todaySessions.collectAsStateWithLifecycle()
    val allSessions by vm.allSessions.collectAsStateWithLifecycle()
    val weatherState by vm.weather.collectAsStateWithLifecycle()
    val schedule by vm.schedule.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var tab by remember { mutableStateOf("番茄钟") }
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    var endConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        vm.refreshWeather()
        while (true) {
            delay(1000)
            now = LocalDateTime.now()
        }
    }

    fun openFocus() {
        runCatching {
            context.startActivity(
                Intent(context, FocusActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            )
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            PageHeader(
                title = "专注",
                subtitle = "番茄钟 · 时间 · 专注记录",
                onBack = onBack
            )
            Spacer(Modifier.height(8.dp))
            SegmentedTabs(listOf("番茄钟", "时间", "记录"), tab, { tab = it }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
        }
        when (tab) {
            "时间" -> TimeTab(
                now = now,
                weather = weatherState.data,
                weatherLoading = weatherState.loading,
                nextCourse = vm.nextCourse(),
                todayCourses = schedule.todayCourses,
                week = DateUtils.currentWeek(schedule.settings.semesterStart, schedule.settings.totalWeeks),
                timer = timer,
                onOpenWeather = onOpenWeather,
                onOpenFocus = { openFocus() }
            )
            "记录" -> RecordsTab(
                todayMinutes = todayStats.focusMinutes,
                weekMinutes = weekStats.focusMinutes,
                todayCount = todayStats.sessions,
                weekCount = weekStats.sessions,
                completed = weekStats.completed,
                byCategory = weekStats.byCategory,
                sessions = allSessions,
                onDelete = vm::deleteSession
            )
            else -> FocusTab(
                timer = timer,
                defaultFocus = settings.pomodoroFocusMinutes,
                defaultBreak = settings.pomodoroBreakMinutes,
                todayMinutes = todayStats.focusMinutes,
                todayCount = todayStats.sessions,
                todayCompleted = todayStats.completed,
                onStart = { focus, rest, type, name, mode ->
                    if (vm.start(focus, rest, type, name, mode)) {
                        openFocus()
                    } else {
                        Toast.makeText(context, "已经在专注中啦", Toast.LENGTH_SHORT).show()
                    }
                },
                onPause = vm::pause,
                onResume = vm::resume,
                onGiveUp = { endConfirm = true },
                onSkipBreak = vm::skipBreak,
                onOpenFocus = { openFocus() }
            )
        }
    }

    if (endConfirm) {
        AlertDialog(
            onDismissRequest = { endConfirm = false },
            title = { Text("结束这次专注？") },
            text = { Text("提前结束会记为一次未完成的专注。") },
            confirmButton = {
                TextButton(onClick = {
                    endConfirm = false
                    vm.giveUp()
                    Toast.makeText(context, "这次专注已结束", Toast.LENGTH_SHORT).show()
                }) { Text("结束", color = XColor.Danger) }
            },
            dismissButton = { TextButton(onClick = { endConfirm = false }) { Text("继续专注") } }
        )
    }
}

@Composable
private fun FocusTab(
    timer: PomodoroState,
    defaultFocus: Int,
    defaultBreak: Int,
    todayMinutes: Int,
    todayCount: Int,
    todayCompleted: Int,
    onStart: (Int, Int, String, String, PomodoroMode) -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onGiveUp: () -> Unit,
    onSkipBreak: () -> Unit,
    onOpenFocus: () -> Unit
) {
    var category by remember { mutableStateOf("学习") }
    var task by remember { mutableStateOf("") }
    var focusText by remember { mutableStateOf(defaultFocus.toString()) }
    var breakText by remember { mutableStateOf(defaultBreak.toString()) }
    var mode by remember { mutableStateOf(PomodoroMode.STRICT) }

    fun start() {
        val focus = focusText.toIntOrNull()?.coerceIn(1, 180) ?: 25
        val rest = breakText.toIntOrNull()?.coerceIn(1, 60) ?: 5
        onStart(focus, rest, category, task.ifBlank { category }, mode)
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (timer.isRunning) {
            item { ActiveTimerCard(timer, onPause, onResume, onGiveUp, onSkipBreak, onOpenFocus) }
            item {
                TodayStatsStrip(todayMinutes, todayCount, todayCompleted)
            }
        } else {
            item {
                XiaomanCard {
                    Text("这段时间想做什么", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        focusTypes.forEach { (type, emoji, color) ->
                            val active = category == type
                            Surface(
                                onClick = { category = type },
                                shape = RoundedCornerShape(11.dp),
                                color = if (active) color else XColor.Surface,
                                border = BorderStroke(1.dp, if (active) color else XColor.Line)
                            ) {
                                Text(
                                    "$emoji $type",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) Color.White else XColor.InkSecondary,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = task,
                        onValueChange = { task = it.take(30) },
                        placeholder = { Text("具体做什么？比如：高数作业 / 打一把游戏") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            item {
                XiaomanCard {
                    Text("时间", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = focusText,
                            onValueChange = { focusText = it.filter { c -> c.isDigit() }.take(3) },
                            label = { Text("专注分钟") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = breakText,
                            onValueChange = { breakText = it.filter { c -> c.isDigit() }.take(2) },
                            label = { Text("休息分钟") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(25, 45, 50, 90).forEach { min ->
                            Surface(
                                onClick = { focusText = min.toString() },
                                shape = RoundedCornerShape(9.dp),
                                color = XColor.Surface,
                                border = BorderStroke(1.dp, XColor.Line)
                            ) {
                                Text(
                                    "$min 分钟",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = XColor.InkSecondary,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
            item {
                XiaomanCard {
                    Text("模式", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ModeCard(
                            title = "锁屏专注",
                            subtitle = "全屏计时，尝试固定屏幕；切走会记中断",
                            emoji = "🔒",
                            selected = mode == PomodoroMode.STRICT,
                            modifier = Modifier.weight(1f)
                        ) { mode = PomodoroMode.STRICT }
                        ModeCard(
                            title = "小窗计时",
                            subtitle = "进入画中画小窗，可以正常用其他 App",
                            emoji = "🪟",
                            selected = mode == PomodoroMode.OVERLAY,
                            modifier = Modifier.weight(1f)
                        ) { mode = PomodoroMode.OVERLAY }
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { start() },
                        colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("开始专注")
                    }
                }
            }
            item {
                TodayStatsStrip(todayMinutes, todayCount, todayCompleted)
            }
        }
        item {
            XiaomanCard(background = XColor.PineSoft.copy(alpha = 0.4f), borderColor = Color.Transparent) {
                Text("番茄钟生存指南", style = MaterialTheme.typography.labelMedium, color = XColor.PineDeep)
                Text(
                    "专注结束会自动记录；休息结束再回来。小窗模式依赖画中画，部分系统可能需要允许小满显示在其他应用上层；锁屏模式会尝试屏幕固定，若系统没开启固定，切走会记一次中断。",
                    style = MaterialTheme.typography.bodySmall,
                    color = XColor.InkSecondary
                )
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun ActiveTimerCard(
    timer: PomodoroState,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onGiveUp: () -> Unit,
    onSkipBreak: () -> Unit,
    onOpenFocus: () -> Unit
) {
    val focus = timer.phase == PomodoroPhase.FOCUS
    val accent = if (focus) XColor.Pine else XColor.Wheat
    XiaomanCard(
        background = if (focus) XColor.PineDeep else XColor.WheatDeep,
        borderColor = Color.Transparent
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Tag(
                    if (focus) "专注中" else "休息中",
                    Color.White.copy(alpha = 0.18f),
                    Color.White
                )
                Spacer(Modifier.width(6.dp))
                Tag(
                    if (timer.mode == PomodoroMode.STRICT) "锁屏专注" else "小窗计时",
                    Color.White.copy(alpha = 0.14f),
                    Color.White.copy(alpha = 0.9f)
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                timer.remainingText,
                fontSize = 56.sp,
                lineHeight = 62.sp,
                fontWeight = FontWeight.Light,
                color = Color.White
            )
            Text(
                "${timer.category} · ${timer.task}",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.8f)
            )
            if (timer.interruptions > 0) {
                Spacer(Modifier.height(4.dp))
                Text("离开 ${timer.interruptions} 次", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.65f))
            }
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f))) {
                Box(
                    Modifier
                        .fillMaxWidth(timer.progress)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.85f))
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (focus) {
                    TimerAction(
                        icon = if (timer.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        label = if (timer.paused) "继续" else "暂停",
                        onClick = if (timer.paused) onResume else onPause
                    )
                    TimerAction(Icons.Rounded.Fullscreen, "回到专注", onClick = onOpenFocus)
                    TimerAction(Icons.Rounded.Stop, "结束", onClick = onGiveUp)
                } else {
                    TimerAction(Icons.Rounded.SelfImprovement, "回到专注", onClick = onOpenFocus)
                    TimerAction(Icons.Rounded.PlayArrow, "跳过休息", onClick = onSkipBreak)
                }
            }
        }
    }
}

@Composable
private fun TimerAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.14f)
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White)
        }
    }
}

@Composable
private fun ModeCard(
    title: String,
    subtitle: String,
    emoji: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) XColor.PineSoft.copy(alpha = 0.6f) else XColor.Surface,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) XColor.Pine else XColor.Line),
        modifier = modifier
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(emoji, fontSize = 22.sp)
            Spacer(Modifier.height(5.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
        }
    }
}

@Composable
private fun TodayStatsStrip(minutes: Int, sessions: Int, completed: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatPill("今天专注", "$minutes 分钟", Modifier.weight(1f))
        StatPill("开始", "$sessions 次", Modifier.weight(1f))
        StatPill("完成", "$completed 次", Modifier.weight(1f))
    }
}

@Composable
private fun StatPill(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(XColor.Surface)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(value, style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
        Text(label, style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
    }
}

@Composable
private fun TimeTab(
    now: LocalDateTime,
    weather: WeatherInfo?,
    weatherLoading: Boolean,
    nextCourse: com.xiaoman.campus.data.db.CourseEntity?,
    todayCourses: List<com.xiaoman.campus.data.db.CourseEntity>,
    week: Int,
    timer: PomodoroState,
    onOpenWeather: () -> Unit,
    onOpenFocus: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            XiaomanCard(padding = PaddingValues(18.dp)) {
                Text(
                    now.format(DateTimeFormatter.ofPattern("HH:mm:ss")),
                    fontSize = 48.sp,
                    lineHeight = 54.sp,
                    fontWeight = FontWeight.Light,
                    color = XColor.Ink
                )
                Text(
                    "${DateUtils.cnDate(now.toLocalDate())} ${DateUtils.weekdayCn(now.toLocalDate())} · 第 $week 周",
                    style = MaterialTheme.typography.bodySmall,
                    color = XColor.InkSecondary
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "小满会按这个时间对齐课表和提醒",
                    style = MaterialTheme.typography.labelSmall,
                    color = XColor.InkTertiary
                )
            }
        }
        item {
            Surface(
                onClick = onOpenWeather,
                shape = RoundedCornerShape(20.dp),
                color = if (weather != null) XColor.PineSoft.copy(alpha = 0.55f) else XColor.Surface,
                border = BorderStroke(1.dp, XColor.Line.copy(alpha = 0.7f))
            ) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (weather != null) {
                        Text(weather.emoji, fontSize = 34.sp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("${weather.city} · ${weather.condition}", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                            Text(
                                "${weather.temperatureText}，${weather.umbrellaHint ?: "适合按自己的节奏来"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = XColor.InkSecondary
                            )
                        }
                    } else {
                        Text(if (weatherLoading) "🌤️" else "🌥️", fontSize = 30.sp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("天气", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                            Text("设置城市后可以让小满提醒带伞", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                        }
                    }
                    Icon(Icons.Rounded.ArrowForwardIos, contentDescription = null, tint = XColor.InkTertiary, modifier = Modifier.size(14.dp))
                }
            }
        }
        item {
            XiaomanCard {
                Text("下一节课", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                Spacer(Modifier.height(4.dp))
                if (nextCourse != null) {
                    val start = SectionTimes.sections.getOrNull(nextCourse.startSlot - 1)
                    val end = SectionTimes.sections.getOrNull(nextCourse.endSlot - 1)
                    Text(nextCourse.name, style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                    Text(
                        "${start?.start ?: ""}-${end?.end ?: ""} · 第${nextCourse.startSlot}-${nextCourse.endSlot}节" +
                            if (nextCourse.location.isNotBlank()) " · ${nextCourse.location}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = XColor.InkSecondary
                    )
                } else {
                    Text("今天的课已经上完，或者今天没课", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                }
                if (todayCourses.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        todayCourses.take(4).forEach { course ->
                            Tag(course.name, XColor.PineSoft, XColor.PineDeep)
                        }
                    }
                }
            }
        }
        if (timer.isRunning) {
            item {
                XiaomanCard(background = XColor.WheatSoft.copy(alpha = 0.55f), borderColor = Color.Transparent) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (timer.phase == PomodoroPhase.FOCUS) "🍅" else "☕", fontSize = 22.sp)
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (timer.phase == PomodoroPhase.FOCUS) "正在专注 · ${timer.remainingText}" else "休息中 · ${timer.remainingText}",
                                style = MaterialTheme.typography.titleSmall,
                                color = XColor.Ink
                            )
                            Text("${timer.category} · ${timer.task}", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                        }
                        TextButton(onClick = onOpenFocus) { Text("打开", color = XColor.WheatDeep) }
                    }
                }
            }
        }
        item {
            XiaomanCard(background = Color.Transparent, borderColor = XColor.Line.copy(alpha = 0.7f)) {
                Text(
                    "时间和课表会作为小满聊天上下文的一部分。你问“现在几点”“下节课在哪”，它都知道。",
                    style = MaterialTheme.typography.labelSmall,
                    color = XColor.InkSecondary
                )
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun RecordsTab(
    todayMinutes: Int,
    weekMinutes: Int,
    todayCount: Int,
    weekCount: Int,
    completed: Int,
    byCategory: List<Pair<String, Int>>,
    sessions: List<PomodoroSessionEntity>,
    onDelete: (PomodoroSessionEntity) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatPill("今天", "$todayMinutes 分钟", Modifier.weight(1f))
                StatPill("本周", "$weekMinutes 分钟", Modifier.weight(1f))
                StatPill("完成", "$completed 次", Modifier.weight(1f))
            }
        }
        item {
            XiaomanCard {
                Row {
                    Column(Modifier.weight(1f)) {
                        Text("本周分布", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                        Text("$weekCount 次专注", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
                    }
                    Text("今天 ${todayCount} 次", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
                }
                if (byCategory.isEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("还没有记录，开始一次番茄钟吧", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                } else {
                    Spacer(Modifier.height(8.dp))
                    byCategory.take(6).forEach { (cat, minutes) ->
                        val emoji = focusTypes.firstOrNull { it.first == cat }?.second ?: "✨"
                        Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("$emoji $cat", style = MaterialTheme.typography.bodySmall, color = XColor.Ink, modifier = Modifier.width(90.dp))
                            Box(Modifier.weight(1f).height(6.dp).clip(CircleShape).background(XColor.Track)) {
                                Box(
                                    Modifier
                                        .fillMaxWidth((minutes.toFloat() / byCategory.maxOf { it.second }.coerceAtLeast(1)).coerceIn(0f, 1f))
                                        .height(6.dp)
                                        .clip(CircleShape)
                                        .background(XColor.Pine)
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text("${minutes}分", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
                        }
                    }
                }
            }
        }
        item { SectionTitle("专注记录", subtitle = "最近 ${sessions.size} 次") }
        if (sessions.isEmpty()) {
            item {
                XiaomanCard {
                    Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("⏳", fontSize = 30.sp)
                        Spacer(Modifier.height(6.dp))
                        Text("还没有专注记录", style = MaterialTheme.typography.bodyMedium, color = XColor.InkSecondary)
                    }
                }
            }
        } else {
            items(sessions.size) { index ->
                val s = sessions[index]
                SessionRow(s, onDelete)
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun SessionRow(session: PomodoroSessionEntity, onDelete: (PomodoroSessionEntity) -> Unit) {
    val date = java.time.Instant.ofEpochMilli(session.startedAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
    val emoji = focusTypes.firstOrNull { it.first == session.category }?.second ?: "✨"
    XiaomanCard(padding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(emoji, fontSize = 20.sp)
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(session.task, style = MaterialTheme.typography.titleSmall, color = XColor.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.width(5.dp))
                    Tag(if (session.completed) "完成" else "提前结束", if (session.completed) XColor.PineSoft else XColor.WheatSoft, if (session.completed) XColor.PineDeep else XColor.WheatDeep)
                }
                Text(
                    "${DateUtils.cnDate(date)} ${com.xiaoman.campus.data.pomodoro.PomodoroManager.prettyTime(session.startedAt)} · ${session.actualSeconds / 60} 分钟 · ${session.category}" +
                        if (session.note.isNotBlank()) " · ${session.note}" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = XColor.InkTertiary
                )
            }
            IconButton(onClick = { onDelete(session) }, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除记录", tint = XColor.InkTertiary, modifier = Modifier.size(17.dp))
            }
        }
    }
}
