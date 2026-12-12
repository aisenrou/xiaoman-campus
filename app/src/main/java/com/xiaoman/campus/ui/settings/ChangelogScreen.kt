package com.xiaoman.campus.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xiaoman.campus.ui.components.PageHeader
import com.xiaoman.campus.ui.components.XiaomanCard
import com.xiaoman.campus.ui.theme.XColor

private data class LogItem(val version: String, val date: String, val title: String, val body: String)

private val changelog = listOf(
    LogItem("1.6.0", "2026.12", "语音、去重和记忆", "语音输入可自行开启并单独配置接口，聊天识图去重，长期记忆更自然，AI 速记支持图片。"),
    LogItem("1.5.2", "2026.12", "健康数据暂时隐藏", "实验功能收进开发者模式，普通用户不可见。"),
    LogItem("1.5.0", "2026.12", "尝试接入健康数据", "通过 Health Connect 读取步数、睡眠、血氧和心率。"),
    LogItem("1.4.9", "2026.12", "时间、小组件和预算", "修正时间感知，小组件自动刷新，账本二级筛选，预算页重做，自定义头像和背景。"),
    LogItem("1.4.8", "2026.12", "通知记账", "显示来源应用名，可选先审核或直接入账，修复金额误识别。"),
    LogItem("1.4.7", "2026.12", "图片账单日期", "图片账单按截图上的交易时间记账。"),
    LogItem("1.4.6", "2026.12", "无表头账单导入", "XLSX / CSV / TSV 没有表头也能识别时间和金额。"),
    LogItem("1.4.5", "2026.12", "小组件与 XLSX", "修复小组件不刷新，支持微信新版 XLSX，整理设置页。"),
    LogItem("1.4.3", "2026.12", "倒数日与小组件", "新增倒数日、三个桌面小组件，聊天记录更稳定。"),
    LogItem("1.4.0", "2026.12", "主题、识图和身体档案", "三套主题、识图开关、身体档案、补剂和人情账。"),
    LogItem("1.2.0", "2026.12", "课表、番茄钟和账本", "教务导入、番茄钟、天气、账单导入和 AI 聊天记账。"),
    LogItem("1.0.0", "2026.11", "小满第一次出现", "记账、饮食、课表、手账、备份、锁屏和 AI 聊天。")
)

@Composable
fun ChangelogScreen(onBack: () -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader(
                title = "开发日志",
                subtitle = "小满不是一个晚上长成现在这样的",
                onBack = onBack
            )
        }
        changelog.forEachIndexed { index, item ->
            item {
                XiaomanCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = CircleShape, color = if (index == 0) XColor.Pine else XColor.PineSoft) {
                            Text(
                                item.version,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (index == 0) MaterialTheme.colorScheme.onPrimary else XColor.PineDeep,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        Spacer(Modifier.width(9.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                            Text(item.date, style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
                        }
                    }
                    Spacer(Modifier.height(7.dp))
                    Text(item.body, style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}
