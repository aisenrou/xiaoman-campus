package com.xiaoman.campus.ui.settings

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.health.HealthSnapshot
import com.xiaoman.campus.ui.components.DividerLine
import com.xiaoman.campus.ui.components.PageHeader
import com.xiaoman.campus.ui.components.Tag
import com.xiaoman.campus.ui.components.XiaomanCard
import com.xiaoman.campus.ui.theme.XColor
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min

private data class HealthVendor(val name: String, val packages: List<String>, val hint: String)

private val healthVendors = listOf(
    HealthVendor(
        "小米运动健康",
        listOf("com.mi.health", "com.xiaomi.hm.health"),
        "我的 → 三方数据管理；如果里面没有 Health Connect，说明当前版本不支持，用下面的截图识别"
    ),
    HealthVendor(
        "华为运动健康",
        listOf("com.huawei.health"),
        "多数版本不写入 Health Connect；可以用截图识别或手动填写"
    ),
    HealthVendor(
        "OPPO 健康",
        listOf("com.oplus.health", "com.coloros.healthcheck"),
        "我的 → 设置 → 数据共享 → Health Connect"
    ),
    HealthVendor(
        "Google Fit / 小米健身",
        listOf("com.google.android.apps.fitness", "com.xiaomi.hm.health"),
        "设置里打开 Google Health Connect 同步"
    )
)

private val HEALTH_VISION_SYSTEM = """
你是健康数据提取器。只输出一个 JSON 对象，不要 markdown，不要解释。
从用户发来的运动健康 App 截图里读取：
{"steps":0,"sleepMinutes":0,"spo2Avg":0,"spo2Min":0,"heartRateAvg":0,"heartRateMin":0,"heartRateMax":0,"distanceKm":0,"activeCalories":0,"respiratoryRate":0}
- steps：步数
- sleepMinutes：睡眠时长，换算成分钟（例如 7 小时 20 分填 440）
- spo2Avg / spo2Min：平均血氧、最低血氧（百分数，例如 97）
- heartRateAvg / heartRateMin / heartRateMax：心率
- distanceKm：距离公里
- activeCalories：活动消耗千卡
- respiratoryRate：呼吸频率
截图里没有的项目填 0，不要编造。
""".trimIndent()

@Composable
fun HealthScreen(container: AppContainer, onBack: () -> Unit, onOpenChat: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = container.healthRepository
    val status = remember { repository.status() }
    val available = status == HealthConnectClient.SDK_AVAILABLE
    var granted by remember { mutableStateOf(false) }
    var snapshot by remember { mutableStateOf<HealthSnapshot?>(null) }
    var manual by remember { mutableStateOf<HealthSnapshot?>(null) }
    var loading by remember { mutableStateOf(false) }
    var recognizing by remember { mutableStateOf(false) }
    var showManual by remember { mutableStateOf(false) }

    suspend fun reload() {
        loading = true
        granted = if (available) repository.hasPermissions() else false
        snapshot = if (granted) repository.snapshotOrNull() else null
        manual = repository.manualSnapshot()
        loading = false
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) {
        scope.launch { reload() }
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            recognizing = true
            runCatching {
                val bitmap = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                    ?: error("图片读不出来")
                val maxSide = 1280
                val scale = minOf(1f, maxSide.toFloat() / max(bitmap.width, bitmap.height))
                val scaled = if (scale < 1f) {
                    Bitmap.createScaledBitmap(
                        bitmap,
                        (bitmap.width * scale).toInt().coerceAtLeast(1),
                        (bitmap.height * scale).toInt().coerceAtLeast(1),
                        true
                    )
                } else bitmap
                val bos = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, 82, bos)
                val dataUrl = "data:image/jpeg;base64," + Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP)
                val raw = container.aiClient.visionChat(
                    imageDataUrl = dataUrl,
                    prompt = "读取这张健康 App 截图里的步数、睡眠、血氧、心率等数据。",
                    system = HEALTH_VISION_SYSTEM,
                    temperature = 0.1f,
                    maxTokens = 600
                ).getOrThrow()
                parseHealthJson(raw)
            }.onSuccess { result ->
                if (result.hasAny) {
                    repository.saveManualSnapshot(result)
                    manual = result
                    Toast.makeText(context, "识别好了，小满已经记住这组数据", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "截图里没识别到可用的健康数据", Toast.LENGTH_LONG).show()
                }
            }.onFailure {
                Toast.makeText(context, "识别失败：${it.message?.take(60) ?: "再试一张"}", Toast.LENGTH_LONG).show()
            }
            recognizing = false
        }
    }

    LaunchedEffect(available) { reload() }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader(
                title = "健康数据（实验）",
                subtitle = "实验功能 · 目前多数小米/华为机型无法正常读取",
                onBack = onBack
            )
        }
        item {
            XiaomanCard(background = XColor.DangerSoft.copy(alpha = 0.65f), borderColor = XColor.Danger.copy(alpha = 0.2f)) {
                Text("⚠️ 目前该功能无法正常使用", style = MaterialTheme.typography.titleSmall, color = XColor.Danger)
                Spacer(Modifier.height(4.dp))
                Text(
                    "中国版小米运动健康、华为运动健康大多没有 Health Connect 入口，系统里读不到步数、睡眠、血氧等数据。这里只是保留给开发者或想折腾的人测试，正常使用请忽略。",
                    style = MaterialTheme.typography.bodySmall,
                    color = XColor.InkSecondary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "下面仍保留截图识别和手动填写，想试的人可以自己填；这些数据只保存在本机。",
                    style = MaterialTheme.typography.labelSmall,
                    color = XColor.InkTertiary
                )
            }
        }
        item {
            XiaomanCard(background = XColor.PineSoft.copy(alpha = 0.4f), borderColor = Color.Transparent) {
                Text("数据从哪来", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                Spacer(Modifier.height(4.dp))
                Text(
                    "优先通过系统 Health Connect 读取。中国版小米运动健康、华为运动健康经常没有 Health Connect 入口，找不到也没关系，可以直接把它们的健康页面截图发给小满识别。",
                    style = MaterialTheme.typography.bodySmall,
                    color = XColor.InkSecondary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "数据只在本机；只有你和小满聊天时，才会随上下文发送到你自己的 AI 接口。",
                    style = MaterialTheme.typography.labelSmall,
                    color = XColor.InkTertiary
                )
            }
        }
        if (!available) {
            item {
                XiaomanCard {
                    Text("这台手机还没有 Health Connect", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (status == HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED)
                            "系统里的 Health Connect 需要更新后才能读取数据。也可以先用下面的截图识别。"
                        else "Android 13 及以下需要安装 Health Connect；Android 14 以上一般已内置。也可以先用下面的截图识别。",
                        style = MaterialTheme.typography.bodySmall,
                        color = XColor.InkSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.google.android.apps.healthdata"))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }.onFailure {
                                Toast.makeText(context, "打不开应用商店，请手动搜索 Health Connect", Toast.LENGTH_LONG).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine),
                        shape = RoundedCornerShape(13.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("去安装 / 更新 Health Connect") }
                }
            }
        } else {
            item {
                XiaomanCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.FavoriteBorder, contentDescription = null, tint = XColor.Pine)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Health Connect 权限", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                            Text(
                                if (granted) "已连接，小满聊天时会自动参考" else "还没有授权，点下面允许读取",
                                style = MaterialTheme.typography.bodySmall,
                                color = XColor.InkSecondary
                            )
                        }
                        Tag(
                            if (granted) "已连接" else "未连接",
                            if (granted) XColor.PineSoft else XColor.Track,
                            if (granted) XColor.PineDeep else XColor.InkSecondary
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { permissionLauncher.launch(repository.permissions) },
                        colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine),
                        shape = RoundedCornerShape(13.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (granted) "重新选择授权" else "连接健康数据") }
                    if (granted) {
                        TextButton(onClick = { scope.launch { reload() } }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(15.dp), tint = XColor.Pine)
                            Spacer(Modifier.width(5.dp))
                            Text(if (loading) "读取中…" else "刷新数据")
                        }
                    }
                }
            }
            if (granted) {
                item {
                    XiaomanCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("最近 24 小时", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                            Spacer(Modifier.weight(1f))
                            if (loading) {
                                CircularProgressIndicator(Modifier.size(14.dp), color = XColor.Pine, strokeWidth = 2.dp)
                            } else {
                                Text("已读取", style = MaterialTheme.typography.labelSmall, color = XColor.Pine)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        val data = snapshot
                        if (data == null || !data.hasAny) {
                            Text(
                                "暂时没有读到数据。先去健康 App 里确认已经同步到 Health Connect，再回来刷新；也可以直接用下面的截图识别。",
                                style = MaterialTheme.typography.bodySmall,
                                color = XColor.InkSecondary
                            )
                        } else {
                            HealthMetrics(data)
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = onOpenChat,
                                colors = ButtonDefaults.buttonColors(containerColor = XColor.PineSoft, contentColor = XColor.PineDeep),
                                shape = RoundedCornerShape(13.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("去和小满聊聊今天的身体状态") }
                        }
                    }
                }
            }
        }
        item {
            XiaomanCard {
                Text("小米 / 华为找不到入口？", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                Spacer(Modifier.height(4.dp))
                Text(
                    "直接截图小米运动健康、华为运动健康里的「今日步数 / 睡眠 / 心率」页面，发给小满识别。识别结果会保存在本机，和 Health Connect 一样进入聊天上下文。",
                    style = MaterialTheme.typography.bodySmall,
                    color = XColor.InkSecondary
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { imagePicker.launch("image/*") },
                        enabled = !recognizing,
                        colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine),
                        shape = RoundedCornerShape(13.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (recognizing) {
                            CircularProgressIndicator(Modifier.size(15.dp), color = Color.White, strokeWidth = 2.dp)
                            Spacer(Modifier.width(6.dp))
                            Text("识别中…")
                        } else {
                            Icon(Icons.Rounded.Screenshot, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("截图识别")
                        }
                    }
                    OutlinedButton(
                        onClick = { showManual = true },
                        shape = RoundedCornerShape(13.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text("手动填写") }
                }
                val saved = manual
                if (saved != null && saved.hasAny) {
                    Spacer(Modifier.height(10.dp))
                    DividerLine()
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "已保存的补充数据 · ${saved.dateLabel()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = XColor.InkTertiary
                        )
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = {
                            scope.launch {
                                repository.clearManualSnapshot()
                                manual = null
                            }
                        }) { Text("清除", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary) }
                    }
                    HealthMetrics(saved)
                }
            }
        }
        item {
            XiaomanCard {
                Text("把健康 App 接进来", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                Spacer(Modifier.height(4.dp))
                Text(
                    "小满不会破解其他 App 的私有数据。能同步就同步，不能同步就用截图或手动填写：",
                    style = MaterialTheme.typography.bodySmall,
                    color = XColor.InkSecondary
                )
                Spacer(Modifier.height(6.dp))
                healthVendors.forEach { vendor ->
                    val intent = vendor.packages.firstNotNullOfOrNull { pkg ->
                        context.packageManager.getLaunchIntentForPackage(pkg)
                    }
                    Row(Modifier.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(vendor.name, style = MaterialTheme.typography.bodyMedium, color = XColor.Ink)
                            Text(vendor.hint, style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
                        }
                        TextButton(
                            onClick = {
                                if (intent != null) {
                                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    runCatching { context.startActivity(intent) }
                                } else {
                                    Toast.makeText(context, "这台手机没装 ${vendor.name}", Toast.LENGTH_SHORT).show()
                                }
                            }
                        ) {
                            Text(
                                if (intent != null) "打开" else "未安装",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (intent != null) XColor.Pine else XColor.InkTertiary
                            )
                        }
                    }
                    DividerLine()
                }
                TextButton(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent("androidx.health.ACTION_HEALTH_CONNECT_SETTINGS")
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }.onFailure {
                            Toast.makeText(context, "打不开 Health Connect 设置", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) { Text("打开 Health Connect 设置") }
            }
        }
        item { Spacer(Modifier.height(18.dp)) }
    }

    if (showManual) {
        ManualHealthDialog(
            onDismiss = { showManual = false },
            onSave = { snapshotToSave ->
                scope.launch {
                    repository.saveManualSnapshot(snapshotToSave)
                    manual = snapshotToSave
                    showManual = false
                    Toast.makeText(context, "已保存，小满会参考这组数据", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }
}

@Composable
private fun HealthMetrics(data: HealthSnapshot) {
    HealthMetricRow("🚶", "步数", if (data.steps > 0) "${data.steps} 步" else "—")
    if (data.distanceKm > 0) {
        DividerLine()
        HealthMetricRow("📍", "距离", "%.1f 公里".format(data.distanceKm))
    }
    if (data.activeCalories > 0) {
        DividerLine()
        HealthMetricRow("🔥", "活动消耗", "${data.activeCalories.toInt()} kcal")
    }
    if (data.sleepMinutes > 0) {
        DividerLine()
        HealthMetricRow("😴", "睡眠", "${data.sleepMinutes / 60} 小时 ${data.sleepMinutes % 60} 分")
    }
    if (data.heartRateAvg > 0) {
        DividerLine()
        HealthMetricRow("❤️", "心率", "平均 ${data.heartRateAvg} · ${data.heartRateMin}-${data.heartRateMax} 次/分")
    }
    if (data.spo2Avg > 0) {
        DividerLine()
        HealthMetricRow("🫁", "血氧", "平均 ${"%.0f".format(data.spo2Avg)}% · 最低 ${"%.0f".format(data.spo2Min)}%")
    }
    if (data.respiratoryRate > 0) {
        DividerLine()
        HealthMetricRow("🌬️", "呼吸", "%.1f 次/分".format(data.respiratoryRate))
    }
}

@Composable
private fun HealthMetricRow(emoji: String, label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(emoji, fontSize = 17.sp)
        Spacer(Modifier.width(9.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = XColor.InkSecondary)
        Spacer(Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = XColor.Ink, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ManualHealthDialog(onDismiss: () -> Unit, onSave: (HealthSnapshot) -> Unit) {
    var steps by remember { mutableStateOf("") }
    var sleepHours by remember { mutableStateOf("") }
    var spo2 by remember { mutableStateOf("") }
    var heartRate by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("手动填写健康数据") },
        text = {
            Column {
                Text("填今天看到的数字，没看到的留空。", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = steps,
                    onValueChange = { steps = it.filter { c -> c.isDigit() } },
                    label = { Text("步数") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = sleepHours,
                    onValueChange = { sleepHours = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("睡眠小时数，例如 7.5") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = spo2,
                    onValueChange = { spo2 = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("平均血氧 %") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = heartRate,
                    onValueChange = { heartRate = it.filter { c -> c.isDigit() } },
                    label = { Text("平均心率") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val hours = sleepHours.toDoubleOrNull() ?: 0.0
                    onSave(
                        HealthSnapshot(
                            steps = steps.toLongOrNull() ?: 0,
                            sleepMinutes = (hours * 60).toInt().coerceAtLeast(0),
                            spo2Avg = spo2.toDoubleOrNull() ?: 0.0,
                            heartRateAvg = heartRate.toIntOrNull() ?: 0,
                            source = "manual"
                        )
                    )
                }
            ) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

private fun parseHealthJson(raw: String): HealthSnapshot {
    var text = raw.trim()
    if (text.startsWith("```")) {
        text = text.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
    }
    val start = text.indexOf('{')
    val end = text.lastIndexOf('}')
    if (start < 0 || end <= start) return HealthSnapshot(source = "manual")
    val o = JSONObject(text.substring(start, end + 1))
    return HealthSnapshot(
        steps = o.optLong("steps", 0),
        sleepMinutes = o.optInt("sleepMinutes", 0),
        spo2Avg = o.optDouble("spo2Avg", 0.0),
        spo2Min = o.optDouble("spo2Min", 0.0),
        heartRateAvg = o.optInt("heartRateAvg", 0),
        heartRateMin = o.optInt("heartRateMin", 0),
        heartRateMax = o.optInt("heartRateMax", 0),
        distanceKm = o.optDouble("distanceKm", 0.0),
        activeCalories = o.optDouble("activeCalories", 0.0),
        respiratoryRate = o.optDouble("respiratoryRate", 0.0),
        source = "manual"
    )
}
