package com.xiaoman.campus.ui.lock

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaoman.campus.data.AppSettings
import com.xiaoman.campus.data.DateUtils
import com.xiaoman.campus.data.SecurityUtils
import com.xiaoman.campus.ui.components.XiaomanAvatar
import com.xiaoman.campus.ui.theme.XColor
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun LockScreen(settings: AppSettings, onUnlock: () -> Unit) {
    BackHandler(enabled = true) {
        // 锁屏状态下拦截返回键，避免直接退出应用
    }
    var now by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000)
            now = LocalTime.now()
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(XColor.Paper, XColor.Cream, XColor.WheatSoft.copy(alpha = 0.65f))))
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(XColor.Pine.copy(alpha = 0.06f), size.width * 0.5f, Offset(size.width * 0.9f, size.height * 0.08f))
            drawCircle(XColor.Wheat.copy(alpha = 0.08f), size.width * 0.42f, Offset(size.width * 0.05f, size.height * 0.9f))
        }
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(36.dp))
            XiaomanAvatar(54.dp, settings.aiAvatarPath)
            Spacer(Modifier.height(10.dp))
            Text(settings.aiNickname.ifBlank { "小满" }, style = MaterialTheme.typography.titleLarge, color = XColor.Ink)
            Text("把你的一天锁好了", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
            Spacer(Modifier.height(26.dp))
            Text(
                now.format(DateTimeFormatter.ofPattern("HH:mm")),
                fontSize = 52.sp,
                lineHeight = 58.sp,
                fontWeight = FontWeight.Light,
                color = XColor.Ink
            )
            Text(
                "${DateUtils.cnDate(java.time.LocalDate.now())} · ${DateUtils.weekdayCn(java.time.LocalDate.now())}",
                style = MaterialTheme.typography.bodySmall,
                color = XColor.InkSecondary
            )
            Spacer(Modifier.height(28.dp))
            if (settings.lockType == "pattern") {
                PatternUnlock(settings, onUnlock)
            } else {
                PinUnlock(settings, onUnlock)
            }
            Spacer(Modifier.weight(1f))
            Text(
                "数据只保存在这台手机上",
                style = MaterialTheme.typography.labelSmall,
                color = XColor.InkTertiary,
                modifier = Modifier.padding(bottom = 24.dp)
            )
        }
    }
}

@Composable
private fun PinUnlock(settings: AppSettings, onUnlock: () -> Unit) {
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }

    fun verify() {
        if (input.length != 4 || checking) return
        checking = true
        if (SecurityUtils.verify(input, settings.lockSalt, settings.lockHash)) {
            onUnlock()
        } else {
            error = true
            input = ""
            checking = false
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            repeat(4) { i ->
                val filled = i < input.length
                Box(
                    Modifier
                        .size(13.dp)
                        .clip(CircleShape)
                        .background(if (filled) XColor.Pine else XColor.Track)
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            if (error) "再试一次" else "输入 4 位密码",
            style = MaterialTheme.typography.bodySmall,
            color = if (error) XColor.Danger else XColor.InkSecondary
        )
        Spacer(Modifier.height(18.dp))
        val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("", "0", "⌫"))
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                row.forEach { key ->
                    Box(
                        Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(if (key.isBlank()) Color.Transparent else XColor.Surface.copy(alpha = 0.85f))
                            .clickable(enabled = key.isNotBlank()) {
                                error = false
                                when (key) {
                                    "⌫" -> input = input.dropLast(1)
                                    else -> {
                                        if (input.length < 4) input += key
                                        if (input.length == 4) verify()
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        when (key) {
                            "⌫" -> Icon(Icons.Rounded.Backspace, contentDescription = "删除", tint = XColor.InkSecondary, modifier = Modifier.size(22.dp))
                            "" -> {}
                            else -> Text(key, fontSize = 25.sp, color = XColor.Ink, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun PatternUnlock(settings: AppSettings, onUnlock: () -> Unit) {
    var error by remember { mutableStateOf(false) }
    var resetKey by remember { mutableIntStateOf(0) }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            if (error) "图案不对，再试一次" else "画出你的手势图案",
            style = MaterialTheme.typography.bodySmall,
            color = if (error) XColor.Danger else XColor.InkSecondary
        )
        Spacer(Modifier.height(22.dp))
        PatternPad(
            modifier = Modifier.fillMaxWidth(0.72f),
            resetKey = resetKey,
            error = error,
            onComplete = { pattern ->
                if (SecurityUtils.verify(pattern, settings.lockSalt, settings.lockHash)) {
                    onUnlock()
                } else {
                    error = true
                    resetKey++
                }
            }
        )
    }
}

/**
 * 3x3 手势锁控件。onComplete 返回 "0-4-8" 形式的图案编码。
 */
@Composable
fun PatternPad(
    modifier: Modifier = Modifier,
    resetKey: Int = 0,
    error: Boolean = false,
    enabled: Boolean = true,
    onComplete: (String) -> Unit
) {
    val selected = remember(resetKey) { mutableStateListOf<Int>() }
    var cursor by remember(resetKey) { mutableStateOf<Offset?>(null) }
    val color = if (error) XColor.Danger else XColor.Pine
    val active by animateFloatAsState(if (error) 1f else 1f, label = "pattern")

    fun dotCenter(index: Int, width: Float, height: Float): Offset {
        val cellW = width / 3f
        val cellH = height / 3f
        val col = index % 3
        val row = index / 3
        return Offset(cellW * (col + 0.5f), cellH * (row + 0.5f))
    }

    val canvasModifier = modifier
        .aspectRatio(1f)
        .pointerInput(resetKey, enabled) {
            if (!enabled) return@pointerInput
            detectDragGestures(
                onDragStart = { pos ->
                    selected.clear()
                    cursor = pos
                    val center = dotCenter(0, size.width.toFloat(), size.height.toFloat())
                    val radius = size.width / 3f * 0.32f
                    for (i in 0..8) {
                        val c = dotCenter(i, size.width.toFloat(), size.height.toFloat())
                        if ((pos - c).getDistance() < radius) {
                            selected.add(i)
                            break
                        }
                    }
                },
                onDrag = { change, _ ->
                    cursor = change.position
                    val radius = size.width / 3f * 0.32f
                    for (i in 0..8) {
                        if (i in selected) continue
                        val c = dotCenter(i, size.width.toFloat(), size.height.toFloat())
                        if ((change.position - c).getDistance() < radius) {
                            selected.add(i)
                            break
                        }
                    }
                },
                onDragEnd = {
                    cursor = null
                    if (selected.size >= 4) onComplete(selected.joinToString("-")) else selected.clear()
                },
                onDragCancel = {
                    cursor = null
                    selected.clear()
                }
            )
        }

    Canvas(canvasModifier) {
        val radius = size.width / 3f * 0.10f
        val hitRadius = size.width / 3f * 0.30f
        // 连接线
        if (selected.isNotEmpty()) {
            val path = androidx.compose.ui.graphics.Path()
            val first = dotCenter(selected.first(), size.width, size.height)
            path.moveTo(first.x, first.y)
            selected.drop(1).forEach {
                val p = dotCenter(it, size.width, size.height)
                path.lineTo(p.x, p.y)
            }
            cursor?.let { path.lineTo(it.x, it.y) }
            drawPath(path, color.copy(alpha = 0.28f * active), style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round))
        }
        for (i in 0..8) {
            val c = dotCenter(i, size.width, size.height)
            val activeDot = selected.contains(i)
            drawCircle(
                color = if (activeDot) color.copy(alpha = 0.18f) else XColor.Track.copy(alpha = 0.55f),
                radius = hitRadius * 0.72f,
                center = c
            )
            drawCircle(
                color = if (activeDot) color else XColor.InkTertiary.copy(alpha = 0.55f),
                radius = radius,
                center = c
            )
            if (activeDot) {
                drawCircle(color = Color.White, radius = radius * 0.36f, center = c)
            }
        }
    }
}
