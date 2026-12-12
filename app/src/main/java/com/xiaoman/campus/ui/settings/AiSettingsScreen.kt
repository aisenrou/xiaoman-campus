@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class
)
package com.xiaoman.campus.ui.settings

import android.Manifest
import android.os.Build
import android.widget.Toast
import java.io.File
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.AppLogger
import com.xiaoman.campus.data.NotificationUtils
import com.xiaoman.campus.data.SK
import com.xiaoman.campus.ui.components.PageHeader
import com.xiaoman.campus.ui.components.PillSwitch
import com.xiaoman.campus.ui.components.SegmentedTabs
import com.xiaoman.campus.ui.components.Tag
import com.xiaoman.campus.ui.components.XiaomanAvatar
import com.xiaoman.campus.ui.components.XiaomanCard
import com.xiaoman.campus.ui.theme.XColor
import com.xiaoman.campus.ui.util.SimpleVmFactory
import kotlinx.coroutines.launch

@Composable
fun AiSettingsScreen(container: AppContainer, onBack: () -> Unit) {
    val vm: AiSettingsViewModel = viewModel(factory = SimpleVmFactory { AiSettingsViewModel(container) })
    val state by vm.state.collectAsStateWithLifecycle()
    val s = state.settings
    val context = LocalContext.current

    var protocol by remember(s) { mutableStateOf(if (s.aiProtocol == "custom") "custom" else "openai") }
    var baseUrl by remember(s) { mutableStateOf(s.aiBaseUrl) }
    var apiKey by remember(s) { mutableStateOf(s.aiApiKey) }
    var model by remember(s) { mutableStateOf(s.aiModel) }
    var endpoint by remember(s) { mutableStateOf(s.aiCustomEndpoint) }
    var headers by remember(s) { mutableStateOf(s.aiCustomHeaders) }
    var extraBody by remember(s) { mutableStateOf(s.aiCustomExtraBody) }
    var responsePath by remember(s) { mutableStateOf(s.aiCustomResponsePath) }
    var temperature by remember(s) { mutableStateOf(s.aiTemperature) }
    var maxReplyTokens by remember(s) { mutableStateOf(s.maxReplyTokens) }
    var aiNickname by remember(s) { mutableStateOf(s.aiNickname) }
    var contextEnabled by remember(s) { mutableStateOf(s.chatContextEnabled) }
    var extraPrompt by remember(s) { mutableStateOf(s.aiSystemExtra) }
    var proactive by remember(s) { mutableStateOf(s.proactiveEnabled) }
    var interval by remember(s) { mutableStateOf(s.proactiveIntervalMin) }
    var chatter by remember(s) { mutableStateOf(s.chatterMode) }
    var notifications by remember(s) { mutableStateOf(s.notificationsEnabled) }
    var chatDataEnabled by remember(s) { mutableStateOf(s.chatDataEnabled) }
    var chatAutoWrite by remember(s) { mutableStateOf(s.chatAutoWrite) }
    var memoryAuto by remember(s) { mutableStateOf(s.memoryAutoExtract) }
    var memoryLevel by remember(s) { mutableStateOf(s.memoryLevel) }
    var maxMode by remember(s) { mutableStateOf(s.maxMode) }
    var avatarPath by remember(s) { mutableStateOf(s.aiAvatarPath) }
    var visionEnabled by remember(s) { mutableStateOf(s.visionEnabled) }
    var visionUseMain by remember(s) { mutableStateOf(s.visionUseMain) }
    var visionBaseUrl by remember(s) { mutableStateOf(s.visionBaseUrl) }
    var visionApiKey by remember(s) { mutableStateOf(s.visionApiKey) }
    var visionModel by remember(s) { mutableStateOf(s.visionModel) }
    var voiceInputEnabled by remember(s) { mutableStateOf(s.voiceInputEnabled) }
    var voiceUseMain by remember(s) { mutableStateOf(s.voiceUseMain) }
    var voiceBaseUrl by remember(s) { mutableStateOf(s.voiceBaseUrl) }
    var voiceApiKey by remember(s) { mutableStateOf(s.voiceApiKey) }
    var voiceModel by remember(s) { mutableStateOf(s.voiceModel) }
    var showKey by remember { mutableStateOf(false) }
    var showVisionKey by remember { mutableStateOf(false) }
    var showVoiceKey by remember { mutableStateOf(false) }
    var advancedOpen by remember { mutableStateOf(protocol == "custom") }
    val scope = rememberCoroutineScope()

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val file = File(context.filesDir, "xiaoman_avatar_${System.currentTimeMillis()}.img")
            context.contentResolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            }
            file.absolutePath
        }.onSuccess { path ->
            avatarPath = path
            scope.launch { container.settingsStore.edit { it[SK.AI_AVATAR_PATH] = path } }
            Toast.makeText(context, "小满的头像换好了", Toast.LENGTH_SHORT).show()
        }.onFailure {
            Toast.makeText(context, "图片没读出来，换一张试试", Toast.LENGTH_SHORT).show()
        }
    }

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notifications = granted
        if (!granted) Toast.makeText(context, "没有通知权限，后台主动消息无法提醒", Toast.LENGTH_SHORT).show()
    }

    fun input(): AiConfigInput = AiConfigInput(
        baseUrl = baseUrl,
        apiKey = apiKey,
        model = model,
        protocol = protocol,
        customEndpoint = endpoint,
        customHeaders = headers,
        customExtraBody = extraBody,
        customResponsePath = responsePath,
        temperature = temperature,
        maxReplyTokens = maxReplyTokens,
        aiNickname = aiNickname,
        contextEnabled = contextEnabled,
        extraPrompt = extraPrompt,
        proactiveEnabled = proactive,
        intervalMin = interval,
        chatterMode = chatter,
        notificationsEnabled = notifications,
        chatDataEnabled = chatDataEnabled,
        chatAutoWrite = chatAutoWrite,
        memoryAutoExtract = memoryAuto,
        memoryLevel = memoryLevel,
        maxMode = maxMode,
        visionEnabled = visionEnabled,
        visionUseMain = visionUseMain,
        visionBaseUrl = visionBaseUrl,
        visionApiKey = visionApiKey,
        visionModel = visionModel,
        voiceInputEnabled = voiceInputEnabled,
        voiceUseMain = voiceUseMain,
        voiceBaseUrl = voiceBaseUrl,
        voiceApiKey = voiceApiKey,
        voiceModel = voiceModel
    )

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding().imePadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            PageHeader(
                title = "AI 设置",
                subtitle = "用你自己的接口，朋友人设已经内置",
                onBack = onBack
            )
        }
        item {
            XiaomanCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    XiaomanAvatar(64.dp, avatarPath)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("小满的头像", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                        Text(
                            "可以换成你喜欢的图片，聊天和首页都会用它",
                            style = MaterialTheme.typography.labelSmall,
                            color = XColor.InkSecondary
                        )
                    }
                    Surface(
                        onClick = { avatarPicker.launch("image/*") },
                        shape = RoundedCornerShape(11.dp),
                        color = XColor.PineSoft
                    ) {
                        Text(
                            "换头像",
                            style = MaterialTheme.typography.labelMedium,
                            color = XColor.PineDeep,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
        item {
            XiaomanCard {
                Text("接口", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                Text("选择兼容协议，填上你的 API", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                Spacer(Modifier.height(10.dp))
                SegmentedTabs(
                    listOf("OpenAI 兼容", "完全自定义"),
                    if (protocol == "openai") "OpenAI 兼容" else "完全自定义",
                    { protocol = if (it == "OpenAI 兼容") "openai" else "custom"; advancedOpen = protocol == "custom" },
                    Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                if (protocol == "openai") {
                    OutlinedTextField(
                        value = baseUrl,
                        onValueChange = { baseUrl = it },
                        label = { Text("接口地址 Base URL") },
                        placeholder = { Text("https://api.openai.com/v1") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = endpoint,
                        onValueChange = { endpoint = it },
                        label = { Text("完整请求地址 Endpoint") },
                        placeholder = { Text("https://example.com/v1/chat/completions") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("API Key") },
                    singleLine = true,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = "显示/隐藏", tint = XColor.InkTertiary, modifier = Modifier.size(19.dp))
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = { Text("模型名称") },
                    placeholder = { Text("gpt-4o-mini / deepseek-chat …") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProviderPreset("OpenAI", "https://api.openai.com/v1", "gpt-4o-mini") { u, m -> protocol = "openai"; baseUrl = u; model = m }
                    ProviderPreset("DeepSeek", "https://api.deepseek.com", "deepseek-chat") { u, m -> protocol = "openai"; baseUrl = u; model = m }
                    ProviderPreset("Kimi", "https://api.moonshot.cn/v1", "moonshot-v1-8k") { u, m -> protocol = "openai"; baseUrl = u; model = m }
                }
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = { advancedOpen = !advancedOpen }) {
                    Text(if (advancedOpen) "收起高级设置" else "高级设置（自定义请求头 / 响应字段）")
                }
                if (advancedOpen) {
                    OutlinedTextField(
                        value = headers,
                        onValueChange = { headers = it },
                        label = { Text("自定义请求头（JSON）") },
                        placeholder = { Text("{\"api-key\":\"xxx\"}") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = extraBody,
                        onValueChange = { extraBody = it },
                        label = { Text("额外请求体（JSON，可选）") },
                        placeholder = { Text("{\"top_p\":0.9}") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = responsePath,
                        onValueChange = { responsePath = it },
                        label = { Text("回复字段路径") },
                        placeholder = { Text("choices.0.message.content") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "随机程度 ${String.format("%.2f", temperature)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = XColor.InkSecondary
                )
                Slider(
                    value = temperature,
                    onValueChange = { temperature = it },
                    valueRange = 0.1f..1.4f,
                    steps = 12
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "最大回复 token：$maxReplyTokens（最高 7000）",
                    style = MaterialTheme.typography.labelMedium,
                    color = XColor.InkSecondary
                )
                Slider(
                    value = maxReplyTokens.toFloat(),
                    onValueChange = { maxReplyTokens = it.toInt().coerceIn(100, 7000) },
                    valueRange = 100f..7000f,
                    steps = 68
                )
                if (state.testMessage != null) {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(if (state.testSuccess == true) XColor.PineSoft else XColor.DangerSoft)
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (state.testSuccess == true) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = if (state.testSuccess == true) XColor.Pine else XColor.Danger,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            state.testMessage.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.testSuccess == true) XColor.PineDeep else XColor.Danger
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { vm.save(input(), testAfter = true) },
                        enabled = !state.testing,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (state.testing) {
                            CircularProgressIndicator(Modifier.size(15.dp), strokeWidth = 2.dp, color = XColor.Pine)
                            Spacer(Modifier.width(5.dp))
                        }
                        Text(if (state.testing) "测试中…" else "测试连接", style = MaterialTheme.typography.labelLarge, color = XColor.Pine)
                    }
                    Button(
                        onClick = {
                            vm.save(input())
                            Toast.makeText(context, "AI 设置已保存", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text("保存") }
                }
            }
        }
        item {
            XiaomanCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("人设", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                    Spacer(Modifier.width(6.dp))
                    Tag("内置", XColor.PineSoft, XColor.PineDeep)
                    Spacer(Modifier.weight(1f))
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = XColor.Wheat, modifier = Modifier.size(18.dp))
                }
                Text(
                    "短、快、真，像个认识很久的朋友。会从课表、账本、饮食里自然接话，不当客服，也不列清单。",
                    style = MaterialTheme.typography.bodySmall,
                    color = XColor.InkSecondary
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = aiNickname,
                    onValueChange = { aiNickname = it.take(10) },
                    label = { Text("AI 的名字") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = extraPrompt,
                    onValueChange = { extraPrompt = it },
                    label = { Text("补充设定（可选）") },
                    placeholder = { Text("比如：说话再损一点 / 叫我阿澈") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("允许它了解你的生活数据", style = MaterialTheme.typography.bodyMedium, color = XColor.Ink)
                        Text("课表、花钱、吃了什么，用来自然聊天", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
                    }
                    PillSwitch(contextEnabled) { contextEnabled = it }
                }
            }
        }
        item {
            XiaomanCard {
                Text("主动聊天", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                Text("它会自己找话题，不用你先开口", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("开启主动聊天", style = MaterialTheme.typography.bodyMedium, color = XColor.Ink)
                        Text("最少 10 分钟一次", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
                    }
                    PillSwitch(proactive) { proactive = it }
                }
                if (proactive) {
                    Spacer(Modifier.height(8.dp))
                    Text("常规间隔", style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary)
                    Spacer(Modifier.height(5.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(10, 20, 30, 60, 120).forEach { min ->
                            ChoiceChipSmall("${min} 分钟", interval == min) { interval = min }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("话痨模式", style = MaterialTheme.typography.bodyMedium, color = XColor.Ink)
                            Text("App 打开时 3-10 分钟随机找你，随时能聊", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
                        }
                        PillSwitch(chatter) { chatter = it }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("后台通知", style = MaterialTheme.typography.bodyMedium, color = XColor.Ink)
                            Text(
                                if (NotificationUtils.canPost(context)) "已允许通知" else "需要通知权限才能提醒你",
                                style = MaterialTheme.typography.labelSmall,
                                color = XColor.InkSecondary
                            )
                        }
                        PillSwitch(notifications) { enabled ->
                            if (enabled && Build.VERSION.SDK_INT >= 33 && !NotificationUtils.canPost(context)) {
                                notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                notifications = enabled
                            }
                        }
                    }
                    Text(
                        "受系统省电限制，App 在后台时主动消息大约 15 分钟检查一次；打开 App 时按上面的频率。",
                        style = MaterialTheme.typography.labelSmall,
                        color = XColor.InkTertiary,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        }
        item {
            XiaomanCard {
                Text("识图", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                Text("可选功能；关闭后聊天不显示图片按钮", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("允许小满看图片", style = MaterialTheme.typography.bodyMedium, color = XColor.Ink)
                        Text("比如拍一道菜、拍一页笔记，让它看图说话", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
                    }
                    PillSwitch(visionEnabled) { visionEnabled = it }
                }
                if (visionEnabled) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("使用主 API 识图", style = MaterialTheme.typography.bodyMedium, color = XColor.Ink)
                            Text("关闭后可以单独填写一个支持视觉的接口", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
                        }
                        PillSwitch(visionUseMain) { visionUseMain = it }
                    }
                    if (!visionUseMain) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = visionBaseUrl,
                            onValueChange = { visionBaseUrl = it },
                            label = { Text("识图 Base URL") },
                            placeholder = { Text("https://api.example.com/v1") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = visionApiKey,
                            onValueChange = { visionApiKey = it },
                            label = { Text("识图 API Key") },
                            singleLine = true,
                            visualTransformation = if (showVisionKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showVisionKey = !showVisionKey }) {
                                    Icon(
                                        if (showVisionKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = null,
                                        tint = XColor.InkTertiary
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = visionModel,
                            onValueChange = { visionModel = it },
                            label = { Text("识图模型") },
                            placeholder = { Text("支持图片输入的模型名") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Text(
                        "识图请求会直接把图片发给你选择的接口；没有云端中转。",
                        style = MaterialTheme.typography.labelSmall,
                        color = XColor.InkTertiary,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        }
        item {
            XiaomanCard {
                Text("语音输入", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                Text(
                    "默认关闭；打开后聊天输入框才会显示麦克风",
                    style = MaterialTheme.typography.bodySmall,
                    color = XColor.InkSecondary
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("启用语音输入", style = MaterialTheme.typography.bodyMedium, color = XColor.Ink)
                        Text(
                            if (voiceInputEnabled) "麦克风已显示在聊天输入框左下角" else "不打开就不会显示麦克风",
                            style = MaterialTheme.typography.labelSmall,
                            color = XColor.InkSecondary
                        )
                    }
                    PillSwitch(voiceInputEnabled) { voiceInputEnabled = it }
                }
                if (voiceInputEnabled) {
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("使用主 API 转写", style = MaterialTheme.typography.bodyMedium, color = XColor.Ink)
                            Text("关闭后可以单独填写语音接口", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
                        }
                        PillSwitch(voiceUseMain) { voiceUseMain = it }
                    }
                    if (!voiceUseMain) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = voiceBaseUrl,
                            onValueChange = { voiceBaseUrl = it },
                            label = { Text("语音 Base URL") },
                            placeholder = { Text("https://api.example.com/v1") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = voiceApiKey,
                            onValueChange = { voiceApiKey = it },
                            label = { Text("语音 API Key") },
                            singleLine = true,
                            visualTransformation = if (showVoiceKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showVoiceKey = !showVoiceKey }) {
                                    Icon(
                                        if (showVoiceKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = null,
                                        tint = XColor.InkTertiary
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = voiceModel,
                        onValueChange = { voiceModel = it },
                        label = { Text("语音模型") },
                        placeholder = { Text("例如 whisper-1") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "需要兼容 OpenAI 的 /audio/transcriptions 接口。语音文件只会发到你填写的地址，不会经过中转。",
                        style = MaterialTheme.typography.labelSmall,
                        color = XColor.InkTertiary,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        }
        item {
            XiaomanCard {
                Text("聊天与长期记忆", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                Text("让小满把聊天内容变成可用的生活记录", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("从聊天识别生活数据", style = MaterialTheme.typography.bodyMedium, color = XColor.Ink)
                        Text("自动提取记账、饮食、停课窜课和待办", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
                    }
                    PillSwitch(chatDataEnabled) { chatDataEnabled = it }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("识别后直接写入", style = MaterialTheme.typography.bodyMedium, color = if (chatDataEnabled) XColor.Ink else XColor.InkTertiary)
                        Text(
                            if (chatAutoWrite) "聊天里整理好就直接记进对应页面" else "先给确认卡，你点头后才写入",
                            style = MaterialTheme.typography.labelSmall,
                            color = XColor.InkSecondary
                        )
                    }
                    PillSwitch(chatAutoWrite, enabled = chatDataEnabled) { chatAutoWrite = it }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("自动整理长期记忆", style = MaterialTheme.typography.bodyMedium, color = XColor.Ink)
                        Text("从聊天里提炼偏好、习惯和约定，小满不会失忆", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
                    }
                    PillSwitch(memoryAuto) { memoryAuto = it }
                }
                if (memoryAuto) {
                    Spacer(Modifier.height(8.dp))
                    Text("记忆详细程度", style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary)
                    Spacer(Modifier.height(5.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "full" to "全部写入",
                            "summary" to "大概内容",
                            "digest" to "只写小结"
                        ).forEach { (value, label) ->
                            ChoiceChipSmall(label, memoryLevel == value) { memoryLevel = value }
                        }
                    }
                    Text(
                        when (memoryLevel) {
                            "full" -> "每一段对话的原文都会进入长期记忆，最完整，也最占存储。"
                            "digest" -> "每次只写一句小结，最省空间，适合先试试。"
                            else -> "提炼关键事实和对话摘要，不存全文，比较平衡。"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = XColor.InkTertiary
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("MAX 模式 · 小满的日记", style = MaterialTheme.typography.bodyMedium, color = XColor.Ink)
                        Text("每天用聊天记录生成一篇小满的日记；之后每次聊天都会带上日记，记忆更强，但 token 消耗更大", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
                    }
                    PillSwitch(maxMode) { enabled ->
                        maxMode = enabled
                        scope.launch {
                            container.settingsStore.setBool(SK.MAX_MODE, enabled)
                            container.rescheduleWork(container.settingsStore.current())
                            if (enabled) {
                                runCatching { container.xiaomanDiaryService.generateToday(force = false) }
                            }
                        }
                    }
                }
                Text(
                    "MAX 与上面三档独立，可以同时开启；打开后会尝试补写今天的日记，首页会显示最新一篇。",
                    style = MaterialTheme.typography.labelSmall,
                    color = XColor.InkTertiary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "聊天识别会多一次小模型请求；不想用可以关掉。关掉「直接写入」后会先弹确认卡，你可以改了再写入。",
                    style = MaterialTheme.typography.labelSmall,
                    color = XColor.InkTertiary
                )
            }
        }
        item {
            XiaomanCard(background = XColor.WheatSoft.copy(alpha = 0.4f), borderColor = Color.Transparent) {
                Text("关于隐私", style = MaterialTheme.typography.labelSmall, color = XColor.WheatDeep)
                Text(
                    "API Key 只存在本机设置里。聊天时，上下文会发给你配置的接口；食物营养计算、记账、课表都在本地完成。",
                    style = MaterialTheme.typography.bodySmall,
                    color = XColor.InkSecondary
                )
            }
        }
        item {
            Button(
                onClick = {
                    vm.save(input())
                    Toast.makeText(context, "AI 与记忆设置已保存", Toast.LENGTH_SHORT).show()
                },
                colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) { Text("保存全部设置") }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ProviderPreset(
    name: String,
    url: String,
    modelName: String,
    onClick: (String, String) -> Unit
) {
    Surface(
        onClick = { onClick(url, modelName) },
        shape = RoundedCornerShape(9.dp),
        color = XColor.Surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, XColor.Line)
    ) {
        Text(
            name,
            style = MaterialTheme.typography.labelSmall,
            color = XColor.InkSecondary,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun ChoiceChipSmall(text: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(9.dp),
        color = if (selected) XColor.Pine else XColor.Surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) XColor.Pine else XColor.Line)
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) Color.White else XColor.InkSecondary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}
