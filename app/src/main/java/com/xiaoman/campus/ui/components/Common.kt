package com.xiaoman.campus.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaoman.campus.ui.theme.XColor
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun XiaomanCard(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(18.dp),
    background: Color = XColor.Surface,
    borderColor: Color = XColor.Line.copy(alpha = 0.65f),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(XColor.cardRadius)
    val base = modifier
        .fillMaxWidth()
        .clip(shape)
        .background(background)
        .border(1.dp, borderColor, shape)
    Column(
        modifier = (if (onClick != null) base.clickable(onClick = onClick) else base).padding(padding),
        content = content
    )
}

@Composable
fun SectionTitle(
    title: String,
    subtitle: String? = null,
    action: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
            }
        }
        if (action != null) {
            Text(
                action,
                style = MaterialTheme.typography.labelMedium,
                color = XColor.Pine,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onAction?.invoke() }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
fun PageHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScopeActions = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (onBack != null) 6.dp else 0.dp, end = 0.dp, top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBackIosNew, contentDescription = "返回", tint = XColor.Ink, modifier = Modifier.size(20.dp))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = XColor.Ink)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
            }
        }
        actions()
    }
}

typealias RowScopeActions = androidx.compose.foundation.layout.RowScope.() -> Unit

@Composable
fun Tag(
    text: String,
    background: Color = XColor.PineSoft,
    color: Color = XColor.PineDeep,
    modifier: Modifier = Modifier
) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(background)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

@Composable
fun MiniDot(color: Color, size: Dp = 7.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(color))
}

@Composable
fun AmountText(
    amount: Double,
    prefix: String = "¥",
    color: Color = XColor.Ink,
    textStyle: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.headlineMedium
) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(prefix, style = MaterialTheme.typography.titleMedium, color = color, modifier = Modifier.padding(bottom = 3.dp))
        Text(
            text = com.xiaoman.campus.data.MoneyUtils.formatShort(amount),
            style = textStyle,
            color = color
        )
    }
}

@Composable
fun XiaomanAvatar(size: Dp = 46.dp, path: String = "", modifier: Modifier = Modifier) {
    val bitmap = remember(path) {
        if (path.isBlank()) null
        else runCatching { android.graphics.BitmapFactory.decodeFile(path) }.getOrNull()
    }
    if (bitmap != null) {
        androidx.compose.foundation.Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "小满头像",
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = modifier.size(size).clip(CircleShape)
        )
    } else {
        GradientOrb(size = size, modifier = modifier)
    }
}

@Composable
fun UserAvatar(size: Dp = 46.dp, path: String = "", nickname: String = "", modifier: Modifier = Modifier) {
    val bitmap = remember(path) {
        if (path.isBlank()) null
        else runCatching { android.graphics.BitmapFactory.decodeFile(path) }.getOrNull()
    }
    if (bitmap != null) {
        androidx.compose.foundation.Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "我的头像",
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = modifier.size(size).clip(CircleShape).border(1.dp, XColor.Line, CircleShape)
        )
    } else {
        val fontSize = when {
            size >= 54.dp -> 20.sp
            size >= 42.dp -> 16.sp
            else -> 12.sp
        }
        Box(
            modifier
                .size(size)
                .clip(CircleShape)
                .background(XColor.PineSoft)
                .border(1.dp, XColor.Line, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                nickname.take(1).ifBlank { "小" },
                fontSize = fontSize,
                color = XColor.Pine,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun GradientOrb(size: Dp = 46.dp, icon: ImageVector = Icons.Rounded.AutoAwesome, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(XColor.Pine, XColor.Morning, XColor.Wheat))),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.44f))
    }
}

@Composable
fun IconBadge(
    icon: ImageVector,
    tint: Color = XColor.Pine,
    background: Color = XColor.PineSoft,
    size: Dp = 40.dp
) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.34f)).background(background),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.46f))
    }
}

@Composable
fun EmptyHint(
    emoji: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.fillMaxWidth().padding(vertical = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(emoji, fontSize = 36.sp)
        Spacer(Modifier.height(10.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
        Spacer(Modifier.height(4.dp))
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary, textAlign = TextAlign.Center)
    }
}

@Composable
fun RingProgress(
    progress: Float,
    size: Dp = 76.dp,
    stroke: Dp = 8.dp,
    color: Color = XColor.Pine,
    track: Color = XColor.Track,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit = {}
) {
    val animated by animateFloatAsState(targetValue = progress.coerceIn(0f, 1f), animationSpec = tween(380), label = "ring")
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val strokePx = stroke.toPx()
            drawArc(
                color = track,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(strokePx, cap = StrokeCap.Round),
                topLeft = Offset(strokePx / 2, strokePx / 2),
                size = Size(this.size.width - strokePx, this.size.height - strokePx)
            )
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * animated,
                useCenter = false,
                style = Stroke(strokePx, cap = StrokeCap.Round),
                topLeft = Offset(strokePx / 2, strokePx / 2),
                size = Size(this.size.width - strokePx, this.size.height - strokePx)
            )
        }
        content()
    }
}

@Composable
fun DonutChart(
    data: List<Pair<String, Double>>,
    colors: List<Color>,
    modifier: Modifier = Modifier,
    size: Dp = 132.dp,
    stroke: Dp = 20.dp,
    center: @Composable () -> Unit = {}
) {
    val total = data.sumOf { it.second }.takeIf { it > 0 } ?: 1.0
    val animated by animateFloatAsState(targetValue = 1f, animationSpec = tween(420, easing = androidx.compose.animation.core.FastOutSlowInEasing), label = "donut")
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val strokePx = stroke.toPx()
            var start = -90f
            if (data.isEmpty()) {
                drawArc(
                    color = XColor.Track, startAngle = -90f, sweepAngle = 360f, useCenter = false,
                    style = Stroke(strokePx, cap = StrokeCap.Round),
                    topLeft = Offset(strokePx / 2, strokePx / 2),
                    size = Size(this.size.width - strokePx, this.size.height - strokePx)
                )
            } else {
                data.forEachIndexed { index, pair ->
                    val sweep = (pair.second / total * 360f).toFloat() * animated
                    drawArc(
                        color = colors[index % colors.size],
                        startAngle = start + 1.5f,
                        sweepAngle = (sweep - 3f).coerceAtLeast(1f),
                        useCenter = false,
                        style = Stroke(strokePx, cap = StrokeCap.Round),
                        topLeft = Offset(strokePx / 2, strokePx / 2),
                        size = Size(this.size.width - strokePx, this.size.height - strokePx)
                    )
                    start += sweep
                }
            }
        }
        center()
    }
}

@Composable
fun DailyBarChart(
    values: Map<Int, Double>,
    days: Int,
    modifier: Modifier = Modifier,
    height: Dp = 96.dp,
    color: Color = XColor.Pine,
    highlightColor: Color = XColor.Wheat,
    highlightDay: Int = -1
) {
    val maxValue = max(values.values.maxOrNull() ?: 0.0, 1.0)
    val animated by animateFloatAsState(targetValue = 1f, animationSpec = tween(380, easing = androidx.compose.animation.core.FastOutSlowInEasing), label = "bars")
    Canvas(modifier.fillMaxWidth().height(height)) {
        val gap = 3.dp.toPx()
        val barWidth = ((size.width - gap * (days - 1)) / days).coerceAtLeast(2f)
        for (i in 1..days) {
            val v = values[i] ?: 0.0
            val h = (v / maxValue * size.height * animated).toFloat().coerceAtLeast(if (v > 0) 3f else 2f)
            val x = (i - 1) * (barWidth + gap)
            drawRoundRect(
                color = if (i == highlightDay) highlightColor else if (v > 0) color.copy(alpha = 0.75f) else XColor.Track,
                topLeft = Offset(x, size.height - h),
                size = Size(barWidth, h),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth / 2, barWidth / 2)
            )
        }
    }
}

@Composable
fun MacroBar(
    label: String,
    value: Double,
    target: Double,
    unit: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    val ratio = (value / target.coerceAtLeast(0.01)).toFloat().coerceIn(0f, 1f)
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary, modifier = Modifier.weight(1f))
            Text(
                "${value.roundToInt()}/${target.roundToInt()} $unit",
                style = MaterialTheme.typography.labelSmall,
                color = XColor.InkTertiary
            )
        }
        Spacer(Modifier.height(5.dp))
        Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(XColor.Track)) {
            Box(
                Modifier
                    .fillMaxWidth(ratio)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

@Composable
fun SegmentedTabs(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(XColor.Track.copy(alpha = 0.6f))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        options.forEach { option ->
            val active = option == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (active) XColor.Surface else Color.Transparent)
                    .clickable { onSelect(option) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    option,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (active) XColor.Ink else XColor.InkSecondary
                )
            }
        }
    }
}

@Composable
fun SettingRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTint: Color = XColor.Pine,
    iconBg: Color = XColor.PineSoft,
    trailing: @Composable () -> Unit = {},
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(vertical = 11.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            IconBadge(icon, iconTint, iconBg, 36.dp)
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = XColor.Ink)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
            }
        }
        trailing()
    }
}

@Composable
fun DividerLine(modifier: Modifier = Modifier, color: Color = XColor.Line) {
    Box(modifier.fillMaxWidth().height(1.dp).background(color.copy(alpha = 0.7f)))
}

@Composable
fun TypingDots() {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf(0, 1, 2).forEach { i ->
            val alpha = listOf(0.35f, 0.65f, 1f)[i]
            Box(
                Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(XColor.InkSecondary.copy(alpha = alpha))
            )
        }
    }
}

@Composable
fun SoftButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    container: Color = XColor.PineSoft,
    contentColor: Color = XColor.PineDeep
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        color = container,
        contentColor = contentColor,
        modifier = modifier
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp)
        )
    }
}

@Composable
fun PillSwitch(
    checked: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    androidx.compose.material3.Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        modifier = modifier,
        colors = androidx.compose.material3.SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = XColor.Pine,
            uncheckedThumbColor = Color.White,
            uncheckedTrackColor = XColor.Track,
            uncheckedBorderColor = XColor.Line
        )
    )
}

@Composable
fun CrossfadeNumber(value: String, style: androidx.compose.ui.text.TextStyle) {
    Crossfade(targetState = value, animationSpec = tween(160), label = "number") { v ->
        Text(v, style = style, color = XColor.Ink, fontWeight = FontWeight.SemiBold)
    }
}
