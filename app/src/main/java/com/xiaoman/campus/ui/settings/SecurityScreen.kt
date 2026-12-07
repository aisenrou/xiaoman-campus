@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class
)
package com.xiaoman.campus.ui.settings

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.SecurityUtils
import com.xiaoman.campus.ui.components.PageHeader
import com.xiaoman.campus.ui.components.Tag
import com.xiaoman.campus.ui.components.XiaomanCard
import com.xiaoman.campus.ui.lock.PatternPad
import com.xiaoman.campus.ui.theme.XColor
import com.xiaoman.campus.ui.util.SimpleVmFactory

@Composable
fun SecurityScreen(container: AppContainer, onBack: () -> Unit) {
    val vm: SecurityViewModel = viewModel(factory = SimpleVmFactory { SecurityViewModel(container) })
    val settings by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var setupMode by remember { mutableStateOf<String?>(null) }
    var step by remember { mutableIntStateOf(1) }
    var pin by remember { mutableStateOf("") }
    var pinFirst by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }
    var patternFirst by remember { mutableStateOf<String?>(null) }
    var patternKey by remember { mutableIntStateOf(0) }
    var patternError by remember { mutableStateOf(false) }
    var verifyDisable by remember { mutableStateOf(false) }
    var verifyInput by remember { mutableStateOf("") }
    var verifyError by remember { mutableStateOf(false) }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            PageHeader(
                title = "锁屏与隐私",
                subtitle = "这些记录只属于你",
                onBack = onBack
            )
        }
        item {
            XiaomanCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(XColor.BerrySoft),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.Shield, contentDescription = null, tint = XColor.Berry) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (settings.lockEnabled) "锁屏已开启" else "锁屏未开启",
                            style = MaterialTheme.typography.titleMedium,
                            color = XColor.Ink
                        )
                        Text(
                            when {
                                !settings.lockEnabled -> "打开 App 时不需要验证"
                                settings.lockType == "pattern" -> "手势图案 · 后台 ${timeoutLabel(settings.lockTimeoutSec)}后上锁"
                                else -> "4 位数字密码 · 后台 ${timeoutLabel(settings.lockTimeoutSec)}后上锁"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = XColor.InkSecondary
                        )
                    }
                    Tag(if (settings.lockEnabled) "已保护" else "未保护", if (settings.lockEnabled) XColor.PineSoft else XColor.WheatSoft, if (settings.lockEnabled) XColor.PineDeep else XColor.WheatDeep)
                }
                if (settings.lockEnabled && setupMode == null && !verifyDisable) {
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                setupMode = settings.lockType
                                step = 1
                                pin = ""
                                pinFirst = ""
                                patternFirst = null
                                patternKey++
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text("更换密码/图案") }
                        TextButton(onClick = { verifyDisable = true; verifyInput = ""; verifyError = false }, modifier = Modifier.weight(1f)) {
                            Text("关闭锁屏", color = XColor.Danger)
                        }
                    }
                }
            }
        }

        if (settings.lockEnabled && verifyDisable) {
            item {
                XiaomanCard(background = XColor.DangerSoft.copy(alpha = 0.4f), borderColor = Color.Transparent) {
                    Text("验证后关闭锁屏", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                    Text(
                        if (settings.lockType == "pattern") "画出当前手势图案" else "输入当前 4 位密码",
                        style = MaterialTheme.typography.bodySmall,
                        color = XColor.InkSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    if (settings.lockType == "pattern") {
                        PatternPad(
                            modifier = Modifier.fillMaxWidth(0.7f),
                            error = verifyError,
                            resetKey = patternKey,
                            onComplete = { pattern ->
                                if (SecurityUtils.verify(pattern, settings.lockSalt, settings.lockHash)) {
                                    vm.disableLock()
                                    verifyDisable = false
                                    Toast.makeText(context, "锁屏已关闭", Toast.LENGTH_SHORT).show()
                                } else {
                                    verifyError = true
                                    patternKey++
                                }
                            }
                        )
                        if (verifyError) {
                            Text("图案不对", style = MaterialTheme.typography.labelSmall, color = XColor.Danger)
                        }
                    } else {
                        OutlinedTextField(
                            value = verifyInput,
                            onValueChange = { verifyInput = it.filter { c -> c.isDigit() }.take(4) },
                            label = { Text("当前密码") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (verifyError) {
                            Text("密码不对", style = MaterialTheme.typography.labelSmall, color = XColor.Danger, modifier = Modifier.padding(top = 4.dp))
                        }
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = {
                                if (SecurityUtils.verify(verifyInput, settings.lockSalt, settings.lockHash)) {
                                    vm.disableLock()
                                    verifyDisable = false
                                    Toast.makeText(context, "锁屏已关闭", Toast.LENGTH_SHORT).show()
                                } else {
                                    verifyError = true
                                }
                            },
                            enabled = verifyInput.length == 4,
                            colors = ButtonDefaults.buttonColors(containerColor = XColor.Danger),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text("验证并关闭") }
                    }
                    TextButton(onClick = { verifyDisable = false }) { Text("先不关") }
                }
            }
        }

        if (setupMode == null && !verifyDisable) {
            item {
                Text("选择一种锁屏方式", style = MaterialTheme.typography.titleSmall, color = XColor.Ink, modifier = Modifier.padding(start = 4.dp))
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LockTypeCard(
                        title = "数字密码",
                        subtitle = "4 位数字，好记",
                        icon = "🔢",
                        onClick = {
                            setupMode = "pin"; step = 1; pin = ""; pinFirst = ""; pinError = false
                        },
                        modifier = Modifier.weight(1f)
                    )
                    LockTypeCard(
                        title = "手势图案",
                        subtitle = "连 4 个点以上",
                        icon = "✋",
                        onClick = {
                            setupMode = "pattern"; step = 1; patternFirst = null; patternError = false; patternKey++
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (setupMode == "pin") {
            item {
                XiaomanCard {
                    Text("设置数字密码", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                    Text(
                        if (step == 1) "输入 4 位数字，待会再确认一次" else "再输入一次确认",
                        style = MaterialTheme.typography.bodySmall,
                        color = XColor.InkSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { pin = it.filter { c -> c.isDigit() }.take(4); pinError = false },
                        label = { Text(if (step == 1) "新密码" else "确认密码") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        isError = pinError,
                        leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, tint = XColor.InkTertiary) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (pinError) {
                        Text("两次输入不一致，再来一次", style = MaterialTheme.typography.labelSmall, color = XColor.Danger, modifier = Modifier.padding(top = 4.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextButton(onClick = { setupMode = null }) { Text("取消") }
                        Button(
                            onClick = {
                                if (pin.length != 4) return@Button
                                if (step == 1) {
                                    pinFirst = pin
                                    pin = ""
                                    step = 2
                                } else {
                                    if (pin == pinFirst) {
                                        vm.setPin(pin)
                                        setupMode = null
                                        Toast.makeText(context, "数字密码已开启", Toast.LENGTH_SHORT).show()
                                    } else {
                                        pinError = true
                                        pin = ""
                                    }
                                }
                            },
                            enabled = pin.length == 4,
                            colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text(if (step == 1) "下一步" else "开启锁屏") }
                    }
                }
            }
        }

        if (setupMode == "pattern") {
            item {
                XiaomanCard {
                    Text("设置手势图案", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                    Text(
                        if (step == 1) "连至少 4 个点，画一个图案" else "再画一次确认",
                        style = MaterialTheme.typography.bodySmall,
                        color = XColor.InkSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        PatternPad(
                            modifier = Modifier.fillMaxWidth(0.72f),
                            resetKey = patternKey,
                            error = patternError,
                            onComplete = { pattern ->
                                if (step == 1) {
                                    patternFirst = pattern
                                    patternKey++
                                    step = 2
                                    patternError = false
                                } else {
                                    if (pattern == patternFirst) {
                                        vm.setPattern(pattern)
                                        setupMode = null
                                        Toast.makeText(context, "手势图案已开启", Toast.LENGTH_SHORT).show()
                                    } else {
                                        patternError = true
                                        patternKey++
                                        step = 1
                                        patternFirst = null
                                    }
                                }
                            }
                        )
                    }
                    if (patternError) {
                        Text("两次图案不一致，重新来一次", style = MaterialTheme.typography.labelSmall, color = XColor.Danger)
                    }
                    TextButton(onClick = { setupMode = null }) { Text("取消") }
                }
            }
        }

        item {
            XiaomanCard {
                Text("后台多久后上锁", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                Text("切出去再回来时，超过这个时间就需要重新验证", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "立即", 60 to "1 分钟", 300 to "5 分钟", 900 to "15 分钟").forEach { (sec, label) ->
                        val active = settings.lockTimeoutSec == sec
                        Surface(
                            onClick = { vm.setTimeout(sec) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) XColor.Pine else XColor.Surface,
                            border = BorderStroke(1.dp, if (active) XColor.Pine else XColor.Line)
                        ) {
                            Text(label, style = MaterialTheme.typography.labelMedium, color = if (active) Color.White else XColor.InkSecondary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                        }
                    }
                }
            }
        }
        item {
            XiaomanCard(background = XColor.WheatSoft.copy(alpha = 0.4f), borderColor = Color.Transparent) {
                Text("记牢一点", style = MaterialTheme.typography.labelSmall, color = XColor.WheatDeep)
                Text(
                    "密码和图案只保存在本机，忘记后没法找回，只能清除应用数据重新开始。日记和账本建议定期备份。",
                    style = MaterialTheme.typography.bodySmall,
                    color = XColor.InkSecondary
                )
            }
        }
        item { Spacer(Modifier.height(10.dp)) }
    }
}

@Composable
private fun LockTypeCard(
    title: String,
    subtitle: String,
    icon: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = XColor.Surface,
        border = BorderStroke(1.dp, XColor.Line),
        modifier = modifier
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(icon, fontSize = 23.sp)
            Spacer(Modifier.height(6.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
        }
    }
}

private fun timeoutLabel(sec: Int): String = when (sec) {
    0 -> "立即"
    60 -> "1 分钟"
    300 -> "5 分钟"
    900 -> "15 分钟"
    else -> "${sec / 60} 分钟"
}
