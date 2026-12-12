package com.xiaoman.campus.ui.settings

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xiaoman.campus.BuildConfig
import com.xiaoman.campus.ui.components.PageHeader
import com.xiaoman.campus.ui.components.XiaomanCard
import com.xiaoman.campus.ui.theme.XColor

private const val GITHUB_URL = "https://github.com/aisenrou/xiaoman-campus"

private val userAgreement = """
小满用户协议（本地版）

1. 小满是一款运行在您自己手机上的大学生活记录与陪伴应用。软件本身不提供云端账号、云端存储或云端 AI 服务。
2. 您需要自行准备兼容的 AI 接口和 API Key。AI 生成内容的准确性、可用性和费用由您选择的接口服务决定。
3. 小满的课表、账本、饮食、身体档案、番茄钟、长期记忆和小满日记均默认保存在本机。卸载、清除数据或恢复出厂设置可能导致数据丢失，请定期使用内置备份。
4. 请勿使用小满记录或生成违法违规内容。AI 生成的内容不代表开发者观点，请自行判断并承担使用后果。
5. 开发者会尽量保持软件稳定，但不对因设备故障、系统限制、第三方 AI 接口故障、用户误操作造成的数据丢失或损失作额外承诺。
6. 继续使用即表示您已阅读并同意本协议。
""".trimIndent()

private val privacyPolicy = """
小满隐私政策（本地优先）

1. 本地数据：账本、饮食、课表、天气城市、身体档案、番茄钟、待办、长期记忆、聊天记录和小满日记默认存储在本机应用私有目录中。小满没有自己的云端服务器。
2. AI 请求：聊天、识图、AI 速记和记忆整理会将必要上下文发送到您自行填写的 API 地址。API Key 只保存在本机设置里，由您自行保管。
3. 识图：识图默认关闭。开启后，图片会直接发送到您选择的主 API 或单独识图 API；关闭后聊天页不会显示图片上传按钮。
4. 天气：天气由 Open-Meteo 提供，只需要城市坐标，不采集手机定位。城市设置由您手动选择。
5. 通知：上课提醒和主动消息需要通知权限；提醒内容只在本机生成。
6. 备份：备份 ZIP 由您主动创建或按设置自动创建，保存在本机可访问目录。您可以将它带走、删除或另行保管。
7. 删除：您可以在对应页面删除账本、饮食、课表、记忆、日记等数据，也可以在系统设置中清除应用数据。卸载应用会删除应用私有目录内的数据。
8. 第三方接口：您选择的 AI 服务可能有自己的隐私政策。小满无法控制第三方接口如何存储或使用请求内容，请在配置前阅读对应服务条款。
9. 开发者：senrou。小满的初衷是做一个能陪大学生过日子的本地朋友，而不是把用户数据变成产品。
""".trimIndent()

@Composable
fun AboutScreen(onBack: () -> Unit, onOpenThanks: () -> Unit, onOpenChangelog: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader(title = "关于小满", subtitle = "版本 ${BuildConfig.VERSION_NAME} · 本地优先 · 自备 API", onBack = onBack)
        }
        item {
            XiaomanCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(18.dp), color = XColor.PineSoft) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = XColor.Pine,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                    Spacer(Modifier.padding(horizontal = 7.dp))
                    Column {
                        Text("小满", style = MaterialTheme.typography.headlineSmall, color = XColor.Ink, fontWeight = FontWeight.SemiBold)
                        Text("开发者：senrou · 投稿人 @senrou", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                        Text("一个给大学生用的本地生活 App", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "小满没有云端账号，也没有自己的服务器。所有生活数据默认保存在本机，AI 使用你自己填写的接口。这是这个软件不会越过的底线。",
                    style = MaterialTheme.typography.bodySmall,
                    color = XColor.Ink
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                XiaomanCard(
                    modifier = Modifier.weight(1f),
                    background = XColor.PineSoft.copy(alpha = 0.42f),
                    borderColor = XColor.Pine.copy(alpha = 0.2f),
                    padding = PaddingValues(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Code, contentDescription = null, tint = XColor.Pine, modifier = Modifier.padding(end = 5.dp))
                        Text("投稿信息", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                    }
                    Spacer(Modifier.height(5.dp))
                    Text("本软件投稿 TRAE 高校大赛", style = MaterialTheme.typography.labelMedium, color = XColor.Ink, fontWeight = FontWeight.SemiBold)
                    Text("投稿人：@senrou", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
                    Text("抖音：senrou", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
                    Text("GitHub：aisenrou", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
                }
                XiaomanCard(
                    modifier = Modifier.weight(1f),
                    background = XColor.WheatSoft.copy(alpha = 0.5f),
                    borderColor = XColor.Wheat.copy(alpha = 0.25f),
                    padding = PaddingValues(14.dp),
                    onClick = onOpenThanks
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Favorite, contentDescription = null, tint = XColor.Berry, modifier = Modifier.padding(end = 5.dp))
                        Text("致谢名单", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                    }
                    Spacer(Modifier.height(5.dp))
                    Text("hy:五彩星空 · hy:盼子鸭", style = MaterialTheme.typography.labelMedium, color = XColor.Ink, fontWeight = FontWeight.SemiBold)
                    Text("感谢认真提出意见的人", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
                    Text("查看更多 →", style = MaterialTheme.typography.labelSmall, color = XColor.WheatDeep)
                }
            }
        }
        item {
            XiaomanCard(
                onClick = { uriHandler.openUri(GITHUB_URL) },
                background = XColor.PineSoft.copy(alpha = 0.3f),
                borderColor = XColor.Pine.copy(alpha = 0.16f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(13.dp), color = XColor.Surface) {
                        Icon(Icons.Rounded.Code, contentDescription = null, tint = XColor.Pine, modifier = Modifier.padding(10.dp))
                    }
                    Spacer(Modifier.padding(horizontal = 6.dp))
                    Column(Modifier.weight(1f)) {
                        Text("GitHub 项目", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                        Text(GITHUB_URL.removePrefix("https://"), style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
                    }
                    Text("打开", style = MaterialTheme.typography.labelMedium, color = XColor.Pine)
                }
            }
        }
        item {
            XiaomanCard(onClick = onOpenChangelog) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.History, contentDescription = null, tint = XColor.WheatDeep)
                    Spacer(Modifier.padding(horizontal = 5.dp))
                    Column(Modifier.weight(1f)) {
                        Text("开发日志", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                        Text("从 1.0.0 到 1.6.0，每一次改动都记在这里", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
                    }
                    Text("查看", style = MaterialTheme.typography.labelMedium, color = XColor.WheatDeep)
                }
            }
        }
        item {
            XiaomanCard(background = XColor.WheatSoft.copy(alpha = 0.38f), borderColor = XColor.Wheat.copy(alpha = 0.25f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = XColor.WheatDeep)
                    Spacer(Modifier.padding(horizontal = 5.dp))
                    Text("数据底线", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                }
                Spacer(Modifier.height(5.dp))
                Text("本地存储 · 用户自备 API · 无云端中转 · 识图可关闭 · 备份由你保管", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
            }
        }
        item {
            XiaomanCard {
                Text("用户协议", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                Spacer(Modifier.height(6.dp))
                Text(userAgreement, style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
            }
        }
        item {
            XiaomanCard {
                Text("隐私政策", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                Spacer(Modifier.height(6.dp))
                Text(privacyPolicy, style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
            }
        }
        item {
            Text(
                "如果你只是想找个人说话，小满会尽量记得你；但请记得，它仍然是一个由文字驱动的程序。现实里的朋友和家人，也值得你多看一眼。",
                style = MaterialTheme.typography.labelSmall,
                color = XColor.InkTertiary,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
            )
        }
        item { Spacer(Modifier.height(18.dp)) }
    }
}
