package com.xiaoman.campus.ui.settings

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
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaoman.campus.ui.components.PageHeader
import com.xiaoman.campus.ui.components.XiaomanCard
import com.xiaoman.campus.ui.theme.XColor

private data class GuideItem(val title: String, val body: String)
private data class GuideSection(val title: String, val subtitle: String, val emoji: String, val items: List<GuideItem>)

private val guideSections = listOf(
    GuideSection(
        "先从这里开始", "小满不是一堆功能，它先要知道你是谁", "🪴",
        listOf(
            GuideItem("填 AI 接口", "「我的 → AI 接口与人设」填 Base URL、API Key、模型名。也可以完全自定义接口。小满只会把请求发到你填的地址。"),
            GuideItem("换头像和主题", "AI 设置里可以上传小满头像；外观主题有暖纸、清雾、墨色三套，每套都有深色，也可以让深色跟随系统。"),
            GuideItem("填身体档案", "「饮食 → 身体档案」填身高、体重、年龄、性别和活动量。热量、蛋白质、碳水、脂肪会按你算，不再用一套通用目标。"),
            GuideItem("开长期记忆", "AI 设置里选全部写入、大概内容或只写小结；MAX 模式会生成小满的日记。")
        )
    ),
    GuideSection(
        "课表与上课", "从教务系统到每天提醒", "📚",
        listOf(
            GuideItem("导入课表", "课表 → 导入，可以登录教务系统读取页面，也可以选 ICS/文本文件。首次引导里也能直接登录教务系统。"),
            GuideItem("发课表图片", "在小满聊天里发课表截图，小满会识图并导入。图片只按当前这一周导入，不会复制到其他周。"),
            GuideItem("核对课程", "识别后先别急着导入，点每一门课核对老师、教室、星期和节次。"),
            GuideItem("调课和拖动", "长按课程拖到新位置，会问只改本周还是以后每周；也可以点「调整」做调休、停课、补课和换天。"),
            GuideItem("自定义节次时间", "我的 → 节次时间，按你们学校的真实作息改每节课的上下课时间。"),
            GuideItem("上课提醒", "我的 → 上课提醒，允许通知后会在课前约 15 分钟提醒。省电策略可能造成几分钟偏差。")
        )
    ),
    GuideSection(
        "吃饭与身体", "记饮食、看营养、补该补的", "🥣",
        listOf(
            GuideItem("记饮食", "饮食页右下角加号，或每个餐次右边的加号。食物库只在添加时出现，支持品牌奶茶、夜宵和自定义食物。"),
            GuideItem("营养和补剂", "本地食物库算热量、三大营养素和 16 项微量营养；身体页可以单独记维生素、鱼油、钙片等补剂。"),
            GuideItem("体重变化", "饮食页身体档案可以反复记录，身体页会看最近 7 天热量和营养。"),
            GuideItem("身体数据", "身体档案会同步到小满的聊天上下文，它能结合你的身高体重和目标理解你，而不是套模板。")
        )
    ),
    GuideSection(
        "钱和人情", "普通账本和人情往来分开", "💳",
        listOf(
            GuideItem("记账", "账本右下角加号。收入和支出、预算和分类统计都在这里；AI 聊天也能直接说“花了多少”。"),
            GuideItem("导入账单", "账本右上角导入微信/支付宝官方 CSV，自动识别编码、去重、分类。"),
            GuideItem("人情账", "账本右上角的人情账入口，记录红包、礼物、随礼和 AA。它只记往来，不会改变普通账本的支出。"),
            GuideItem("AA", "选 AA 分账，填总金额和人数，自动算你这一份。")
        )
    ),
    GuideSection(
        "专注、天气和作业", "把大学生活里的琐事收起来", "🌤️",
        listOf(
            GuideItem("番茄钟", "首页番茄钟：锁屏专注不能切软件，小窗模式会进画中画，可以正常用其他 App。"),
            GuideItem("时间和天气", "番茄钟里的时间页会看当前时间、周次、天气和下一节课；天气页可以选城市。"),
            GuideItem("作业", "手账的「作业」页，写课程、截止日期和重要度；AI 也会把聊天里的作业记到这里。"),
            GuideItem("桌面小组件", "长按桌面添加小满小组件，可以看到今日课表、下一节课和今日消费。")
        )
    ),
    GuideSection(
        "小满的记忆", "不把它当工具，也别让它变成数据库播报", "🌙",
        listOf(
            GuideItem("长期记忆", "每次聊天都会写入一条对话记忆；AI 还会提炼偏好、习惯和约定。你可以在小满的记忆里查看、修改或删除。"),
            GuideItem("数据索引", "课表、天气、账本、饮食、番茄钟、作业和身体档案都会作为上下文给小满，但不会每句都拿出来念。"),
            GuideItem("MAX 与小满的日记", "开启 MAX 后每天生成一篇只给小满看的日记，之后聊天会带上它；日记会直接展示在日记页和首页。"),
            GuideItem("修改聊天记录", "如果小满记错了饮食，直接说“不对，是牛肉饭”，它会撤掉上一条自动写入的饮食/账本再记新的。")
        )
    ),
    GuideSection(
        "隐私底线", "本地优先，不经过小满的服务器", "🔒",
        listOf(
            GuideItem("纯本地", "课表、账本、饮食、番茄钟、记忆、日记全部保存在本机 Room/本地文件里。"),
            GuideItem("API 自备", "AI 请求直接发到你填写的接口；识图也是可选的，可以关掉，也可以单独填一个识图 API。"),
            GuideItem("备份", "我的 → 备份与恢复可以打包 ZIP，建议升级或换手机前备份。"),
            GuideItem("协议", "关于小满里有用户协议、隐私政策、开发者信息、致谢名单和开发日志，开发者：senrou。")
        )
    )
)

@Composable
fun GuideScreen(onBack: () -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader(
                title = "快速入门",
                subtitle = "第一次用小满，按这个顺序就差不多了",
                onBack = onBack
            )
        }
        guideSections.forEach { section ->
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(12.dp), color = XColor.PineSoft) {
                        Text(section.emoji, fontSize = 20.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(section.title, style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                        Text(section.subtitle, style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
                    }
                }
                Spacer(Modifier.height(8.dp))
                XiaomanCard(padding = PaddingValues(14.dp)) {
                    section.items.forEachIndexed { index, item ->
                        if (index > 0) {
                            Spacer(Modifier.height(10.dp))
                            androidx.compose.foundation.layout.Box(
                                Modifier.fillMaxWidth().height(1.dp).background(XColor.Line.copy(alpha = 0.45f))
                            )
                            Spacer(Modifier.height(10.dp))
                        }
                        Text(item.title, style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                        Spacer(Modifier.height(2.dp))
                        Text(item.body, style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}
