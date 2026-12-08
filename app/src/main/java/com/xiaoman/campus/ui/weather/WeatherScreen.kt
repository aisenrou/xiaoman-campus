@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class
)
package com.xiaoman.campus.ui.weather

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.DateUtils
import com.xiaoman.campus.data.weather.CityOption
import com.xiaoman.campus.data.weather.WeatherInfo
import com.xiaoman.campus.ui.components.PageHeader
import com.xiaoman.campus.ui.components.Tag
import com.xiaoman.campus.ui.components.XiaomanCard
import com.xiaoman.campus.ui.theme.XColor
import com.xiaoman.campus.ui.util.SimpleVmFactory

@Composable
fun WeatherScreen(container: AppContainer, onBack: () -> Unit) {
    val vm: WeatherViewModel = viewModel(factory = SimpleVmFactory { WeatherViewModel(container) })
    val state by vm.weather.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    val searching by vm.searching.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var pickerOpen by remember { mutableStateOf(false) }
    val cityName = settings?.weatherCity.orEmpty()
    val hasCity = cityName.isNotBlank() || (settings?.weatherLat ?: 0.0) != 0.0

    LaunchedEffect(Unit) {
        vm.refreshIfNeeded()
        vm.search("")
    }
    LaunchedEffect(state.data, settings, hasCity) {
        if (settings == null) return@LaunchedEffect
        // 只有真的没设置过城市时才弹选择框，避免引导页填过城市又让用户填第二次。
        if (state.data == null && !hasCity) pickerOpen = true
    }
    LaunchedEffect(query) {
        kotlinx.coroutines.delay(400)
        vm.search(query)
    }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            PageHeader(
                title = "天气",
                subtitle = "小满会看着天气提醒你带伞",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { vm.refresh() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "刷新天气", tint = XColor.InkSecondary, modifier = Modifier.size(20.dp))
                    }
                }
            )
        }
        item {
            val data = state.data
            if (data == null) {
                XiaomanCard {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("🌤️", fontSize = 44.sp)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (hasCity) "天气暂时没取到" else "先选一个城市",
                            style = MaterialTheme.typography.titleMedium,
                            color = XColor.Ink
                        )
                        Text(
                            when {
                                state.error != null && hasCity -> "${cityName.ifBlank { "城市" }}已保存，${state.error}"
                                hasCity -> "城市已经保存：${cityName.ifBlank { "当前位置" }}，点下面重新获取"
                                state.error != null -> state.error!!
                                else -> "选好城市后，小满就能知道今天要不要提醒你带伞"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = XColor.InkSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (hasCity) {
                                Surface(
                                    onClick = { vm.refresh() },
                                    shape = RoundedCornerShape(12.dp),
                                    color = XColor.Pine
                                ) {
                                    Text("重新获取", style = MaterialTheme.typography.labelLarge, color = Color.White, modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp))
                                }
                            }
                            Surface(
                                onClick = { pickerOpen = true },
                                shape = RoundedCornerShape(12.dp),
                                color = if (hasCity) XColor.Surface else XColor.Pine,
                                border = if (hasCity) BorderStroke(1.dp, XColor.Line) else null
                            ) {
                                Text(
                                    if (hasCity) "更换城市" else "选择城市",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (hasCity) XColor.InkSecondary else Color.White,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                WeatherHero(data)
            }
        }
        if (state.data != null) {
            item {
                WeatherDetails(state.data!!)
            }
        }
        if (state.loading) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = XColor.Pine)
                    Spacer(Modifier.width(6.dp))
                    Text("正在更新天气…", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
                }
            }
        }
        item {
            XiaomanCard(padding = PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.WaterDrop, contentDescription = null, tint = XColor.Info, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("天气也会告诉小满", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                    Spacer(Modifier.weight(1f))
                    Tag("自动同步", XColor.InfoSoft, XColor.Info)
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    "聊天和主动提醒时，小满会参考当前温度、降水和体感温度，比如下雨前提醒你带伞、降温时让你加衣服。数据来自 Open-Meteo。",
                    style = MaterialTheme.typography.bodySmall,
                    color = XColor.InkSecondary
                )
            }
        }
        item {
            CityPickerCard(
                open = pickerOpen,
                onToggle = { pickerOpen = !pickerOpen },
                query = query,
                onQuery = { query = it },
                results = results,
                searching = searching,
                currentCity = state.data?.city.orEmpty(),
                onChoose = { city -> vm.choose(city); pickerOpen = false }
            )
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun WeatherHero(data: WeatherInfo) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF5E7F8E), Color(0xFF7C9C9A), Color(0xFF9CAF97))))
            .padding(20.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(data.emoji, fontSize = 50.sp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            "${data.temperature.toInt()}",
                            fontSize = 44.sp,
                            lineHeight = 48.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text("°C", style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.85f), modifier = Modifier.padding(bottom = 7.dp))
                    }
                    Text(
                        "${data.city.ifBlank { "当前位置" }} · ${data.condition}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }
                if (data.rangeText.isNotBlank()) {
                    Text(data.rangeText, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f))
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tag("体感 ${data.apparent.toInt()}°", Color.White.copy(alpha = 0.18f), Color.White)
                Tag("降水 ${data.rainProbability}%", Color.White.copy(alpha = 0.18f), Color.White)
                Tag("湿度 ${data.humidity}%", Color.White.copy(alpha = 0.18f), Color.White)
            }
            val hint = data.umbrellaHint
            if (hint != null) {
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.16f)).padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("☂️", fontSize = 16.sp)
                    Spacer(Modifier.width(7.dp))
                    Text(hint, style = MaterialTheme.typography.bodySmall, color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun WeatherDetails(data: WeatherInfo) {
    XiaomanCard {
        Row {
            WeatherMetric("最高", if (data.high > 0) "${data.high.toInt()}°" else "—", Modifier.weight(1f))
            WeatherMetric("最低", if (data.low > 0) "${data.low.toInt()}°" else "—", Modifier.weight(1f))
            WeatherMetric("风速", "${data.wind.toInt()} km/h", Modifier.weight(1f))
            WeatherMetric("更新", if (data.updatedAt > 0) DateUtils.formatTime(data.updatedAt) else "—", Modifier.weight(1f))
        }
    }
}

@Composable
private fun WeatherMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
        Text(label, style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
    }
}

@Composable
private fun CityPickerCard(
    open: Boolean,
    onToggle: () -> Unit,
    query: String,
    onQuery: (String) -> Unit,
    results: List<CityOption>,
    searching: Boolean,
    currentCity: String,
    onChoose: (CityOption) -> Unit
) {
    XiaomanCard(padding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onToggle),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("天气城市", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                Text(
                    if (currentCity.isBlank()) "还没有选择" else currentCity,
                    style = MaterialTheme.typography.labelSmall,
                    color = XColor.InkSecondary
                )
            }
            Text(if (open) "收起" else "切换", style = MaterialTheme.typography.labelMedium, color = XColor.Pine)
        }
        if (open) {
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = query,
                onValueChange = onQuery,
                placeholder = { Text("搜城市，比如：杭州") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = XColor.InkTertiary, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            if (searching) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = XColor.Pine)
                    Spacer(Modifier.width(6.dp))
                    Text("搜索中…", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
                }
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    results.take(12).forEach { city ->
                        Surface(
                            onClick = { onChoose(city) },
                            shape = RoundedCornerShape(10.dp),
                            color = XColor.Surface,
                            border = BorderStroke(1.dp, XColor.Line)
                        ) {
                            Text(
                                city.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = XColor.InkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
