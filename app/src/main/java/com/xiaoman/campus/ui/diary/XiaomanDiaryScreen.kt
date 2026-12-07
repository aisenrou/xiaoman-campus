package com.xiaoman.campus.ui.diary

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.db.XiaomanDiaryEntity
import com.xiaoman.campus.ui.components.Tag
import com.xiaoman.campus.ui.components.XiaomanCard
import com.xiaoman.campus.ui.theme.XColor
import com.xiaoman.campus.ui.util.SimpleVmFactory
import kotlinx.coroutines.delay

@Composable
fun XiaomanDiaryScreen(container: AppContainer, onBack: () -> Unit) {
    DiaryBody(container, onBack)
}

@Composable
private fun DiaryBody(container: AppContainer, onBack: () -> Unit) {
    val vm: XiaomanDiaryViewModel = viewModel(factory = SimpleVmFactory { XiaomanDiaryViewModel(container) })
    val settings by vm.settings.collectAsStateWithLifecycle(initialValue = com.xiaoman.campus.data.AppSettings())
    val diaries by vm.diaries.collectAsStateWithLifecycle()
    val generating by vm.generating.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.Rounded.ArrowBackIosNew,
                        contentDescription = "返回",
                        tint = XColor.Ink,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text("小满的日记", style = MaterialTheme.typography.headlineSmall, color = XColor.Ink)
                    Text(
                        "只属于小满的一页，不是给你的回信",
                        style = MaterialTheme.typography.labelSmall,
                        color = XColor.InkSecondary
                    )
                }
                if (diaries.isNotEmpty()) Tag("${diaries.size} 篇")
            }
        }
        item {
            XiaomanCard {
                Text(
                    if (settings.maxMode) "MAX 模式已开启" else "MAX 模式未开启",
                    style = MaterialTheme.typography.titleMedium,
                    color = XColor.Ink,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    if (settings.maxMode) {
                        "每天小满会翻一遍当天的聊天，写一篇只给自己的日记。之后每次和小满说话，它都会带着这些日记，所以会更记得你们之间发生过什么。"
                    } else {
                        "可以在「我的 → AI 设置 → 自动整理长期记忆」里打开 MAX 模式。已经写下的日记不会消失。"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = XColor.InkSecondary
                )
                if (settings.maxMode) {
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = vm::generateToday,
                        enabled = !generating,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (generating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("小满正在写…")
                        } else {
                            Text("让小结写今天的日记")
                        }
                    }
                    message?.let {
                        Spacer(Modifier.height(6.dp))
                        Text(it, style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
                    }
                }
            }
        }
        if (diaries.isEmpty()) {
            item {
                XiaomanCard {
                    Text("还没有日记", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "等你们聊过一天，MAX 模式会在夜里替小满留下一页。",
                        style = MaterialTheme.typography.bodySmall,
                        color = XColor.InkSecondary
                    )
                }
            }
        } else {
            items(diaries, key = { it.id }) { diary ->
                DiaryCard(diary, onDelete = { vm.delete(diary) })
            }
        }
    }
}

@Composable
private fun DiaryCard(diary: XiaomanDiaryEntity, onDelete: () -> Unit) {
    XiaomanCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(diary.date, style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary)
                Text("小满", style = MaterialTheme.typography.titleSmall, color = XColor.Ink, fontWeight = FontWeight.SemiBold)
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "删除这篇日记",
                    tint = XColor.InkTertiary,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            diary.content,
            style = MaterialTheme.typography.bodyMedium,
            color = XColor.Ink,
            lineHeight = 24.sp
        )
    }
}
