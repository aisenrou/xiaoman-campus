package com.xiaoman.campus.ui.settings

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.DateUtils
import com.xiaoman.campus.data.NotificationUtils
import com.xiaoman.campus.ui.components.DividerLine
import com.xiaoman.campus.ui.components.PillSwitch
import com.xiaoman.campus.ui.components.SettingRow
import com.xiaoman.campus.ui.components.Tag
import com.xiaoman.campus.ui.components.UserAvatar
import com.xiaoman.campus.ui.components.XiaomanAvatar
import com.xiaoman.campus.ui.components.XiaomanCard
import com.xiaoman.campus.ui.theme.XColor
import com.xiaoman.campus.ui.util.SimpleVmFactory

private fun copyPickedImage(context: android.content.Context, uri: android.net.Uri, prefix: String): String? =
    runCatching {
        val file = java.io.File(context.filesDir, "${prefix}_${System.currentTimeMillis()}.img")
        context.contentResolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        }
        file.absolutePath.takeIf { file.length() > 0 }
    }.getOrNull()

@Composable
fun SettingsScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit
) {
    val vm: SettingsViewModel = viewModel(factory = SimpleVmFactory { SettingsViewModel(container) })
    val settings by vm.settings.collectAsStateWithLifecycle()
    var showProfileEdit by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var showCalorieTarget by remember { mutableStateOf(false) }
    var calorieText by remember(settings.calorieTarget) { mutableStateOf(settings.calorieTarget.toInt().toString()) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.setClassReminder(granted)
        if (!granted) Toast.makeText(context, "没有通知权限，开启不了上课提醒", Toast.LENGTH_SHORT).show()
    }
    val userAvatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val path = copyPickedImage(context, uri, "user_avatar")
            if (path != null) {
                vm.setUserAvatar(path)
                Toast.makeText(context, "我的头像换好了", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "图片没读出来，换一张试试", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val aiAvatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val path = copyPickedImage(context, uri, "xiaoman_avatar")
            if (path != null) {
                vm.setAiAvatar(path)
                Toast.makeText(context, "小满的头像换好了", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "图片没读出来，换一张试试", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val backgroundPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val path = copyPickedImage(context, uri, "home_background")
            if (path != null) {
                vm.setHomeBackground(path)
                Toast.makeText(context, "主页背景换好了", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "图片没读出来，换一张试试", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun toggleClassReminder(enabled: Boolean) {
        if (!enabled) {
            vm.setClassReminder(false)
        } else if (Build.VERSION.SDK_INT >= 33 && !NotificationUtils.canPost(context)) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            vm.setClassReminder(true)
        }
    }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Rounded.ArrowBackIosNew, contentDescription = "返回", tint = XColor.Ink, modifier = Modifier.size(19.dp))
                }
                Text("我的", style = MaterialTheme.typography.headlineSmall, color = XColor.Ink, modifier = Modifier.weight(1f))
            }
        }
        item {
            XiaomanCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    UserAvatar(56.dp, settings.userAvatarPath, settings.userNickname)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(settings.userNickname, style = MaterialTheme.typography.titleLarge, color = XColor.Ink)
                        Text(
                            "小满陪你第 ${DateUtils.daysTogether(settings.firstOpen)} 天",
                            style = MaterialTheme.typography.bodySmall,
                            color = XColor.InkSecondary
                        )
                    }
                    IconButton(onClick = { showProfileEdit = true }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "编辑昵称", tint = XColor.InkSecondary, modifier = Modifier.size(20.dp))
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MiniStat("本月预算", "¥${com.xiaoman.campus.data.MoneyUtils.formatShort(settings.monthlyBudget)}", Modifier.weight(1f))
                    MiniStat("赈灾粮", "¥${com.xiaoman.campus.data.MoneyUtils.formatShort(settings.monthAllowance)}", Modifier.weight(1f))
                    MiniStat("第", "${DateUtils.currentWeek(settings.semesterStart, settings.totalWeeks)} 周", Modifier.weight(1f))
                }
            }
        }
        item {
            XiaomanCard(
                onClick = { onNavigate("ai") },
                background = XColor.PineSoft.copy(alpha = 0.45f),
                borderColor = Color.Transparent
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    XiaomanAvatar(44.dp, settings.aiAvatarPath)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(settings.aiNickname, style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                            Spacer(Modifier.width(6.dp))
                            Tag(
                                if (settings.aiConfigured) "已连接" else "未配置",
                                if (settings.aiConfigured) XColor.PineSoft else XColor.WheatSoft,
                                if (settings.aiConfigured) XColor.PineDeep else XColor.WheatDeep
                            )
                        }
                        Text(
                            when {
                                !settings.aiConfigured -> "填一个兼容 OpenAI 的接口，就能聊天和速记了"
                                settings.chatterMode -> "话痨模式开着 · 随时来找你"
                                settings.proactiveEnabled -> "主动聊天已开 · 每 ${settings.proactiveIntervalMin} 分钟起"
                                else -> "主动聊天关着 · 点我去开"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = XColor.InkSecondary
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = XColor.InkTertiary, modifier = Modifier.size(16.dp))
                }
            }
        }
        item {
            SettingGroup("开始") {
                SettingRow(
                    title = "快速入门",
                    subtitle = "第一次用？按功能分类看一遍就知道怎么用了",
                    icon = Icons.Rounded.MenuBook,
                    iconTint = XColor.Pine,
                    iconBg = XColor.PineSoft,
                    trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = XColor.InkTertiary, modifier = Modifier.size(16.dp)) },
                    onClick = { onNavigate("guide") }
                )
            }
        }
        item {
            SettingGroup("学习与课程") {
                SettingRow(
                    title = "课表",
                    subtitle = "${settings.totalWeeks} 周 · 支持 ICS / 教务系统导入",
                    icon = Icons.Rounded.CalendarMonth,
                    iconTint = XColor.Pine,
                    iconBg = XColor.PineSoft,
                    trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = XColor.InkTertiary, modifier = Modifier.size(16.dp)) },
                    onClick = { onNavigate("schedule") }
                )
                DividerLine()
                SettingRow(
                    title = "节次时间",
                    subtitle = "按你们学校的真实上下课时间改",
                    icon = Icons.Rounded.Timer,
                    iconTint = XColor.Info,
                    iconBg = XColor.InfoSoft,
                    trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = XColor.InkTertiary, modifier = Modifier.size(16.dp)) },
                    onClick = { onNavigate("section_times") }
                )
                DividerLine()
                SettingRow(
                    title = "上课提醒",
                    subtitle = "课前约 15 分钟通过通知提醒；需允许通知",
                    icon = Icons.Rounded.NotificationsActive,
                    iconTint = XColor.WheatDeep,
                    iconBg = XColor.WheatSoft,
                    trailing = {
                        PillSwitch(settings.classReminderEnabled) { toggleClassReminder(it) }
                    }
                )
                DividerLine()
                SettingRow(
                    title = "番茄钟",
                    subtitle = "锁屏专注、小窗计时和专注记录",
                    icon = Icons.Rounded.Timer,
                    iconTint = XColor.WheatDeep,
                    iconBg = XColor.WheatSoft,
                    trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = XColor.InkTertiary, modifier = Modifier.size(16.dp)) },
                    onClick = { onNavigate("focus") }
                )
            }
        }
        item {
            SettingGroup("生活与记账") {
                SettingRow(
                    title = "通知自动记账",
                    subtitle = "可选先审核或直接入账 · 默认关闭 · 准确性有限",
                    icon = Icons.Rounded.NotificationsActive,
                    iconTint = XColor.WheatDeep,
                    iconBg = XColor.WheatSoft,
                    trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = XColor.InkTertiary, modifier = Modifier.size(16.dp)) },
                    onClick = { onNavigate("auto_ledger") }
                )
                DividerLine()
                SettingRow(
                    title = "人情账",
                    subtitle = "红包、随礼、AA 分账，不进入普通账本",
                    icon = Icons.Rounded.People,
                    iconTint = XColor.Berry,
                    iconBg = XColor.BerrySoft,
                    trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = XColor.InkTertiary, modifier = Modifier.size(16.dp)) },
                    onClick = { onNavigate("social_ledger") }
                )
                DividerLine()
                SettingRow(
                    title = "身体数据",
                    subtitle = "维生素、矿物质和最近 7 天",
                    icon = Icons.Rounded.FavoriteBorder,
                    iconTint = XColor.Danger,
                    iconBg = XColor.DangerSoft,
                    trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = XColor.InkTertiary, modifier = Modifier.size(16.dp)) },
                    onClick = { onNavigate("body") }
                )
                DividerLine()
                SettingRow(
                    title = "天气城市",
                    subtitle = if (settings.weatherCity.isBlank()) "还没设置，选一个城市" else settings.weatherCity,
                    icon = Icons.Rounded.Cloud,
                    iconTint = XColor.Info,
                    iconBg = XColor.InfoSoft,
                    trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = XColor.InkTertiary, modifier = Modifier.size(16.dp)) },
                    onClick = { onNavigate("weather") }
                )
                DividerLine()
                SettingRow(
                    title = "每日热量目标",
                    subtitle = "${settings.calorieTarget.toInt()} kcal · 未填身体档案时的备用目标",
                    icon = Icons.Rounded.FavoriteBorder,
                    iconTint = XColor.WheatDeep,
                    iconBg = XColor.WheatSoft,
                    trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = XColor.InkTertiary, modifier = Modifier.size(16.dp)) },
                    onClick = { showCalorieTarget = true }
                )
            }
        }
        item {
            SettingGroup("AI 与陪伴") {
                SettingRow(
                    title = "AI 接口与人设",
                    subtitle = if (settings.aiConfigured) "${settings.aiModel} · 内置朋友人设" else "兼容 OpenAI 协议 / 完全自定义",
                    icon = Icons.Rounded.AutoAwesome,
                    iconTint = XColor.Pine,
                    iconBg = XColor.PineSoft,
                    trailing = { Text(if (settings.aiConfigured) "已连接" else "去设置", style = MaterialTheme.typography.labelSmall, color = if (settings.aiConfigured) XColor.Pine else XColor.WheatDeep) },
                    onClick = { onNavigate("ai") }
                )
                DividerLine()
                SettingRow(
                    title = "主动聊天",
                    subtitle = if (settings.proactiveEnabled) "每 ${settings.proactiveIntervalMin} 分钟起 · ${if (settings.chatterMode) "话痨模式" else "常规"}" else "关闭",
                    icon = Icons.Rounded.NotificationsActive,
                    iconTint = XColor.Info,
                    iconBg = XColor.InfoSoft,
                    trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = XColor.InkTertiary, modifier = Modifier.size(16.dp)) },
                    onClick = { onNavigate("ai") }
                )
                DividerLine()
                SettingRow(
                    title = "小满的记忆",
                    subtitle = "长期记忆、聊天原文，都可以翻看和删改",
                    icon = Icons.Rounded.AutoAwesome,
                    iconTint = XColor.Berry,
                    iconBg = XColor.BerrySoft,
                    trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = XColor.InkTertiary, modifier = Modifier.size(16.dp)) },
                    onClick = { onNavigate("memory") }
                )
                DividerLine()
                SettingRow(
                    title = "小满的日记",
                    subtitle = "MAX 模式生成 · 每天一页",
                    icon = Icons.Rounded.MenuBook,
                    iconTint = XColor.Pine,
                    iconBg = XColor.PineSoft,
                    trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = XColor.InkTertiary, modifier = Modifier.size(16.dp)) },
                    onClick = { onNavigate("xiaoman_diary") }
                )
            }
        }
        item {
            SettingGroup("外观与桌面") {
                SettingRow(
                    title = "外观主题",
                    subtitle = "暖纸 / 清雾 / 墨色，每套都有深色",
                    icon = Icons.Rounded.Palette,
                    iconTint = XColor.WheatDeep,
                    iconBg = XColor.WheatSoft,
                    trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = XColor.InkTertiary, modifier = Modifier.size(16.dp)) },
                    onClick = { onNavigate("theme") }
                )
                DividerLine()
                SettingRow(
                    title = "我的头像",
                    subtitle = if (settings.userAvatarPath.isBlank()) "默认用昵称首字，可以换成自己的图" else "已设置，首页和聊天都会显示",
                    icon = Icons.Rounded.Person,
                    iconTint = XColor.Berry,
                    iconBg = XColor.BerrySoft,
                    trailing = { Text(if (settings.userAvatarPath.isBlank()) "选择" else "更换", style = MaterialTheme.typography.labelSmall, color = XColor.Pine) },
                    onClick = { userAvatarPicker.launch("image/*") }
                )
                DividerLine()
                SettingRow(
                    title = "小满的头像",
                    subtitle = if (settings.aiAvatarPath.isBlank()) "默认小满图标，可以换成喜欢的图" else "已设置，聊天、首页和锁屏都会显示",
                    icon = Icons.Rounded.AutoAwesome,
                    iconTint = XColor.Pine,
                    iconBg = XColor.PineSoft,
                    trailing = { Text(if (settings.aiAvatarPath.isBlank()) "选择" else "更换", style = MaterialTheme.typography.labelSmall, color = XColor.Pine) },
                    onClick = { aiAvatarPicker.launch("image/*") }
                )
                DividerLine()
                SettingRow(
                    title = "主页背景",
                    subtitle = if (settings.homeBackgroundPath.isBlank()) "默认纯色背景，可以放一张自己的图" else "已设置，首页会显示这张图",
                    icon = Icons.Rounded.Palette,
                    iconTint = XColor.WheatDeep,
                    iconBg = XColor.WheatSoft,
                    trailing = {
                        if (settings.homeBackgroundPath.isBlank()) {
                            Text("选择", style = MaterialTheme.typography.labelSmall, color = XColor.Pine)
                        } else {
                            Text(
                                "清除",
                                style = MaterialTheme.typography.labelSmall,
                                color = XColor.InkTertiary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { vm.setHomeBackground("") }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    },
                    onClick = { backgroundPicker.launch("image/*") }
                )
                DividerLine()
                SettingRow(
                    title = "深色模式跟随系统",
                    subtitle = if (settings.darkFollowSystem) "系统切深色时自动跟随" else "已关闭，可在外观主题里手动切换",
                    icon = Icons.Rounded.DarkMode,
                    iconTint = XColor.Info,
                    iconBg = XColor.InfoSoft,
                    trailing = { PillSwitch(settings.darkFollowSystem) { vm.setDarkFollowSystem(it) } }
                )
                DividerLine()
                SettingRow(
                    title = "桌面小组件",
                    subtitle = "课表 / 今日花费 / 倒数日，三个独立组件",
                    icon = Icons.Rounded.Widgets,
                    iconTint = XColor.Pine,
                    iconBg = XColor.PineSoft,
                    trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = XColor.InkTertiary, modifier = Modifier.size(16.dp)) },
                    onClick = { onNavigate("widgets") }
                )
            }
        }
        item {
            SettingGroup("隐私与数据") {
                SettingRow(
                    title = "锁屏密码与手势",
                    subtitle = when {
                        !settings.lockEnabled -> "未开启，建议开启"
                        settings.lockType == "pattern" -> "手势图案已开启"
                        else -> "4 位数字密码已开启"
                    },
                    icon = Icons.Rounded.Lock,
                    iconTint = XColor.Berry,
                    iconBg = XColor.BerrySoft,
                    trailing = { Tag(if (settings.lockEnabled) "已开启" else "未开启", if (settings.lockEnabled) XColor.PineSoft else XColor.Track, if (settings.lockEnabled) XColor.PineDeep else XColor.InkSecondary) },
                    onClick = { onNavigate("security") }
                )
                DividerLine()
                SettingRow(
                    title = "备份与恢复",
                    subtitle = if (settings.autoBackupEnabled) "每日 ${settings.autoBackupHour}:00 自动打包 ZIP" else "自动备份已关闭",
                    icon = Icons.Rounded.Backup,
                    iconTint = XColor.Pine,
                    iconBg = XColor.PineSoft,
                    trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = XColor.InkTertiary, modifier = Modifier.size(16.dp)) },
                    onClick = { onNavigate("backup") }
                )
                DividerLine()
                SettingRow(
                    title = "运行日志",
                    subtitle = "看报错、任务和请求记录",
                    icon = Icons.Rounded.BugReport,
                    iconTint = XColor.WheatDeep,
                    iconBg = XColor.WheatSoft,
                    trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = XColor.InkTertiary, modifier = Modifier.size(16.dp)) },
                    onClick = { onNavigate("logs") }
                )
            }
        }
        item {
            SettingGroup("高级") {
                SettingRow(
                    title = "开发者模式",
                    subtitle = "运行日志、提示词覆盖、完整开发文档",
                    icon = Icons.Rounded.BugReport,
                    iconTint = XColor.WheatDeep,
                    iconBg = XColor.WheatSoft,
                    trailing = { PillSwitch(settings.developerMode) { vm.setDeveloperMode(it) } }
                )
                if (settings.developerMode) {
                    DividerLine()
                    SettingRow(
                        title = "开发者工具",
                        subtitle = "外置提示词、内置提示词覆盖和开发文档",
                        icon = Icons.Rounded.BugReport,
                        iconTint = XColor.WheatDeep,
                        iconBg = XColor.WheatSoft,
                        trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = XColor.InkTertiary, modifier = Modifier.size(16.dp)) },
                        onClick = { onNavigate("developer") }
                    )
                    DividerLine()
                    SettingRow(
                        title = "健康数据（实验）",
                        subtitle = "目前无法正常使用：多数小米/华为机型读不到，仅作测试",
                        icon = Icons.Rounded.FavoriteBorder,
                        iconTint = XColor.InkTertiary,
                        iconBg = XColor.Track,
                        trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = XColor.InkTertiary, modifier = Modifier.size(16.dp)) },
                        onClick = { onNavigate("health") }
                    )
                }
            }
        }
        item {
            SettingGroup("关于") {
                SettingRow(
                    title = "关于小满",
                    subtitle = "版本 ${com.xiaoman.campus.BuildConfig.VERSION_NAME} · 本地优先",
                    icon = Icons.Rounded.Info,
                    iconTint = XColor.Info,
                    iconBg = XColor.InfoSoft,
                    trailing = { Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = XColor.InkTertiary, modifier = Modifier.size(16.dp)) },
                    onClick = { onNavigate("about") }
                )
            }
        }
        item {
            Text(
                "小满 · 所有数据默认保存在本机\n通知权限：${if (NotificationUtils.canPost(context)) "已允许" else "未允许"}",
                style = MaterialTheme.typography.labelSmall,
                color = XColor.InkTertiary,
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
        item { Spacer(Modifier.height(10.dp)) }
    }

    if (showProfileEdit) {
        var user by remember(settings.userNickname) { mutableStateOf(settings.userNickname) }
        var ai by remember(settings.aiNickname) { mutableStateOf(settings.aiNickname) }
        AlertDialog(
            onDismissRequest = { showProfileEdit = false },
            title = { Text("改个称呼") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = user, onValueChange = { user = it.take(12) }, label = { Text("你的昵称") }, singleLine = true)
                    OutlinedTextField(value = ai, onValueChange = { ai = it.take(10) }, label = { Text("AI 的名字") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.saveProfile(user, ai)
                    showProfileEdit = false
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { showProfileEdit = false }) { Text("取消") } }
        )
    }
    if (showCalorieTarget) {
        AlertDialog(
            onDismissRequest = { showCalorieTarget = false },
            title = { Text("每日热量目标") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("填了身体档案后，小满会按身高体重年龄算目标；这里是没有档案时的备用值。", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                    OutlinedTextField(
                        value = calorieText,
                        onValueChange = { calorieText = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text("kcal / 天") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val v = calorieText.toDoubleOrNull()
                    if (v != null) vm.saveCalorieTarget(v)
                    showCalorieTarget = false
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { showCalorieTarget = false }) { Text("取消") } }
        )
    }
    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { Text("小满 ${com.xiaoman.campus.BuildConfig.VERSION_NAME}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("一个本地优先的大学生活手账。", style = MaterialTheme.typography.bodyMedium)
                    Text("记账、饮食、手账、课表、便签都在手机上；AI 用你自己的接口，人设内置。", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                    Text("数据可以随时打成 ZIP 备份，随时带走。", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                }
            },
            confirmButton = { TextButton(onClick = { showAbout = false }) { Text("好") } }
        )
    }
}

@Composable
private fun SettingGroup(title: String, content: @Composable () -> Unit) {
    Column {
        Text(title, style = MaterialTheme.typography.labelLarge, color = XColor.InkSecondary, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
        XiaomanCard(padding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
            content()
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).background(XColor.Cream.copy(alpha = 0.7f)).padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
        Text(value, style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
    }
}
