package com.xiaoman.campus.ui.settings

import android.widget.Toast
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.SK
import com.xiaoman.campus.data.ai.AiPrompts
import com.xiaoman.campus.ui.components.PageHeader
import com.xiaoman.campus.ui.components.PillSwitch
import com.xiaoman.campus.ui.components.SegmentedTabs
import com.xiaoman.campus.ui.components.XiaomanCard
import com.xiaoman.campus.ui.theme.XColor
import kotlinx.coroutines.launch

@Composable
fun DeveloperScreen(container: AppContainer, onBack: () -> Unit, onOpenLogs: () -> Unit) {
    val settings by container.settingsStore.flow.collectAsStateWithLifecycle(initialValue = com.xiaoman.campus.data.AppSettings())
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf("提示词") }
    var externalEnabled by remember(settings.externalPromptEnabled) { mutableStateOf(settings.externalPromptEnabled) }
    var external by remember(settings.externalPrompt) { mutableStateOf(settings.externalPrompt) }
    var builtin by remember(settings.builtinPromptOverride) { mutableStateOf(settings.builtinPromptOverride) }
    var message by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader(
                title = "开发者模式",
                subtitle = "给愿意自己调小满的人；普通使用不需要动这里",
                onBack = onBack
            )
        }
        item {
            XiaomanCard(background = XColor.PineSoft.copy(alpha = 0.4f), borderColor = XColor.Pine.copy(alpha = 0.18f)) {
                Text("作者与投稿", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                Text("开发者：senrou · 本软件投稿 TRAE 高校大赛", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                Text("投稿人：@senrou · 抖音号：senrou · GitHub：aisenrou", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
            }
        }
        item {
            SegmentedTabs(listOf("提示词", "开发文档"), tab, { tab = it }, Modifier.fillMaxWidth())
        }
        if (tab == "提示词") {
            item {
                XiaomanCard {
                    Text("外置提示词", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                    Text("开启后，每次聊天会在内置人设前加上这段设定。", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text("启用外置提示词", style = MaterialTheme.typography.bodyMedium, color = XColor.Ink, modifier = Modifier.weight(1f))
                        PillSwitch(externalEnabled) { externalEnabled = it }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = external,
                        onValueChange = { external = it },
                        minLines = 5,
                        placeholder = { Text("例如：回复时可以更冷淡一点，不要主动安慰。") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            item {
                XiaomanCard {
                    Text("内置提示词", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                    Text(
                        "留空使用内置朋友人设。填入后完全替换内置人设；{nickname} 会被替换成小满的名字。",
                        style = MaterialTheme.typography.bodySmall,
                        color = XColor.InkSecondary
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = builtin,
                        onValueChange = { builtin = it },
                        minLines = 8,
                        placeholder = { Text("留空 = 使用内置人设") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { builtin = AiPrompts.persona(settings.aiNickname) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text("载入当前内置") }
                        OutlinedButton(
                            onClick = { builtin = "" },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text("恢复默认") }
                    }
                }
            }
            item {
                XiaomanCard(background = XColor.WheatSoft.copy(alpha = 0.35f), borderColor = XColor.Wheat.copy(alpha = 0.2f)) {
                    Text("最终提示词顺序", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                    Text(
                        "外置提示词 → 内置人设（或你的覆盖）→ 校园上下文 → 用户补充设定 → 动作提示。\n" +
                            "上下文包括时间、天气、课表、账本、饮食、番茄钟、待办、身体档案、长期记忆和小满日记。",
                        style = MaterialTheme.typography.bodySmall,
                        color = XColor.InkSecondary
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onOpenLogs,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text("运行日志") }
                    Button(
                        onClick = {
                            scope.launch {
                                container.settingsStore.edit {
                                    it[SK.EXTERNAL_PROMPT_ENABLED] = externalEnabled
                                    it[SK.EXTERNAL_PROMPT] = external
                                    it[SK.BUILTIN_PROMPT_OVERRIDE] = builtin
                                }
                                message = "提示词设置已保存，下一条聊天生效"
                                Toast.makeText(context, "开发者设置已保存", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text("保存") }
                }
                message?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = XColor.WheatDeep, modifier = Modifier.padding(top = 5.dp))
                }
            }
        } else {
            items(developerDocs) { doc ->
                XiaomanCard {
                    Text(doc.title, style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                    Spacer(Modifier.height(5.dp))
                    Text(doc.body, style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}
