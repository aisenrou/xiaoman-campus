@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.xiaoman.campus.ui.food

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.WaterDrop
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.db.SupplementLogEntity
import com.xiaoman.campus.data.model.NutrientStatus
import com.xiaoman.campus.ui.components.DailyBarChart
import com.xiaoman.campus.ui.components.MacroBar
import com.xiaoman.campus.ui.components.PageHeader
import com.xiaoman.campus.ui.components.RingProgress
import com.xiaoman.campus.ui.components.SectionTitle
import com.xiaoman.campus.ui.components.Tag
import com.xiaoman.campus.ui.components.XiaomanCard
import com.xiaoman.campus.ui.theme.XColor
import com.xiaoman.campus.ui.util.SimpleVmFactory
import kotlin.math.roundToInt

@Composable
fun BodyScreen(container: AppContainer, onBack: () -> Unit) {
    val vm: BodyViewModel = viewModel(factory = SimpleVmFactory { BodyViewModel(container) })
    val state by vm.state.collectAsStateWithLifecycle()
    var showSupplement by remember { mutableStateOf(false) }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            PageHeader(
                title = "身体",
                subtitle = "看看今天吃进去的都去哪了",
                onBack = onBack
            )
        }
        item {
            BodyHero(state)
        }
        item {
            EnoughCard(state)
        }
        item {
            SectionTitle("维生素", subtitle = "今天补到量了吗")
            Spacer(Modifier.height(8.dp))
            XiaomanCard(padding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                state.statuses.filter { it.def.group == "维生素" }.forEach { NutrientRow(it) }
            }
        }
        item {
            SectionTitle("矿物质", subtitle = "骨头、气血、代谢都靠它们")
            Spacer(Modifier.height(8.dp))
            XiaomanCard(padding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                state.statuses.filter { it.def.group == "矿物质" }.forEach { NutrientRow(it) }
            }
        }
        item {
            SectionTitle("需要注意的", subtitle = "限量项别冲过头")
            Spacer(Modifier.height(8.dp))
            XiaomanCard(padding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                state.statuses.filter { it.def.group == "注意项" }.forEach { NutrientRow(it) }
            }
        }
        item {
            SectionTitle("最近 7 天热量", subtitle = if (state.weekAverage > 0) "日均 ${state.weekAverage.toInt()} kcal" else "记录几天就能看趋势")
            Spacer(Modifier.height(8.dp))
            XiaomanCard {
                DailyBarChart(
                    values = state.weekKcal,
                    days = 7,
                    highlightDay = 7,
                    height = 90.dp
                )
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth()) {
                    state.weekLabels.forEach { label ->
                        Text(
                            label,
                            style = MaterialTheme.typography.labelSmall,
                            color = XColor.InkTertiary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
        item {
            SupplementCard(
                supplements = state.supplements,
                onAdd = { showSupplement = true },
                onDelete = vm::deleteSupplement
            )
        }
        item {
            WaterRow(state.waterMl, onAdd = vm::addWater, onReset = vm::resetWater)
        }
        item {
            XiaomanCard(background = XColor.PineSoft.copy(alpha = 0.45f), borderColor = Color.Transparent) {
                Text("小满的碎碎念", style = MaterialTheme.typography.labelMedium, color = XColor.PineDeep)
                Spacer(Modifier.height(4.dp))
                Text(
                    when {
                        state.meals.isEmpty() -> "不吃不喝是神仙，不是大学生。去记两笔。"
                        state.statuses.any { it.overLimit } -> "今天有点重口了，晚点多喝点水，别硬撑。"
                        state.nutrition.protein > 60 -> "蛋白吃得挺够，肌肉没白练。"
                        else -> "吃归吃，维生素记得关照一下。"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = XColor.Ink
                )
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
    if (showSupplement) {
        SupplementDialog(
            onDismiss = { showSupplement = false },
            onAdd = { name, dosage ->
                vm.addSupplement(name, dosage)
                showSupplement = false
            }
        )
    }
}

@Composable
private fun BodyHero(state: BodyUiState) {
    val targets = state.bodyTargets
    val ratio = (state.nutrition.kcal / targets.kcal.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)
    XiaomanCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RingProgress(ratio, 92.dp, 10.dp, if (ratio > 1f) XColor.Wheat else XColor.Pine) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${state.nutrition.kcal.toInt()}", style = MaterialTheme.typography.headlineSmall, color = XColor.Ink, fontWeight = FontWeight.Bold)
                    Text("kcal", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
                }
            }
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("今天状态", style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary)
                    Spacer(Modifier.width(6.dp))
                    Tag(
                        state.health.grade,
                        if (state.health.score >= 78) XColor.PineSoft else XColor.WheatSoft,
                        if (state.health.score >= 78) XColor.PineDeep else XColor.WheatDeep
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(state.health.headline, style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                Spacer(Modifier.height(8.dp))
                MacroBar("蛋白质", state.nutrition.protein, targets.protein, "g", XColor.Pine)
                Spacer(Modifier.height(5.dp))
                MacroBar("碳水", state.nutrition.carbs, targets.carbs, "g", XColor.Wheat)
                Spacer(Modifier.height(5.dp))
                MacroBar("脂肪", state.nutrition.fat, targets.fat, "g", XColor.Berry)
                Spacer(Modifier.height(5.dp))
                Text(
                    if (targets.hasProfile) "按你的身体档案：${targets.kcal.toInt()} kcal / 天" else "填了身高体重后，目标会按你算",
                    style = MaterialTheme.typography.labelSmall,
                    color = XColor.InkTertiary
                )
            }
        }
    }
}

@Composable
private fun EnoughCard(state: BodyUiState) {
    val reached = state.statuses.filter { !it.def.limit && it.reached }
    val over = state.statuses.filter { it.overLimit }
    XiaomanCard(
        background = if (over.isNotEmpty()) XColor.DangerSoft.copy(alpha = 0.5f) else XColor.PineSoft.copy(alpha = 0.45f),
        borderColor = Color.Transparent
    ) {
        Text(
            if (reached.isNotEmpty()) "今天已经补够了" else "营养还在路上",
            style = MaterialTheme.typography.titleSmall,
            color = XColor.Ink
        )
        Spacer(Modifier.height(7.dp))
        if (reached.isEmpty() && over.isEmpty()) {
            Text("记点吃的，我帮你看看缺什么。", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
        } else {
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                reached.take(10).forEach {
                    Tag("${it.def.label}够了", XColor.Surface.copy(alpha = 0.85f), XColor.PineDeep)
                }
                over.take(4).forEach {
                    Tag("${it.def.label}超了", XColor.DangerSoft, XColor.Danger)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                if (over.isNotEmpty()) "够了就别硬补了，超标的先收收。"
                else "补到量就行，不需要再额外吃补剂。",
                style = MaterialTheme.typography.labelSmall,
                color = XColor.InkSecondary
            )
        }
    }
}

@Composable
private fun NutrientRow(status: NutrientStatus) {
    val isDanger = status.overLimit
    val color = when {
        isDanger -> XColor.Danger
        status.reached -> XColor.Pine
        status.def.limit -> XColor.Wheat
        else -> XColor.Info
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(status.def.label, style = MaterialTheme.typography.bodyMedium, color = XColor.Ink, modifier = Modifier.weight(1f))
            Text(status.display(), style = MaterialTheme.typography.labelSmall, color = if (isDanger) XColor.Danger else XColor.InkSecondary)
            Spacer(Modifier.width(6.dp))
            Text(
                when {
                    isDanger -> "超了"
                    status.reached -> "够了"
                    status.def.limit -> "${(status.ratio * 100).toInt()}%"
                    else -> "${(status.ratio * 100).toInt()}%"
                },
                style = MaterialTheme.typography.labelSmall,
                color = color
            )
        }
        Spacer(Modifier.height(5.dp))
        Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(XColor.Track)) {
            Box(
                Modifier
                    .fillMaxWidth(status.ratio.coerceIn(0f, 1f))
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

@Composable
private fun WaterRow(waterMl: Int, onAdd: (Int) -> Unit, onReset: () -> Unit) {
    XiaomanCard(padding = PaddingValues(horizontal = 14.dp, vertical = 11.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.WaterDrop, contentDescription = null, tint = XColor.Info, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(7.dp))
            Column(Modifier.weight(1f)) {
                Text("喝水", style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary)
                Text("$waterMl / 2000 ml", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
            }
            Text(
                "+250ml",
                style = MaterialTheme.typography.labelMedium,
                color = XColor.Info,
                modifier = Modifier.clip(RoundedCornerShape(9.dp)).clickable { onAdd(250) }.padding(horizontal = 8.dp, vertical = 5.dp)
            )
            Text(
                "清零",
                style = MaterialTheme.typography.labelSmall,
                color = XColor.InkTertiary,
                modifier = Modifier.clip(RoundedCornerShape(9.dp)).clickable(onClick = onReset).padding(horizontal = 6.dp, vertical = 5.dp)
            )
        }
    }
}

@Composable
private fun SupplementCard(
    supplements: List<SupplementLogEntity>,
    onAdd: () -> Unit,
    onDelete: (SupplementLogEntity) -> Unit
) {
    XiaomanCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Medication, contentDescription = null, tint = XColor.Pine, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(7.dp))
            Column(Modifier.weight(1f)) {
                Text("补剂记录", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                Text("维生素、鱼油、钙片这些，靠食物不够时可以记一下", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
            }
            IconButton(onClick = onAdd, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Add, contentDescription = "添加补剂", tint = XColor.Pine, modifier = Modifier.size(20.dp))
            }
        }
        if (supplements.isEmpty()) {
            Text(
                "今天还没记补剂。不是必须，缺什么再补。",
                style = MaterialTheme.typography.labelSmall,
                color = XColor.InkTertiary,
                modifier = Modifier.padding(top = 8.dp)
            )
        } else {
            Spacer(Modifier.height(6.dp))
            supplements.forEachIndexed { index, item ->
                if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(XColor.Line.copy(alpha = 0.45f)))
                Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(item.name, style = MaterialTheme.typography.bodyMedium, color = XColor.Ink)
                        Text(
                            listOf(item.dosage.ifBlank { "按说明" }, formatTime(item.time)).joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = XColor.InkTertiary
                        )
                    }
                    IconButton(onClick = { onDelete(item) }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除", tint = XColor.InkTertiary, modifier = Modifier.size(17.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SupplementDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var dosage by remember { mutableStateOf("") }
    val common = listOf("维生素C", "维生素D", "复合维生素", "鱼油", "钙片", "铁剂", "褪黑素")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("记一项补剂") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("常见补剂", style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary)
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    common.forEach { item ->
                        Surface(
                            onClick = { name = item },
                            shape = RoundedCornerShape(10.dp),
                            color = if (name == item) XColor.Pine else XColor.Surface,
                            border = androidx.compose.foundation.BorderStroke(1.dp, if (name == item) XColor.Pine else XColor.Line)
                        ) {
                            Text(
                                item,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (name == item) Color.White else XColor.InkSecondary,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("补剂名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dosage,
                    onValueChange = { dosage = it },
                    label = { Text("剂量（可选）") },
                    placeholder = { Text("例如 1 片 / 2 粒") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (name.isNotBlank()) onAdd(name, dosage) },
                enabled = name.isNotBlank()
            ) { Text("记下") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

private fun formatTime(time: Long): String {
    val sdf = java.text.SimpleDateFormat("HH:mm", java.util.Locale.CHINA)
    return sdf.format(java.util.Date(time))
}
