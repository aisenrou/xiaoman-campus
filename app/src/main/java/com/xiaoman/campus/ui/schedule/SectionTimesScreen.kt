package com.xiaoman.campus.ui.schedule

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.SK
import com.xiaoman.campus.data.schedule.SectionTime
import com.xiaoman.campus.data.schedule.SectionTimes
import com.xiaoman.campus.data.schedule.SpecialPeriod
import com.xiaoman.campus.ui.components.PageHeader
import com.xiaoman.campus.ui.components.XiaomanCard
import com.xiaoman.campus.ui.theme.XColor
import kotlinx.coroutines.launch

private data class SpecialEdit(val label: String, val enabled: Boolean, val start: String, val end: String)

private val timeRegex = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")

@Composable
fun SectionTimesScreen(container: AppContainer, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val initial = remember { SectionTimes.sections.toList() }
    var times by remember { mutableStateOf(initial) }
    var specials by remember {
        val saved = SectionTimes.specialPeriods
        mutableStateOf(
            SectionTimes.defaultSpecialPeriods.map { d ->
                val hit = saved.firstOrNull { it.label == d.label }
                SpecialEdit(d.label, hit != null, hit?.start ?: d.start, hit?.end ?: d.end)
            }
        )
    }

    fun update(index: Int, start: String? = null, end: String? = null) {
        times = times.map {
            if (it.index == index) it.copy(start = start ?: it.start, end = end ?: it.end) else it
        }
    }

    fun updateSpecial(label: String, enabled: Boolean? = null, start: String? = null, end: String? = null) {
        specials = specials.map {
            if (it.label == label) {
                it.copy(
                    enabled = enabled ?: it.enabled,
                    start = start ?: it.start,
                    end = end ?: it.end
                )
            } else it
        }
    }

    fun addSection() {
        if (times.size >= 16) return
        val index = times.size
        val base = SectionTimes.defaultSections.getOrNull(index)
            ?: SectionTime(index + 1, "第${index + 1}节", "22:00", "22:45")
        times = times + base.copy(index = index + 1, label = "第${index + 1}节")
    }

    fun removeSection() {
        if (times.size <= 6) return
        times = times.dropLast(1)
    }

    fun valid(): Boolean = times.all {
        timeRegex.matches(it.start) && timeRegex.matches(it.end) && it.start < it.end
    } && specials.filter { it.enabled }.all {
        timeRegex.matches(it.start) && timeRegex.matches(it.end) && it.start < it.end
    }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader(
                title = "节次时间",
                subtitle = "每天几节课、每节几点上，都按你们学校来",
                onBack = onBack
            )
        }
        item {
            XiaomanCard(background = XColor.WheatSoft.copy(alpha = 0.4f), borderColor = XColor.Wheat.copy(alpha = 0.25f)) {
                Text("改完会影响课表格子、今日课程、下一节课和上课提醒。", style = MaterialTheme.typography.bodySmall, color = XColor.Ink)
                Spacer(Modifier.height(4.dp))
                Text("时间格式 HH:mm，例如 08:00 和 08:45；开始时间要早于结束时间。", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
            }
        }
        item {
            XiaomanCard(padding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("每天节数", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                        Text("支持 6 ~ 16 节，按学校实际调整", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
                    }
                    Surface(
                        onClick = { removeSection() },
                        enabled = times.size > 6,
                        shape = RoundedCornerShape(10.dp),
                        color = if (times.size > 6) XColor.PineSoft else XColor.Surface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, XColor.Line)
                    ) {
                        Text(
                            "－",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (times.size > 6) XColor.PineDeep else XColor.InkTertiary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        "${times.size} 节",
                        style = MaterialTheme.typography.titleSmall,
                        color = XColor.Ink,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    Surface(
                        onClick = { addSection() },
                        enabled = times.size < 16,
                        shape = RoundedCornerShape(10.dp),
                        color = if (times.size < 16) XColor.PineSoft else XColor.Surface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, XColor.Line)
                    ) {
                        Text(
                            "＋",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (times.size < 16) XColor.PineDeep else XColor.InkTertiary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
        item {
            XiaomanCard(padding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                times.forEach { item ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "第${item.index}节",
                            style = MaterialTheme.typography.labelMedium,
                            color = XColor.InkSecondary,
                            modifier = Modifier.width(48.dp)
                        )
                        OutlinedTextField(
                            value = item.start,
                            onValueChange = { update(item.index, start = it.take(5)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                            modifier = Modifier.weight(1f)
                        )
                        Text("-", color = XColor.InkTertiary)
                        OutlinedTextField(
                            value = item.end,
                            onValueChange = { update(item.index, end = it.take(5)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
        item {
            XiaomanCard(padding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                Text("早自习 / 午休 / 晚自习", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                Text(
                    "打开后会显示在课表上方，不计入课程格子",
                    style = MaterialTheme.typography.labelSmall,
                    color = XColor.InkTertiary
                )
                Spacer(Modifier.height(6.dp))
                specials.forEach { item ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            item.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (item.enabled) XColor.Ink else XColor.InkTertiary,
                            modifier = Modifier.width(48.dp)
                        )
                        OutlinedTextField(
                            value = item.start,
                            onValueChange = { updateSpecial(item.label, start = it.take(5)) },
                            enabled = item.enabled,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                            modifier = Modifier.weight(1f)
                        )
                        Text("-", color = XColor.InkTertiary)
                        OutlinedTextField(
                            value = item.end,
                            onValueChange = { updateSpecial(item.label, end = it.take(5)) },
                            enabled = item.enabled,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = item.enabled,
                            onCheckedChange = { updateSpecial(item.label, enabled = it) }
                        )
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        times = SectionTimes.defaultSections
                        specials = SectionTimes.defaultSpecialPeriods.map {
                            SpecialEdit(it.label, false, it.start, it.end)
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) { Text("恢复默认") }
                Button(
                    onClick = {
                        if (!valid()) {
                            Toast.makeText(context, "时间格式不对，或者开始时间晚于结束时间", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val raw = SectionTimes.serialize(times)
                        val specialList = specials.filter { it.enabled }
                            .map { SpecialPeriod(it.label, it.start, it.end) }
                        val specialRaw = SectionTimes.serializeSpecial(specialList)
                        scope.launch {
                            container.settingsStore.edit {
                                it[SK.SECTION_TIMES] = raw
                                it[SK.SPECIAL_PERIODS] = specialRaw
                            }
                            SectionTimes.configure(raw)
                            SectionTimes.configureSpecial(specialRaw)
                            Toast.makeText(context, "节次时间已保存", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine)
                ) { Text("保存") }
            }
        }
        item { Spacer(Modifier.height(18.dp)) }
    }
}
