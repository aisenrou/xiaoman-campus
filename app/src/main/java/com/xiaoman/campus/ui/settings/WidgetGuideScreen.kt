package com.xiaoman.campus.ui.settings

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.widget.CountdownWidgetProvider
import com.xiaoman.campus.data.widget.ExpenseWidgetProvider
import com.xiaoman.campus.data.widget.ScheduleWidgetProvider
import com.xiaoman.campus.data.widget.WidgetRefresh
import com.xiaoman.campus.ui.components.PageHeader
import com.xiaoman.campus.ui.components.XiaomanCard
import com.xiaoman.campus.ui.theme.XColor

@Composable
fun WidgetGuideScreen(container: AppContainer, onBack: () -> Unit) {
    val context = LocalContext.current
    val manager = AppWidgetManager.getInstance(context)

    fun pin(provider: Class<*>, name: String) {
        if (!manager.isRequestPinAppWidgetSupported) {
            Toast.makeText(context, "当前桌面不支持一键添加，请长按桌面空白处 → 小组件 → 搜索“小满”", Toast.LENGTH_LONG).show()
            return
        }
        val ok = runCatching {
            manager.requestPinAppWidget(ComponentName(context, provider), null, null)
        }.getOrDefault(false)
        Toast.makeText(
            context,
            if (ok) "已请求添加「$name」，请在桌面确认" else "桌面没有响应，请长按桌面空白处手动添加",
            Toast.LENGTH_LONG
        ).show()
    }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader(
                title = "桌面小组件",
                subtitle = "三个小组件互相独立，添加后会出现在手机桌面",
                onBack = onBack
            )
        }
        item {
            XiaomanCard(background = XColor.PineSoft.copy(alpha = 0.45f), borderColor = XColor.Pine.copy(alpha = 0.16f)) {
                Text("小组件不在 App 页面里", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                Spacer(Modifier.height(4.dp))
                Text(
                    "点下面的「添加到桌面」，或者长按手机桌面空白处 → 小组件/小部件 → 搜索“小满”，就能看到课表、今日花费、倒数日三个组件。",
                    style = MaterialTheme.typography.bodySmall,
                    color = XColor.InkSecondary
                )
            }
        }
        item {
            WidgetCard(
                title = "小满课表",
                description = "显示今天第几周和当天课程，最多显示 4 门。",
                icon = Icons.Rounded.CalendarMonth,
                tint = XColor.Pine,
                bg = XColor.PineSoft
            ) { pin(ScheduleWidgetProvider::class.java, "小满课表") }
        }
        item {
            WidgetCard(
                title = "小满今日花费",
                description = "显示今天花了多少、本月剩余和预算。",
                icon = Icons.Rounded.Payments,
                tint = XColor.WheatDeep,
                bg = XColor.WheatSoft
            ) { pin(ExpenseWidgetProvider::class.java, "小满今日花费") }
        }
        item {
            WidgetCard(
                title = "小满倒数日",
                description = "显示最近的倒数日或纪念日，还有多少天。",
                icon = Icons.Rounded.HourglassTop,
                tint = XColor.Berry,
                bg = XColor.BerrySoft
            ) { pin(CountdownWidgetProvider::class.java, "小满倒数日") }
        }
        item {
            Button(
                onClick = {
                    WidgetRefresh.refreshAll(context)
                    Toast.makeText(context, "已请求刷新，回到桌面看一下", Toast.LENGTH_SHORT).show()
                },
                colors = ButtonDefaults.buttonColors(containerColor = XColor.PineSoft, contentColor = XColor.PineDeep),
                shape = RoundedCornerShape(13.dp),
                modifier = Modifier.fillMaxWidth()
            ) { Text("刷新全部小组件") }
        }
        item {
            XiaomanCard {
                Text("手动添加方法", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                Spacer(Modifier.height(6.dp))
                Text(
                    "1. 回到手机桌面，长按空白处\n" +
                        "2. 点「小组件 / 小部件 / 服务卡片」\n" +
                        "3. 搜索「小满」，或滑到字母 x / 小满\n" +
                        "4. 长按需要的组件拖到桌面\n\n" +
                        "如果列表里还没有：确认安装的是 1.4.3 以上版本，然后重启一次桌面或手机。部分品牌桌面需要几分钟刷新组件列表。",
                    style = MaterialTheme.typography.bodySmall,
                    color = XColor.InkSecondary
                )
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun WidgetCard(
    title: String,
    description: String,
    icon: ImageVector,
    tint: Color,
    bg: Color,
    onPin: () -> Unit
) {
    XiaomanCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(23.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                Text(description, style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
            }
        }
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = onPin,
            shape = RoundedCornerShape(13.dp),
            colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine),
            modifier = Modifier.fillMaxWidth()
        ) { Text("添加到桌面") }
    }
}
