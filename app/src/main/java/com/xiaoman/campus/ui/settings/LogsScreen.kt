@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class
)
package com.xiaoman.campus.ui.settings

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xiaoman.campus.data.AppLogger
import com.xiaoman.campus.ui.components.EmptyHint
import com.xiaoman.campus.ui.components.PageHeader
import com.xiaoman.campus.ui.components.Tag
import com.xiaoman.campus.ui.components.XiaomanCard
import com.xiaoman.campus.ui.theme.XColor

@Composable
fun LogsScreen(onBack: () -> Unit) {
    val entries by AppLogger.entries.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var filter by remember { mutableStateOf("全部") }
    var confirmClear by remember { mutableStateOf(false) }
    val filtered = entries.reversed().filter { entry ->
        filter == "全部" || entry.level.name == filter
    }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            PageHeader(
                title = "运行日志",
                subtitle = "报错、请求、备份和 AI 任务都记在这",
                onBack = onBack
            )
        }
        item {
            XiaomanCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${entries.size} 条内存日志 · ${AppLogger.logFiles().size} 份日志文件", style = MaterialTheme.typography.bodyMedium, color = XColor.Ink)
                        Text("日志文件保留最近 7 天", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
                    }
                    Tag("本机", XColor.PineSoft, XColor.PineDeep)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LogAction("复制全部", Icons.Rounded.ContentCopy) {
                        clipboard.setText(AnnotatedString(AppLogger.allText().ifBlank { "暂无日志" }))
                        Toast.makeText(context, "日志已复制", Toast.LENGTH_SHORT).show()
                    }
                    LogAction("分享", Icons.Rounded.Share) {
                        val text = AppLogger.allText()
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, text)
                        }
                        context.startActivity(Intent.createChooser(intent, "分享小满日志"))
                    }
                    LogAction("清空", Icons.Rounded.DeleteOutline, danger = true) {
                        confirmClear = true
                    }
                }
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("全部", "DEBUG", "INFO", "WARN", "ERROR").forEach { level ->
                        val active = filter == level
                        Surface(
                            onClick = { filter = level },
                            shape = RoundedCornerShape(9.dp),
                            color = if (active) XColor.Pine else XColor.Surface,
                            border = BorderStroke(1.dp, if (active) XColor.Pine else XColor.Line)
                        ) {
                            Text(
                                level,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) Color.White else XColor.InkSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
        if (filtered.isEmpty()) {
            item { XiaomanCard { EmptyHint("🪵", "没有日志", "跑一跑 App 就有记录了") } }
        }
        items(filtered) { entry ->
            val color = when (entry.level) {
                AppLogger.Level.ERROR -> XColor.Danger
                AppLogger.Level.WARN -> XColor.WheatDeep
                AppLogger.Level.INFO -> XColor.Pine
                AppLogger.Level.DEBUG -> XColor.InkTertiary
            }
            val bg = when (entry.level) {
                AppLogger.Level.ERROR -> XColor.DangerSoft.copy(alpha = 0.45f)
                AppLogger.Level.WARN -> XColor.WheatSoft.copy(alpha = 0.45f)
                else -> XColor.Surface
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = bg,
                border = BorderStroke(1.dp, XColor.Line.copy(alpha = 0.7f))
            ) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            entry.timeText(),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                            color = XColor.InkTertiary
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(entry.level.name, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp), color = color)
                        Spacer(Modifier.width(6.dp))
                        Text(entry.tag, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp), color = XColor.InkSecondary)
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        entry.message,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            lineHeight = 16.sp
                        ),
                        color = XColor.Ink
                    )
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清空日志？") },
            text = { Text("只清空运行日志，不影响账本、日记和饮食数据。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    AppLogger.clear()
                    Toast.makeText(context, "日志已清空", Toast.LENGTH_SHORT).show()
                }) { Text("清空", color = XColor.Danger) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("取消") } }
        )
    }
}

@Composable
private fun LogAction(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, danger: Boolean = false, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (danger) XColor.DangerSoft.copy(alpha = 0.5f) else XColor.Surface,
        border = BorderStroke(1.dp, XColor.Line)
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = if (danger) XColor.Danger else XColor.InkSecondary, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text(text, style = MaterialTheme.typography.labelSmall, color = if (danger) XColor.Danger else XColor.InkSecondary)
        }
    }
}
