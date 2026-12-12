package com.xiaoman.campus.ui.onboarding

import android.app.Activity
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.DateUtils
import com.xiaoman.campus.data.SK
import com.xiaoman.campus.data.schedule.ScheduleParsers
import com.xiaoman.campus.data.weather.CityOption
import com.xiaoman.campus.ui.components.PillSwitch
import com.xiaoman.campus.ui.components.XiaomanAvatar
import com.xiaoman.campus.ui.components.XiaomanCard
import com.xiaoman.campus.ui.schedule.EduWebActivity
import com.xiaoman.campus.ui.theme.XColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun OnboardingScreen(container: AppContainer, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    var step by remember { mutableIntStateOf(0) }
    val totalSteps = 7

    var name by remember { mutableStateOf("") }
    var height by remember { mutableStateOf("") }
    var weight by remember { mutableStateOf("") }
    var age by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf("male") }
    var activity by remember { mutableStateOf("moderate") }

    var cityQuery by remember { mutableStateOf("") }
    var cityResults by remember { mutableStateOf<List<CityOption>>(emptyList()) }
    var selectedCity by remember { mutableStateOf<CityOption?>(null) }
    var citySearching by remember { mutableStateOf(false) }

    var semesterStart by remember { mutableStateOf(DateUtils.semesterStartDefault()) }
    var scheduleMessage by remember { mutableStateOf<String?>(null) }
    var scheduleImported by remember { mutableStateOf(0) }

    var aiBaseUrl by remember { mutableStateOf("https://api.deepseek.com/v1") }
    var aiKey by remember { mutableStateOf("") }
    var aiModel by remember { mutableStateOf("deepseek-chat") }
    var visionEnabled by remember { mutableStateOf(true) }

    var memoryLevel by remember { mutableStateOf("summary") }
    var maxMode by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }

    val schedulePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                val fileName = uri.lastPathSegment ?: "课表.txt"
                val result = ScheduleParsers.parse(text, fileName, semesterStart.ifBlank { DateUtils.semesterStartDefault() })
                if (result.courses.isEmpty()) {
                    scheduleMessage = "没有识别出课程：${result.warnings.firstOrNull() ?: "换个文件试试"}"
                } else {
                    container.scheduleRepository.importCourses(result, replace = true)
                    scheduleImported = result.courses.size
                    scheduleMessage = "已导入 ${result.courses.size} 门课，之后可在课表里核对老师和教室"
                }
            }.onFailure { scheduleMessage = "读取失败：${it.message?.take(80)}" }
        }
    }

    val eduLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val html = result.data?.getStringExtra("html").orEmpty()
        if (html.isBlank()) {
            scheduleMessage = "没读到教务页面，请登录后打开课表页再试一次"
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            val parsed = withContext(Dispatchers.IO) {
                runCatching {
                    ScheduleParsers.parse(html, "edu.html", semesterStart.ifBlank { DateUtils.semesterStartDefault() })
                }.getOrNull()
            }
            if (parsed == null || parsed.courses.isEmpty()) {
                scheduleMessage = "没有识别出课程：${parsed?.warnings?.firstOrNull() ?: "可以稍后在课表里再试"}"
            } else {
                container.scheduleRepository.importCourses(parsed, replace = true)
                scheduleImported = parsed.courses.size
                scheduleMessage = "已从教务系统导入 ${parsed.courses.size} 门课"
            }
        }
    }

    fun searchCity() {
        if (citySearching) return
        scope.launch {
            citySearching = true
            cityResults = runCatching { container.weatherRepository.searchCities(cityQuery) }.getOrDefault(emptyList())
            citySearching = false
        }
    }

    fun finish() {
        if (saving) return
        saving = true
        scope.launch {
            val h = height.toDoubleOrNull()
            val w = weight.toDoubleOrNull()
            val a = age.toIntOrNull()
            container.settingsStore.edit { p ->
                p[SK.USER_NICKNAME] = name.ifBlank { "同学" }.take(20)
                if (h != null) p[SK.HEIGHT_CM] = h
                if (w != null) p[SK.WEIGHT_KG] = w
                if (a != null) p[SK.AGE] = a
                p[SK.GENDER] = gender
                p[SK.ACTIVITY_LEVEL] = activity
                if (semesterStart.isNotBlank()) p[SK.SEMESTER_START] = semesterStart
                if (aiKey.isNotBlank()) {
                    p[SK.AI_API_KEY] = aiKey.trim()
                    p[SK.AI_BASE_URL] = aiBaseUrl.trim()
                    p[SK.AI_MODEL] = aiModel.trim()
                    p[SK.AI_PROTOCOL] = "openai"
                }
                p[SK.VISION_ENABLED] = visionEnabled
                p[SK.MEMORY_AUTO] = true
                p[SK.MEMORY_LEVEL] = memoryLevel
                p[SK.MAX_MODE] = maxMode
                p[SK.ONBOARDED] = true
            }
            val city = selectedCity ?: if (cityQuery.isNotBlank()) {
                // 用户可能只输入了城市名没点搜索结果，这里再按文字兜底解析一次。
                runCatching { container.weatherRepository.searchCities(cityQuery).firstOrNull() }.getOrNull()
            } else null
            if (city != null) {
                runCatching { container.weatherRepository.setCity(city.name, city.latitude, city.longitude) }
                // 引导页写完后立刻拉一次天气，主页不用等下次启动才更新。
                runCatching { container.weatherRepository.ensureFresh() }
            }
            if (h != null && w != null && h >= 100 && w >= 25) {
                runCatching { container.bodyMetricsRepository.add(h, w, "首次引导") }
            }
            container.rescheduleWork(container.settingsStore.current())
            Toast.makeText(context, "设置好了，开始用小满吧", Toast.LENGTH_SHORT).show()
            onDone()
        }
    }

    Surface(Modifier.fillMaxSize(), color = XColor.Cream) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().imePadding().padding(horizontal = 20.dp)
        ) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                XiaomanAvatar(40.dp)
                Spacer(Modifier.size(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("认识一下小满", style = MaterialTheme.typography.titleLarge, color = XColor.Ink, fontWeight = FontWeight.SemiBold)
                    Text("${step + 1} / $totalSteps · 大概两分钟", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
                }
                TextButton(onClick = {
                    scope.launch {
                        container.settingsStore.edit { it[SK.ONBOARDED] = true }
                        onDone()
                    }
                }) { Text("先跳过", color = XColor.InkTertiary) }
            }
            LinearProgressIndicator(
                progress = { (step + 1).toFloat() / totalSteps },
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(4.dp).clip(RoundedCornerShape(4.dp)),
                color = XColor.Pine,
                trackColor = XColor.Track
            )
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (step) {
                    0 -> WelcomeStep(name, { name = it })
                    1 -> BodyStep(height, weight, age, gender, activity, { height = it }, { weight = it }, { age = it }, { gender = it }, { activity = it })
                    2 -> CityStep(cityQuery, { cityQuery = it }, cityResults, citySearching, selectedCity, { searchCity() }) { selectedCity = it; cityQuery = it.name }
                    3 -> ScheduleStep(
                        semesterStart, { semesterStart = it }, scheduleMessage, scheduleImported,
                        onPickFile = { schedulePicker.launch("*/*") },
                        onEduLogin = { eduLauncher.launch(Intent(context, EduWebActivity::class.java)) }
                    )
                    4 -> DeepSeekGuideStep { uriHandler.openUri("https://platform.deepseek.com") }
                    5 -> AiStep(
                        aiBaseUrl, aiKey, aiModel, visionEnabled,
                        { aiBaseUrl = it }, { aiKey = it }, { aiModel = it }, { visionEnabled = it }
                    ) {
                        aiBaseUrl = "https://api.deepseek.com/v1"
                        aiModel = "deepseek-chat"
                    }
                    6 -> MemoryStep(memoryLevel, { memoryLevel = it }, maxMode, { maxMode = it })
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(bottom = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (step > 0) {
                    OutlinedButton(
                        onClick = { step-- },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.ArrowBackIosNew, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.size(5.dp))
                        Text("上一步")
                    }
                }
                Button(
                    onClick = {
                        if (step >= 6) finish()
                        else if (step == 3 && semesterStart.isBlank()) {
                            Toast.makeText(context, "先填一下开学日期，或者稍后去课表设置", Toast.LENGTH_SHORT).show()
                        } else {
                            step++
                        }
                    },
                    enabled = !saving,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine),
                    modifier = Modifier.weight(1.2f)
                ) {
                    Text(
                        when {
                            step >= 6 -> "开始用小满"
                            step == 3 && scheduleImported == 0 -> "稍后导入课表"
                            step == 5 && aiKey.isBlank() -> "暂不设置 AI"
                            else -> "继续"
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun StepIcon(icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Surface(shape = RoundedCornerShape(15.dp), color = XColor.PineSoft) {
        Icon(icon, contentDescription = null, tint = XColor.Pine, modifier = Modifier.padding(13.dp))
    }
}

@Composable
private fun StepTitle(title: String, subtitle: String) {
    Text(title, style = MaterialTheme.typography.headlineSmall, color = XColor.Ink)
    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
}

@Composable
private fun WelcomeStep(name: String, onName: (String) -> Unit) {
    XiaomanCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StepIcon(Icons.Rounded.AutoAwesome)
            Spacer(Modifier.size(12.dp))
            Column {
                Text("你好，我是小满", style = MaterialTheme.typography.titleLarge, color = XColor.Ink)
                Text("不是工具人，是尽量记得你的朋友", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
            }
        }
        Spacer(Modifier.height(12.dp))
        StepTitle("先告诉我，你希望我怎么叫你？", "只保存在这台手机里，你想改随时可以在设置里改。")
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { onName(it.take(20)) },
            label = { Text("你的名字 / 昵称") },
            placeholder = { Text("例如：小林") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        Text("接下来我会问几个很简单的问题，不会一次塞满一整页。", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
    }
}

@Composable
private fun BodyStep(
    height: String, weight: String, age: String, gender: String, activity: String,
    onHeight: (String) -> Unit, onWeight: (String) -> Unit, onAge: (String) -> Unit,
    onGender: (String) -> Unit, onActivity: (String) -> Unit
) {
    XiaomanCard {
        StepTitle("让营养目标更像你", "身高、体重、年龄、性别和活动量用来估算每天的热量和营养素。")
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = height, onValueChange = { onHeight(it.filter(Char::isDigit).take(3)) },
                label = { Text("身高 cm") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = weight, onValueChange = { onWeight(it.filter { c -> c.isDigit() || c == '.' }.take(5)) },
                label = { Text("体重 kg") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = age, onValueChange = { onAge(it.filter(Char::isDigit).take(2)) },
            label = { Text("年龄") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Text("性别", style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("male" to "男", "female" to "女").forEach { (key, label) ->
                Surface(
                    onClick = { onGender(key) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (gender == key) XColor.Pine else XColor.Surface,
                    border = BorderStroke(1.dp, if (gender == key) XColor.Pine else XColor.Line)
                ) {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = if (gender == key) Color.White else XColor.InkSecondary, modifier = Modifier.padding(horizontal = 18.dp, vertical = 7.dp))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("日常活动量", style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("low" to "久坐", "moderate" to "正常", "high" to "运动多").forEach { (key, label) ->
                Surface(
                    onClick = { onActivity(key) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (activity == key) XColor.Pine else XColor.Surface,
                    border = BorderStroke(1.dp, if (activity == key) XColor.Pine else XColor.Line)
                ) {
                    Text(label, style = MaterialTheme.typography.labelSmall, color = if (activity == key) Color.White else XColor.InkSecondary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("不方便填可以跳过，之后在饮食页的身体档案里补。", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
    }
}

@Composable
private fun CityStep(
    query: String, onQuery: (String) -> Unit, results: List<CityOption>, searching: Boolean,
    selected: CityOption?, onSearch: () -> Unit, onSelect: (CityOption) -> Unit
) {
    XiaomanCard {
        StepTitle("你现在大概在哪座城市？", "只用来取天气和提醒带伞，不读取手机定位。")
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query, onValueChange = onQuery,
                label = { Text("城市") }, placeholder = { Text("例如：杭州") },
                singleLine = true, modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.size(8.dp))
            Button(
                onClick = onSearch, enabled = !searching,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine)
            ) { Text(if (searching) "…" else "搜索") }
        }
        if (selected != null) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Place, contentDescription = null, tint = XColor.Pine, modifier = Modifier.size(17.dp))
                Text("已选：${selected.name}", style = MaterialTheme.typography.bodySmall, color = XColor.Ink)
            }
        }
        if (results.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            results.take(6).forEach { city ->
                Surface(
                    onClick = { onSelect(city) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected?.name == city.name) XColor.PineSoft else XColor.Surface,
                    border = BorderStroke(1.dp, XColor.Line),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                ) {
                    Text(city.name, style = MaterialTheme.typography.bodySmall, color = XColor.Ink, modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("也可以先跳过，在天气页再选。", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
    }
}

@Composable
private fun ScheduleStep(
    semesterStart: String, onSemesterStart: (String) -> Unit,
    message: String?, imported: Int, onPickFile: () -> Unit, onEduLogin: () -> Unit
) {
    XiaomanCard {
        StepTitle("把课表带进来", "直接登录教务系统导入，也可以选 ICS / 文本课表；之后都能在课表里核对。")
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = semesterStart,
            onValueChange = onSemesterStart,
            label = { Text("开学日期（可选）") },
            placeholder = { Text("YYYY-MM-DD") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = onEduLogin,
            shape = RoundedCornerShape(13.dp),
            colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.School, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.size(6.dp))
            Text("登录教务系统导入")
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = onPickFile,
            shape = RoundedCornerShape(13.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.size(6.dp))
            Text(if (imported > 0) "重新导入课表文件" else "选择 ICS / 文本课表")
        }
        message?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, style = MaterialTheme.typography.labelSmall, color = if (imported > 0) XColor.PineDeep else XColor.WheatDeep)
        }
        Spacer(Modifier.height(8.dp))
        Text("登录后打开课表页面，点右上角「读取课表」就会自动带回来。", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
    }
}

@Composable
private fun AiStep(
    baseUrl: String, key: String, model: String, visionEnabled: Boolean,
    onBaseUrl: (String) -> Unit, onKey: (String) -> Unit, onModel: (String) -> Unit,
    onVision: (Boolean) -> Unit,
    onDeepSeekDefaults: () -> Unit
) {
    XiaomanCard {
        StepTitle("要不要现在接上 AI？", "可以跳过。没有 AI 也能记账、看课表、记饮食；接上后小满才会聊天、识图和整理记忆。")
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("使用 DeepSeek 默认值", style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary, modifier = Modifier.weight(1f))
            TextButton(onClick = onDeepSeekDefaults) { Text("填入") }
        }
        OutlinedTextField(
            value = baseUrl, onValueChange = onBaseUrl,
            label = { Text("Base URL") }, singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(7.dp))
        OutlinedTextField(
            value = key, onValueChange = onKey,
            label = { Text("API Key（可选）") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            placeholder = { Text("sk-...") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(7.dp))
        OutlinedTextField(
            value = model, onValueChange = onModel,
            label = { Text("模型名") }, singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        Surface(shape = RoundedCornerShape(14.dp), color = XColor.PineSoft.copy(alpha = 0.6f)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("开启识图", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                    Text(
                        "可以发食物、账单和课表截图给小满识别；需要上面填好 API Key。之后也能在设置里开关。",
                        style = MaterialTheme.typography.labelSmall,
                        color = XColor.InkSecondary
                    )
                }
                Spacer(Modifier.width(8.dp))
                PillSwitch(visionEnabled) { onVision(it) }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("软件不强制 DeepSeek；任何 OpenAI 兼容接口都可以。Key 只保存在本机。", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
    }
}

@Composable
private fun DeepSeekGuideStep(onOpen: () -> Unit) {
    XiaomanCard {
        StepTitle("怎么申请 DeepSeek API", "不强制使用。只是如果你不知道从哪里开始，可以按这个顺序。")
        Spacer(Modifier.height(10.dp))
        GuideLine("1", "打开 platform.deepseek.com，注册并登录。")
        GuideLine("2", "按需充值或领取可用额度；API 和网页聊天是两套计费。")
        GuideLine("3", "进入 API Keys，创建一个 Key，复制以 sk- 开头的字符串。")
        GuideLine("4", "回到小满：Base URL 填 https://api.deepseek.com/v1，模型填 deepseek-chat，粘贴 Key。")
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = onOpen,
            shape = RoundedCornerShape(13.dp),
            colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine),
            modifier = Modifier.fillMaxWidth()
        ) { Text("打开 DeepSeek 平台") }
        Spacer(Modifier.height(6.dp))
        Text("看完后下一步可以填 Key，也可以直接选「暂不设置 AI」。", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
    }
}

@Composable
private fun GuideLine(index: String, text: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
        Surface(shape = RoundedCornerShape(8.dp), color = XColor.PineSoft) {
            Text(index, style = MaterialTheme.typography.labelMedium, color = XColor.PineDeep, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
        }
        Spacer(Modifier.size(8.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
    }
}

@Composable
private fun MemoryStep(level: String, onLevel: (String) -> Unit, maxMode: Boolean, onMax: (Boolean) -> Unit) {
    XiaomanCard {
        StepTitle("小满该记住多少？", "可以随时改。全部写入最完整，只写小结最省空间。")
        Spacer(Modifier.height(8.dp))
        listOf(
            "full" to "全部写入 · 每段对话原文都留下",
            "summary" to "大概内容 · 提炼事实和摘要（推荐）",
            "digest" to "只写小结 · 每次只留一句"
        ).forEach { (key, label) ->
            Surface(
                onClick = { onLevel(key) },
                shape = RoundedCornerShape(12.dp),
                color = if (level == key) XColor.PineSoft else XColor.Surface,
                border = BorderStroke(1.dp, if (level == key) XColor.Pine else XColor.Line),
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
            ) {
                Row(Modifier.padding(horizontal = 11.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, style = MaterialTheme.typography.bodySmall, color = XColor.Ink, modifier = Modifier.weight(1f))
                    if (level == key) Icon(Icons.Rounded.Check, contentDescription = null, tint = XColor.Pine, modifier = Modifier.size(17.dp))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("MAX 模式 · 小满的日记", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                Text("每天写一篇日记，之后聊天会带上它。会多花一些 token。推荐打开。", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
            }
            PillSwitch(maxMode) { onMax(it) }
        }
        Spacer(Modifier.height(10.dp))
        Text("准备好了就点下面。所有内容只保存在本机，AI 只走你填写的接口。", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
    }
}
