@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class
)
package com.xiaoman.campus.ui.settings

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.DateUtils
import com.xiaoman.campus.data.db.MemoryEntity
import com.xiaoman.campus.ui.components.EmptyHint
import com.xiaoman.campus.ui.components.PageHeader
import com.xiaoman.campus.ui.components.PillSwitch
import com.xiaoman.campus.ui.components.Tag
import com.xiaoman.campus.ui.components.XiaomanCard
import com.xiaoman.campus.ui.theme.XColor
import com.xiaoman.campus.ui.util.SimpleVmFactory

private val memoryCategories = listOf("偏好", "习惯", "事件", "约定", "对话", "数据", "学习", "饮食", "财务", "课表", "专注", "其他")

@Composable
fun MemoryScreen(container: AppContainer, onBack: () -> Unit) {
    val vm: MemoryViewModel = viewModel(factory = SimpleVmFactory { MemoryViewModel(container) })
    val memories by vm.memories.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("全部") }
    var editor by remember { mutableStateOf<MemoryEntity?>(null) }
    var editorOpen by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<MemoryEntity?>(null) }

    val filtered = memories.filter { m ->
        (category == "全部" || m.category == category) &&
            (query.isBlank() || m.content.contains(query, true) || m.keywords.contains(query, true))
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            PageHeader(
                title = "小满的记忆",
                subtitle = "让小满记得你，而不是每次重新认识",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { editor = null; editorOpen = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = "新增记忆", tint = XColor.Pine)
                    }
                }
            )
            Spacer(Modifier.height(6.dp))
            XiaomanCard(padding = PaddingValues(14.dp), background = XColor.PineSoft.copy(alpha = 0.45f), borderColor = Color.Transparent) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = XColor.PineDeep, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "这是小满自己的长期记忆：聊天里了解到的偏好、习惯和约定会整理成一条条记忆；聊天原文也保存在本机。你可以随时修改或删除。",
                        style = MaterialTheme.typography.bodySmall,
                        color = XColor.InkSecondary
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("搜记忆内容") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = XColor.InkTertiary, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                (listOf("全部") + memoryCategories).forEach { cat ->
                    val active = category == cat
                    Surface(
                        onClick = { category = cat },
                        shape = RoundedCornerShape(9.dp),
                        color = if (active) XColor.Pine else XColor.Surface,
                        border = BorderStroke(1.dp, if (active) XColor.Pine else XColor.Line)
                    ) {
                        Text(
                            cat,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) Color.White else XColor.InkSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    XiaomanCard {
                        EmptyHint("🧠", "这里还空着", "多聊几句，或者手动告诉小满一些关于你的事")
                    }
                }
            }
            items(filtered, key = { it.id }) { memory ->
                MemoryCard(
                    memory = memory,
                    onEdit = { editor = memory; editorOpen = true },
                    onPin = { vm.togglePin(memory) },
                    onDelete = { deleteTarget = memory }
                )
            }
            item { Spacer(Modifier.height(18.dp)) }
        }
    }

    if (editorOpen) {
        MemoryEditor(memory = editor, onDismiss = { editorOpen = false; editor = null }) { content, cat, importance, pinned ->
            vm.save(content, cat, importance, pinned, editor)
            editorOpen = false
            editor = null
        }
    }
    deleteTarget?.let { memory ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("删掉这条记忆？") },
            text = { Text(memory.content) },
            confirmButton = {
                TextButton(onClick = { vm.delete(memory); deleteTarget = null }) { Text("删除", color = XColor.Danger) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("留下") } }
        )
    }
}

@Composable
private fun MemoryCard(
    memory: MemoryEntity,
    onEdit: () -> Unit,
    onPin: () -> Unit,
    onDelete: () -> Unit
) {
    XiaomanCard(padding = PaddingValues(14.dp), onClick = onEdit) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(XColor.PineSoft),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    memory.category.take(1),
                    style = MaterialTheme.typography.labelLarge,
                    color = XColor.PineDeep,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    memory.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = XColor.Ink,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Tag(memory.category, XColor.PineSoft, XColor.PineDeep)
                    Spacer(Modifier.width(5.dp))
                    Tag(
                        when (memory.source) { "chat" -> "聊天记住"; "data" -> "数据整理"; else -> "手动" },
                        XColor.Track.copy(alpha = 0.6f),
                        XColor.InkSecondary
                    )
                    if (memory.importance >= 3) {
                        Spacer(Modifier.width(5.dp))
                        Tag("重要", XColor.WheatSoft, XColor.WheatDeep)
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        DateUtils.formatDateTime(memory.updatedAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = XColor.InkTertiary
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
            IconButton(onClick = onPin, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Rounded.PushPin, contentDescription = "置顶", tint = if (memory.pinned) XColor.Wheat else XColor.InkTertiary, modifier = Modifier.size(16.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除", tint = XColor.InkTertiary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun MemoryEditor(
    memory: MemoryEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String, Int, Boolean) -> Unit
) {
    var content by remember { mutableStateOf(memory?.content.orEmpty()) }
    var category by remember { mutableStateOf(memory?.category ?: "习惯") }
    var importance by remember { mutableStateOf(memory?.importance ?: 2) }
    var pinned by remember { mutableStateOf(memory?.pinned ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (memory == null) "告诉小满一件事" else "编辑记忆") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it.take(300) },
                    placeholder = { Text("比如：我每周三晚上打羽毛球 / 我喜欢冰美式") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("分类", style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    memoryCategories.forEach { cat ->
                        Surface(
                            onClick = { category = cat },
                            shape = RoundedCornerShape(8.dp),
                            color = if (category == cat) XColor.Pine else XColor.Surface,
                            border = BorderStroke(1.dp, if (category == cat) XColor.Pine else XColor.Line)
                        ) {
                            Text(
                                cat,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (category == cat) Color.White else XColor.InkSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("重要程度", style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary, modifier = Modifier.weight(1f))
                    listOf(1 to "随口", 2 to "一般", 3 to "重要").forEach { (v, label) ->
                        Surface(
                            onClick = { importance = v },
                            shape = RoundedCornerShape(8.dp),
                            color = if (importance == v) XColor.WheatSoft else Color.Transparent,
                            border = BorderStroke(1.dp, if (importance == v) XColor.Wheat else XColor.Line),
                            modifier = Modifier.padding(start = 5.dp)
                        ) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = if (importance == v) XColor.WheatDeep else XColor.InkSecondary, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("置顶，优先让小满记得", style = MaterialTheme.typography.bodySmall, color = XColor.Ink, modifier = Modifier.weight(1f))
                    PillSwitch(pinned) { pinned = it }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = content.trim().length >= 2,
                onClick = { onSave(content, category, importance, pinned) }
            ) { Text("记住") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
