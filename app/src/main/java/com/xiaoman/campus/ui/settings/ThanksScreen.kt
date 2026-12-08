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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Icon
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

@Composable
fun ThanksScreen(onBack: () -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader(
                title = "致谢名单",
                subtitle = "谢谢那些认真用过、也认真提过意见的人",
                onBack = onBack
            )
        }
        item {
            XiaomanCard(
                background = XColor.WheatSoft.copy(alpha = 0.45f),
                borderColor = XColor.Wheat.copy(alpha = 0.25f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(14.dp), color = XColor.Surface) {
                        Icon(
                            Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = XColor.Berry,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("小满 V1.42 感谢名单", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                        Text("每一条具体意见，都会让小满更像一个能用的朋友。", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                    }
                }
            }
        }
        item {
            XiaomanCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("01", style = MaterialTheme.typography.headlineSmall, color = XColor.Wheat, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("hy:五彩星空", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                        Text("提出课表、记账、饮食与日记等具体改进意见", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                    }
                }
            }
        }
        item {
            XiaomanCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("02", style = MaterialTheme.typography.headlineSmall, color = XColor.Wheat, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("hy:盼子鸭", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                        Text("提出动画不连贯的问题，帮助小满把滑动和过渡调顺", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                    }
                }
            }
        }
        item {
            XiaomanCard {
                Text("还有你", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                Spacer(Modifier.height(4.dp))
                Text(
                    "如果你在用小满，哪怕只是发来一句“这里不好用”，也会被记在这里。小满不是一个人做出来的完美作品，它是在一次次具体意见里慢慢长出来的。",
                    style = MaterialTheme.typography.bodySmall,
                    color = XColor.InkSecondary
                )
            }
        }
        item {
            Text(
                "开发者：senrou\n投稿人：@senrou\n抖音号：senrou\nGitHub：aisenrou",
                style = MaterialTheme.typography.labelSmall,
                color = XColor.InkTertiary
            )
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}
