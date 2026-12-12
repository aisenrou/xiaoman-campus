package com.xiaoman.campus.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Wallet
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.DateUtils
import com.xiaoman.campus.data.MoneyUtils
import com.xiaoman.campus.data.schedule.SectionTimes
import com.xiaoman.campus.ui.components.UserAvatar
import com.xiaoman.campus.ui.components.XiaomanAvatar
import com.xiaoman.campus.ui.components.MacroBar
import com.xiaoman.campus.ui.components.MiniDot
import com.xiaoman.campus.ui.components.RingProgress
import com.xiaoman.campus.ui.components.SectionTitle
import com.xiaoman.campus.ui.components.Tag
import com.xiaoman.campus.ui.components.XiaomanCard
import com.xiaoman.campus.ui.theme.XColor
import com.xiaoman.campus.ui.util.SimpleVmFactory
import java.text.SimpleDateFormat
import java.time.LocalTime
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    container: AppContainer,
    onNavigate: (String) -> Unit
) {
    val vm: HomeViewModel = viewModel(factory = SimpleVmFactory { HomeViewModel(container) })
    val state by vm.state.collectAsStateWithLifecycle()
    val weatherState by vm.weather.collectAsStateWithLifecycle()
    val xiaomanDiaryFlow = remember { container.xiaomanDiaryRepository.diaries() }
    val xiaomanDiaries by xiaomanDiaryFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val latestDiary = xiaomanDiaries.firstOrNull()
    var chatterSeed by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) { vm.refreshWeather() }

    val backgroundPath = state.settings.homeBackgroundPath
    val backgroundBitmap = remember(backgroundPath) {
        if (backgroundPath.isBlank()) null
        else runCatching { android.graphics.BitmapFactory.decodeFile(backgroundPath) }.getOrNull()
    }
    Box(Modifier.fillMaxSize()) {
        if (backgroundBitmap != null) {
            Image(
                bitmap = backgroundBitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(Modifier.fillMaxSize().background(XColor.Paper.copy(alpha = 0.84f)))
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
        item {
            Spacer(Modifier.height(8.dp))
            HomeHeader(
                nickname = state.settings.userNickname,
                greeting = state.greeting,
                dateLabel = state.todayLabel,
                week = state.week,
                weather = weatherState.data,
                cityName = state.settings.weatherCity,
                userAvatarPath = state.settings.userAvatarPath,
                onWeather = { onNavigate("weather") },
                onSettings = { onNavigate("settings") }
            )
        }
        item {
            BudgetHero(
                todayExpense = state.todayExpense,
                budget = state.budget,
                spent = state.summary.expense,
                remaining = state.remaining,
                dailyAllowance = state.dailyAllowance,
                monthLabel = state.monthLabel,
                allowance = state.settings.monthAllowance,
                allowanceReceived = state.allowanceReceived
            )
        }
        item {
            QuickActions(onNavigate = onNavigate)
        }
        item {
            ChatterCard(
                text = localChatter(state, chatterSeed),
                avatarPath = state.settings.aiAvatarPath,
                onRefresh = { chatterSeed++ }
            )
        }
        item {
            AiFriendCard(
                message = state.latestMessage?.content,
                proactive = state.latestMessage?.proactive == true,
                aiName = state.settings.aiNickname,
                avatarPath = state.settings.aiAvatarPath,
                configured = state.settings.aiConfigured,
                onClick = { onNavigate("chat") }
            )
        }
        if (state.settings.maxMode || latestDiary != null) {
            item {
                XiaomanCard(
                    onClick = { onNavigate("xiaoman_diary") },
                    background = XColor.WheatSoft.copy(alpha = 0.38f),
                    borderColor = Color.Transparent
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Box(
                            Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(XColor.Surface),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = XColor.WheatDeep, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("小满的日记", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                                if (latestDiary != null) {
                                    Spacer(Modifier.width(6.dp))
                                    Text(latestDiary.date, style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
                                }
                            }
                            Text(
                                latestDiary?.content?.replace("\n", " ")?.take(120)
                                    ?: "MAX 模式已开启，小满今天还没写。点进去可以补写今天的日记。",
                                style = MaterialTheme.typography.bodySmall,
                                color = XColor.InkSecondary,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
        item {
            SectionTitle(
                title = "今天的课",
                subtitle = "第 ${state.week} 周",
                action = "全部课表",
                onAction = { onNavigate("schedule") }
            )
            Spacer(Modifier.height(10.dp))
            CoursesCard(
                state = state,
                onOpenSchedule = { onNavigate("schedule") }
            )
        }
        item {
            SectionTitle(
                title = "今天吃得怎么样",
                subtitle = if (state.meals.isEmpty()) "还没有记录今天的饮食" else "已记录 ${state.meals.size} 项",
                action = "身体数据",
                onAction = { onNavigate("body") }
            )
            Spacer(Modifier.height(10.dp))
            NutritionCard(
                state = state,
                onOpenFood = { onNavigate("food") },
                onOpenBody = { onNavigate("body") }
            )
        }
        item { Spacer(Modifier.height(18.dp)) }
        }
    }
}

private fun localChatter(state: HomeUiState, seed: Int): String {
    val hour = LocalTime.now().hour
    val pool = mutableListOf<String>()
    when (hour) {
        in 6..8 -> pool += listOf(
            "醒了就先喝口水，别一睁眼就刷手机。",
            "早八人，能爬起来就已经赢一半了。",
            "早上脑子最清醒，难的事可以现在做。"
        )
        in 9..11 -> pool += listOf(
            "上午过半了，摸摸鱼也行，不用一直绷着。",
            "坐久了站一下，肩颈会谢谢你。"
        )
        in 12..13 -> pool += listOf(
            "到饭点了，别拿零食糊弄一顿。",
            "吃完走两步，比直接躺回去强。"
        )
        in 14..17 -> pool += listOf(
            "下午最容易犯困，起来动两分钟。",
            "今天还剩半天，慢慢来，不用一口气干完。"
        )
        in 18..22 -> pool += listOf(
            "这个点是晚饭时间，不是深夜，别急着睡。",
            "晚上适合把今天收个尾，不想收也行。",
            "天黑得早，回去的路上慢一点。"
        )
        else -> pool += listOf(
            "挺晚了，差不多可以收手机了。",
            "这个点还醒着？明天的你会记仇的。"
        )
    }
    if (state.todayCourses.isEmpty()) {
        pool += "今天没课，给自己找点小事做，别一整天都躺着。"
    } else {
        pool += "今天有 ${state.todayCourses.size} 门课，第一节「${state.todayCourses.first().name}」，别踩点。"
    }
    if (state.meals.isEmpty()) {
        pool += "还没记吃的。饿着肚子省钱不算理财。"
    } else {
        pool += "今天已经记了 ${state.meals.size} 项饮食，至少知道钱和饭都去哪了。"
    }
    if (state.todayExpense <= 0.0) {
        pool += "今天还没花钱，难得。"
    } else if (state.dailyAllowance > 0 && state.todayExpense > state.dailyAllowance) {
        pool += "今天花得有点猛，后面几天稍微收着点。"
    } else {
        pool += "今天花了 ¥${MoneyUtils.formatShort(state.todayExpense)}，心里有数就行。"
    }
    if (state.remaining <= 0.0 && state.budget > 0) {
        pool += "本月预算快见底了，接下来每一笔都算数。"
    }
    pool += listOf(
        "日子不用每天都很满，能过下去就挺厉害。",
        "不想努力的时候，就把今天过完再说。",
        "记得喝水，这不是客套。",
        "别把待办当成鞭子，挑一件先做就好。",
        "有些事晚点做也不会完蛋。",
        "今天有没有哪一刻，是你自己觉得还不错的？"
    )
    val index = ((LocalTime.now().hour * 60 + LocalTime.now().minute) + seed * 7 + state.meals.size * 3 + state.todayCourses.size)
        .mod(pool.size)
    return pool[index]
}

@Composable
private fun ChatterCard(text: String, avatarPath: String, onRefresh: () -> Unit) {
    XiaomanCard(
        background = XColor.WheatSoft.copy(alpha = 0.35f),
        borderColor = XColor.Wheat.copy(alpha = 0.2f)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            XiaomanAvatar(32.dp, avatarPath)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("小满的碎碎念", style = MaterialTheme.typography.labelMedium, color = XColor.WheatDeep)
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = onRefresh, modifier = Modifier.size(26.dp)) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = "换一句",
                            tint = XColor.WheatDeep,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                Text(text, style = MaterialTheme.typography.bodyMedium, color = XColor.Ink)
            }
        }
    }
}

@Composable
private fun HomeHeader(
    nickname: String,
    greeting: String,
    dateLabel: String,
    week: Int,
    weather: com.xiaoman.campus.data.weather.WeatherInfo?,
    cityName: String,
    userAvatarPath: String,
    onWeather: () -> Unit,
    onSettings: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                "$greeting，${nickname.ifBlank { "同学" }}",
                style = MaterialTheme.typography.headlineMedium,
                color = XColor.Ink
            )
            Spacer(Modifier.height(3.dp))
            Text(
                "$dateLabel · 第 $week 周",
                style = MaterialTheme.typography.bodySmall,
                color = XColor.InkSecondary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                if (weather != null) {
                    "${weather.emoji} ${weather.city} ${weather.temperatureText}" +
                        (weather.umbrellaHint?.let { " · 带伞" } ?: "")
                } else if (cityName.isNotBlank()) {
                    "🌤️ $cityName · 天气更新中"
                } else {
                    "🌤️ 设置天气城市"
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (weather?.umbrellaHint != null) XColor.WheatDeep else XColor.Pine,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onWeather)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
        // 设置按钮独立放在头像左边，避免和头像、正文重叠。
        Box(
            Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(XColor.Surface)
                .border(1.dp, XColor.Line, CircleShape)
                .clickable(onClick = onSettings),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Settings, contentDescription = "设置", tint = XColor.Pine, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(8.dp))
        UserAvatar(46.dp, userAvatarPath, nickname)
    }
}

@Composable
private fun BudgetHero(
    todayExpense: Double,
    budget: Double,
    spent: Double,
    remaining: Double,
    dailyAllowance: Double,
    monthLabel: String,
    allowance: Double,
    allowanceReceived: Boolean
) {
    val progress = if (budget > 0) (spent / budget).toFloat().coerceIn(0f, 1f) else 0f
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    if (XColor.isDark) {
                        listOf(XColor.PineSoft, XColor.PineMist, XColor.Track)
                    } else {
                        listOf(XColor.PineDeep, XColor.Pine, XColor.Morning)
                    }
                )
            )
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawCircle(Color.White.copy(alpha = 0.05f), radius = size.width * 0.42f, center = Offset(size.width * 0.92f, size.height * 0.1f))
            drawCircle(Color.White.copy(alpha = 0.04f), radius = size.width * 0.26f, center = Offset(size.width * 0.78f, size.height * 0.92f))
            drawCircle(XColor.Wheat.copy(alpha = 0.10f), radius = size.width * 0.16f, center = Offset(size.width * 0.08f, size.height * 0.95f))
        }
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("今天花了", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.72f))
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("¥", style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.85f), modifier = Modifier.padding(bottom = 4.dp))
                        Text(
                            MoneyUtils.formatShort(todayExpense),
                            fontSize = 36.sp,
                            lineHeight = 42.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
                RingProgress(
                    progress = progress,
                    size = 62.dp,
                    stroke = 6.dp,
                    color = XColor.Wheat,
                    track = Color.White.copy(alpha = 0.18f)
                ) {
                    Text(
                        "${(progress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.14f)))
            Spacer(Modifier.height(14.dp))
            Row {
                HeroStat("本月还剩", "¥${MoneyUtils.formatShort(remaining)}", Modifier.weight(1f))
                Box(Modifier.width(1.dp).height(30.dp).background(Color.White.copy(alpha = 0.14f)))
                HeroStat("每天还能花", "¥${MoneyUtils.formatShort(dailyAllowance)}", modifier = Modifier.weight(1f).padding(start = 18.dp))
                Box(Modifier.width(1.dp).height(30.dp).background(Color.White.copy(alpha = 0.14f)))
                HeroStat(
                    if (allowanceReceived) "赈灾粮" else "待收赈灾粮",
                    "¥${MoneyUtils.formatShort(allowance)}",
                    modifier = Modifier.weight(1f).padding(start = 18.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "$monthLabel 预算 ¥${MoneyUtils.formatShort(budget)} · 已用 ¥${MoneyUtils.formatShort(spent)}",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.62f)
            )
        }
    }
}

@Composable
private fun HeroStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    alignEnd: Boolean = false,
    content: @Composable () -> Unit = {}
) {
    Column(modifier, horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.62f))
        Spacer(Modifier.height(3.dp))
        Text(value, style = MaterialTheme.typography.titleSmall, color = Color.White)
    }
}

private data class QuickAction(
    val label: String,
    val icon: ImageVector,
    val route: String,
    val bg: Color,
    val fg: Color
)

@Composable
private fun QuickActions(onNavigate: (String) -> Unit) {
    val actions = listOf(
        QuickAction("记一笔", Icons.Rounded.Wallet, "ledger?add=1", XColor.PineSoft, XColor.PineDeep),
        QuickAction("记饮食", Icons.Rounded.Restaurant, "food?add=1", XColor.WheatSoft, XColor.WheatDeep),
        QuickAction("AI速记", Icons.Rounded.AutoAwesome, "quick", XColor.Pine, Color.White),
        QuickAction("写日记", Icons.Rounded.EditNote, "journal?add=1&tab=diary", XColor.InfoSoft, XColor.Info),
        QuickAction("课表", Icons.Rounded.CalendarMonth, "schedule", XColor.BerrySoft, XColor.Berry),
        QuickAction("番茄钟", Icons.Rounded.Timer, "focus", XColor.WheatSoft, XColor.WheatDeep),
        QuickAction("身体", Icons.Rounded.FavoriteBorder, "body", XColor.DangerSoft, XColor.Danger),
        QuickAction("作业", Icons.Rounded.StickyNote2, "journal?add=1&tab=todo", XColor.Track, XColor.InkSecondary)
    )
    XiaomanCard(padding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)) {
        Column {
            actions.chunked(4).forEachIndexed { rowIndex, row ->
                if (rowIndex > 0) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(XColor.Line.copy(alpha = 0.55f)))
                }
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { action ->
                        Column(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onNavigate(action.route) }
                                .padding(vertical = 11.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(XColor.Cream),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(action.icon, contentDescription = action.label, tint = action.fg, modifier = Modifier.size(20.dp))
                            }
                            Spacer(Modifier.height(5.dp))
                            Text(action.label, style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiFriendCard(
    message: String?,
    proactive: Boolean,
    aiName: String,
    avatarPath: String,
    configured: Boolean,
    onClick: () -> Unit
) {
    XiaomanCard(onClick = onClick, padding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            XiaomanAvatar(46.dp, avatarPath)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(aiName, style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                    if (proactive) {
                        Spacer(Modifier.width(6.dp))
                        Tag("主动找你", XColor.WheatSoft, XColor.WheatDeep)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    when {
                        !configured -> "还没连上我的脑子，去设置里填个 API 就能聊了"
                        message.isNullOrBlank() -> "在呢。今天怎么样，说句话呗"
                        else -> message
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (configured) XColor.Ink else XColor.InkSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Rounded.ArrowForwardIos, contentDescription = null, tint = XColor.InkTertiary, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
private fun CoursesCard(state: HomeUiState, onOpenSchedule: () -> Unit) {
    XiaomanCard(padding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
        if (state.todayCourses.isEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(XColor.PineSoft),
                    contentAlignment = Alignment.Center
                ) { Text("🛏️", fontSize = 20.sp) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("今天没课", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                    Text("偷个懒也行，别躺太狠", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                }
            }
            return@XiaomanCard
        }
        state.todayCourses.take(3).forEachIndexed { index, course ->
            if (index > 0) {
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(XColor.Line.copy(alpha = 0.6f)))
                Spacer(Modifier.height(10.dp))
            }
            val time = SectionTimes.sections.getOrNull(course.startSlot - 1)
            val end = SectionTimes.sections.getOrNull(course.endSlot - 1)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.width(3.dp).height(34.dp).clip(CircleShape)
                        .background(XColor.courseColors[(course.color - 1).coerceIn(0, XColor.courseColors.size - 1)])
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(course.name, style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                        if (state.focusCourse?.id == course.id && state.focusOngoing) {
                            Spacer(Modifier.width(6.dp))
                            Tag("正在上", XColor.WheatSoft, XColor.WheatDeep)
                        }
                    }
                    Text(
                        "${time?.start ?: ""}-${end?.end ?: ""}" +
                            if (course.location.isNotBlank()) " · ${course.location}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = XColor.InkSecondary
                    )
                }
                Text(
                    "${course.startSlot}-${course.endSlot}节",
                    style = MaterialTheme.typography.labelSmall,
                    color = XColor.InkTertiary
                )
            }
        }
        if (state.todayCourses.size > 3) {
            Spacer(Modifier.height(8.dp))
            Text(
                "还有 ${state.todayCourses.size - 3} 门 · 点「全部课表」看完整安排",
                style = MaterialTheme.typography.labelSmall,
                color = XColor.Pine,
                modifier = Modifier.clickable(onClick = onOpenSchedule)
            )
        }
    }
}

@Composable
private fun NutritionCard(state: HomeUiState, onOpenFood: () -> Unit, onOpenBody: () -> Unit) {
    val kcal = state.nutrition.kcal
    val ratio = (kcal / state.calorieTarget.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)
    XiaomanCard(padding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RingProgress(
                progress = ratio,
                size = 84.dp,
                stroke = 9.dp,
                color = if (ratio > 1f) XColor.Danger else XColor.Pine
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "${kcal.toInt()}",
                        style = MaterialTheme.typography.titleLarge,
                        color = XColor.Ink,
                        fontWeight = FontWeight.Bold
                    )
                    Text("kcal", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                MacroBar("蛋白质", state.nutrition.protein, state.bodyTargets.protein, "g", XColor.Pine, Modifier.fillMaxWidth())
                MacroBar("碳水", state.nutrition.carbs, state.bodyTargets.carbs, "g", XColor.Wheat, Modifier.fillMaxWidth())
                MacroBar("脂肪", state.nutrition.fat, state.bodyTargets.fat, "g", XColor.Berry, Modifier.fillMaxWidth())
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Tag(
                "健康 ${state.health.grade}",
                if (state.health.score >= 78) XColor.PineSoft else XColor.WheatSoft,
                if (state.health.score >= 78) XColor.PineDeep else XColor.WheatDeep
            )
            Spacer(Modifier.width(8.dp))
            Text(
                state.health.headline,
                style = MaterialTheme.typography.bodySmall,
                color = XColor.InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                if (state.meals.isEmpty()) "去记录" else "看身体",
                style = MaterialTheme.typography.labelMedium,
                color = XColor.Pine,
                modifier = Modifier.clickable {
                    if (state.meals.isEmpty()) onOpenFood() else onOpenBody()
                }
            )
        }
        if (state.statuses.any { it.overLimit }) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                state.statuses.filter { it.overLimit }.take(3).forEach {
                    Tag("${it.def.label}偏高", XColor.DangerSoft, XColor.Danger)
                }
            }
        }
    }
}


