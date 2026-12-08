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
    LogItem(
        "1.4.3", "2026.12", "倒数日、三个小组件和更聪明的聊天",
        "新增倒数日/纪念日（手账页入口，支持 AI 聊天添加）；修复图片+文字重复记账/记饮食；" +
            "修复首次引导城市不生效、主页天气不显示；引导页 AI 步骤加入识图开关；" +
            "新增课表、今日花费、倒数日三个独立桌面小组件；重塑新增待办编辑器；" +
            "长期记忆与聊天写入账本、待办、课表和倒数日更稳定。"
    ),
    LogItem(
        "1.4.2", "2026.12", "更细的账本、图片、课表和感谢",
        "新增首次安装分步引导（名字、身体档案、城市、教务系统/课表、DeepSeek 教程、AI 接口、记忆档位与 MAX）；" +
            "新增通知自动记账（用户主动开启，先进入待确认列表，避免和聊天记录重复）；" +
            "支持通用记账 App CSV 导入；账单/食物/课表图片可由小满识图识别，课表图片只导入当前一周；" +
            "账本一级/二级分类更清晰；课表支持左右滑动换周、6~16 节自定义、早自习/午休/晚自习时段，并在本地规则失败时用 AI 兜底识别教务页面；" +
            "日记和作业支持图片，日记还能直接挑聊天里发过的图；" +
            "三套 UI 风格（暖纸/清雾/墨色）各自支持深色，并可设置深色跟随系统；优化页面切换和图表动画节奏；" +
            "关于页加入致谢、开发日志和 GitHub 入口，感谢 hy:五彩星空、hy:盼子鸭。"
    ),
    LogItem(
        "1.4.1", "2026.12", "聊天更稳，日记进入首页",
        "修复部分情况下聊天不回复；增加短上下文重试和可见错误；最大回复 token 可调至 7000；" +
            "本地食物库扩充到约 2400 条；MAX 日记显示在首页；加入投稿信息。"
    ),
    LogItem(
        "1.4.0", "2026.12", "三套主题、识图、身体档案",
        "新增识图开关、主/独立识图 API、三套可切换主题、自定义小满头像、快速入门；" +
            "身体档案按身高体重年龄计算个性化热量和三大营养素；新增补剂、人情账/AA、作业、桌面小组件。"
    ),
    LogItem(
        "1.3.0", "2026.12", "长期记忆与 MAX 日记",
        "长期记忆三档写入；MAX 模式生成小满的日记；修复教务早自习节次错位；" +
            "课表周切换、课程拖动调课、上课提醒；账单导入和 AI 聊天改数据。"
    ),
    LogItem(
        "1.2.0", "2026.12", "课表、番茄钟、天气和账本",
        "教务系统登录导入；番茄钟双模式与时间页；天气；微信/支付宝账单导入；" +
            "AI 聊天记账、饮食、调课、待办和长期记忆。"
    ),
    LogItem(
        "1.0.0", "2026.11", "小满第一次出现",
        "记账、饮食营养、课表、手账、备份、锁屏、AI 聊天和主动消息。"
    )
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
