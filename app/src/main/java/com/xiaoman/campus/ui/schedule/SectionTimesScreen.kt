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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.SK
import com.xiaoman.campus.data.schedule.SectionTime
import com.xiaoman.campus.data.schedule.SectionTimes
import com.xiaoman.campus.ui.components.PageHeader
import com.xiaoman.campus.ui.components.XiaomanCard
import com.xiaoman.campus.ui.theme.XColor
import kotlinx.coroutines.launch

@Composable
fun SectionTimesScreen(container: AppContainer, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val initial = remember { SectionTimes.sections.toList() }
    var times by remember { mutableStateOf(initial) }

    fun update(index: Int, start: String? = null, end: String? = null) {
        times = times.map {
            if (it.index == index) it.copy(start = start ?: it.start, end = end ?: it.end) else it
        }
    }

    fun valid(): Boolean = times.all {
        Regex("^([01]\\d|2[0-3]):[0-5]\\d$").matches(it.start) &&
            Regex("^([01]\\d|2[0-3]):[0-5]\\d$").matches(it.end) &&
            it.start < it.end
    }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader(
                title = "节次时间",
                subtitle = "不是所有学校都是 45 分钟一节课，这里按你的课表来",
                onBack = onBack
            )
        }
        item {
            XiaomanCard(background = XColor.WheatSoft.copy(alpha = 0.4f), borderColor = XColor.Wheat.copy(alpha = 0.25f)) {
                Text("改完会影响课表格子、今日课程、下一节课和上课提醒。", style = MaterialTheme.typography.bodySmall, color = XColor.Ink)
                Spacer(Modifier.height(4.dp))
                Text("时间格式 HH:mm，例如 08:00 和 08:45；第 1 节必须早于结束。", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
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
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        times = SectionTimes.defaultSections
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
                        scope.launch {
                            container.settingsStore.edit { it[SK.SECTION_TIMES] = raw }
                            SectionTimes.configure(raw)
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
