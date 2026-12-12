@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.xiaoman.campus.ui.chat

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.os.Build
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.DateUtils
import com.xiaoman.campus.data.db.ChatActionEntity
import com.xiaoman.campus.data.db.ChatMessageEntity
import com.xiaoman.campus.ui.components.UserAvatar
import com.xiaoman.campus.ui.components.XiaomanAvatar
import com.xiaoman.campus.ui.components.TypingDots
import androidx.core.content.ContextCompat
import com.xiaoman.campus.ui.theme.XColor
import kotlinx.coroutines.launch
import java.io.File
import com.xiaoman.campus.ui.util.SimpleVmFactory
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

@Composable
fun ChatScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onQuickRecord: () -> Unit,
    onAiSettings: () -> Unit,
    onMemory: () -> Unit,
    onXiaomanDiary: () -> Unit
) {
    val vm: ChatViewModel = viewModel(factory = SimpleVmFactory { ChatViewModel(container) })
    val state by vm.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var input by remember { mutableStateOf("") }
    var menuOpen by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var pickedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pickedDataUrl by remember { mutableStateOf<String?>(null) }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val bitmap = context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input)
            } ?: error("图片读不出来")
            val maxSide = 1280
            val scale = minOf(1f, maxSide.toFloat() / maxOf(bitmap.width, bitmap.height))
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * scale).toInt().coerceAtLeast(1),
                    (bitmap.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else bitmap
            val bos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, bos)
            val dataUrl = "data:image/jpeg;base64," + Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP)
            // 顺手存一份到本地，写日记时可以直接从小满聊天图片里挑。
            runCatching {
                val dir = java.io.File(context.filesDir, "chat_images").apply { mkdirs() }
                java.io.File(dir, "chat_${System.currentTimeMillis()}.jpg").writeBytes(bos.toByteArray())
            }
            pickedBitmap = scaled
            pickedDataUrl = dataUrl
        }.onFailure {
            Toast.makeText(context, "图片没读出来，换一张试试", Toast.LENGTH_SHORT).show()
        }
    }

    val scope = rememberCoroutineScope()
    var voiceRecording by remember { mutableStateOf(false) }
    var voiceBusy by remember { mutableStateOf(false) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var voiceFile by remember { mutableStateOf<File?>(null) }

    fun startVoice() {
        runCatching {
            val file = File(context.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
            val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context)
            else @Suppress("DEPRECATION") MediaRecorder()
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioSamplingRate(16_000)
            r.setOutputFile(file.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            voiceFile = file
            voiceRecording = true
        }.onFailure {
            Toast.makeText(context, "录音没打开：${it.message?.take(40) ?: "检查麦克风权限"}", Toast.LENGTH_SHORT).show()
        }
    }

    fun stopVoice() {
        val r = recorder
        recorder = null
        voiceRecording = false
        runCatching { r?.stop() }
        runCatching { r?.release() }
        val file = voiceFile
        voiceFile = null
        if (file == null || !file.exists() || file.length() < 512) {
            Toast.makeText(context, "这次没录到声音，再试一次", Toast.LENGTH_SHORT).show()
            runCatching { file?.delete() }
            return
        }
        scope.launch {
            voiceBusy = true
            container.aiClient.transcribe(file)
                .onSuccess { text ->
                    if (text.isNotBlank()) input = (input + text).take(500)
                }
                .onFailure {
                    Toast.makeText(context, "语音识别失败：${it.message?.take(60) ?: "检查语音 API 设置"}", Toast.LENGTH_LONG).show()
                }
            voiceBusy = false
            runCatching { file.delete() }
        }
    }

    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startVoice()
        else Toast.makeText(context, "没有麦克风权限，语音输入用不了", Toast.LENGTH_SHORT).show()
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { recorder?.release() }
            recorder = null
        }
    }

    LaunchedEffect(state.messages.size, state.sending, state.pendingActions.size) {
        val count = state.messages.size + state.pendingActions.size + if (state.sending) 1 else 0
        if (count > 0) runCatching { listState.animateScrollToItem(count - 1) }
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding()
            .background(XColor.Cream)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBackIosNew, contentDescription = "返回", tint = XColor.Ink, modifier = Modifier.size(19.dp))
            }
            XiaomanAvatar(38.dp, state.settings.aiAvatarPath)
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(state.settings.aiNickname, style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                    Spacer(Modifier.width(6.dp))
                    Box(Modifier.size(6.dp).clip(CircleShape).background(XColor.Pine))
                }
                Text(
                    if (state.sending) "正在输入…" else "你的朋友 · 随时在",
                    style = MaterialTheme.typography.labelSmall,
                    color = XColor.InkSecondary
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Rounded.MoreHoriz, contentDescription = "更多", tint = XColor.InkSecondary)
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("小满的记忆") },
                        leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        onClick = { menuOpen = false; onMemory() }
                    )
                    DropdownMenuItem(
                        text = { Text("小满的日记") },
                        leadingIcon = { Icon(Icons.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        onClick = { menuOpen = false; onXiaomanDiary() }
                    )
                    DropdownMenuItem(
                        text = { Text("AI 设置") },
                        leadingIcon = { Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        onClick = { menuOpen = false; onAiSettings() }
                    )
                    DropdownMenuItem(
                        text = { Text("清空聊天记录", color = XColor.Danger) },
                        leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = XColor.Danger, modifier = Modifier.size(18.dp)) },
                        onClick = { menuOpen = false; confirmClear = true }
                    )
                }
            }
        }

        if (state.messages.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 32.dp)) {
                    XiaomanAvatar(64.dp, state.settings.aiAvatarPath)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "在呢。",
                        style = MaterialTheme.typography.headlineSmall,
                        color = XColor.Ink,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "今天怎么样？想说什么都行。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = XColor.InkSecondary
                    )
                    Spacer(Modifier.height(22.dp))
                    val suggestions = listOf("今天花了多少", "我中午吃了黄焖鸡", "明天有课吗", "记一下：周五交论文")
                    suggestions.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                            row.forEach { s ->
                                Surface(
                                    onClick = { vm.send(s) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = XColor.Surface,
                                    border = BorderStroke(1.dp, XColor.Line)
                                ) {
                                    Text(
                                        s,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = XColor.PineDeep,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(state.messages, key = { _, m -> m.id }) { index, message ->
                    val currentDate = message.time.toLocalDate()
                    val prevDate = state.messages.getOrNull(index - 1)?.time?.toLocalDate()
                    if (index == 0 || currentDate != prevDate) {
                        Text(
                            dateLabel(currentDate),
                            style = MaterialTheme.typography.labelSmall,
                            color = XColor.InkTertiary,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                    MessageBubble(
                        message,
                        state.settings.aiNickname,
                        state.settings.aiAvatarPath,
                        state.settings.userAvatarPath,
                        onRetry = vm::retry
                    )
                }
                items(state.pendingActions, key = { "action-${it.id}" }) { action ->
                    ChatActionCard(
                        action = action,
                        onConfirm = { vm.confirmAction(action) },
                        onCancel = { vm.rejectAction(action) }
                    )
                }
                if (state.sending) {
                    item(key = "typing") {
                        Row(verticalAlignment = Alignment.Top) {
                            XiaomanAvatar(30.dp, state.settings.aiAvatarPath)
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(16.dp, 16.dp, 16.dp, 5.dp),
                                color = XColor.Surface,
                                border = BorderStroke(1.dp, XColor.Line)
                            ) {
                                Box(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) { TypingDots() }
                            }
                        }
                    }
                }
            }
        }

        Surface(
            color = XColor.Paper,
            shadowElevation = 10.dp,
            shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
            modifier = Modifier.navigationBarsPadding()
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
                if (pickedBitmap != null) {
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            bitmap = pickedBitmap!!.asImageBitmap(),
                            contentDescription = "待发送图片",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp))
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "图片已选：食物、账单或课表都能识别",
                            style = MaterialTheme.typography.labelSmall,
                            color = XColor.InkSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { pickedBitmap = null; pickedDataUrl = null }) {
                            Icon(Icons.Rounded.Close, contentDescription = "取消图片", tint = XColor.InkTertiary)
                        }
                    }
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    IconButton(
                        onClick = onQuickRecord,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(
                            Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(XColor.WheatSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = "速记", tint = XColor.WheatDeep, modifier = Modifier.size(17.dp))
                        }
                    }
                    if (state.settings.voiceInputEnabled) {
                        IconButton(
                            onClick = {
                                if (voiceRecording) {
                                    stopVoice()
                                } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                                    PackageManager.PERMISSION_GRANTED
                                ) {
                                    startVoice()
                                } else {
                                    micPermission.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            enabled = !voiceBusy,
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(
                                Modifier.size(34.dp).clip(RoundedCornerShape(11.dp))
                                    .background(if (voiceRecording) XColor.DangerSoft else XColor.BerrySoft),
                                contentAlignment = Alignment.Center
                            ) {
                                if (voiceBusy) {
                                    CircularProgressIndicator(Modifier.size(15.dp), color = XColor.Berry, strokeWidth = 2.dp)
                                } else {
                                    Icon(
                                        if (voiceRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                        contentDescription = if (voiceRecording) "结束录音" else "语音输入",
                                        tint = if (voiceRecording) XColor.Danger else XColor.Berry,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                    if (state.settings.visionEnabled) {
                        IconButton(
                            onClick = { imagePicker.launch("image/*") },
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(
                                Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(XColor.InfoSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = "发图片", tint = XColor.Info, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                    OutlinedTextField(
                        value = input,
                        onValueChange = { if (it.length <= 500) input = it },
                        placeholder = {
                            Text(
                                when {
                                    voiceRecording -> "正在录音，再点一下麦克风结束"
                                    voiceBusy -> "正在转文字…"
                                    else -> "跟${state.settings.aiNickname}说点什么…"
                                },
                                color = XColor.InkTertiary
                            )
                        },
                        maxLines = 4,
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = XColor.Surface,
                            unfocusedContainerColor = XColor.Surface,
                            focusedBorderColor = XColor.Pine.copy(alpha = 0.45f),
                            unfocusedBorderColor = XColor.Line
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = {
                            if ((input.isNotBlank() || pickedDataUrl != null) && !state.sending) {
                                vm.send(input, pickedDataUrl)
                                input = ""
                                pickedBitmap = null
                                pickedDataUrl = null
                            }
                        }),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if ((input.isNotBlank() || pickedDataUrl != null) && !state.sending) {
                                vm.send(input, pickedDataUrl)
                                input = ""
                                pickedBitmap = null
                                pickedDataUrl = null
                            }
                        },
                        enabled = (input.isNotBlank() || pickedDataUrl != null) && !state.sending,
                        colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine, disabledContainerColor = XColor.Track),
                        shape = CircleShape,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(Icons.Rounded.Send, contentDescription = "发送", tint = Color.White, modifier = Modifier.size(19.dp))
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清空聊天记录？") },
            text = { Text("聊天内容会清空，但账本、日记、饮食记录都还在。") },
            confirmButton = {
                TextButton(onClick = { confirmClear = false; vm.clearChat() }) { Text("清空", color = XColor.Danger) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("算了") } }
        )
    }
}

@Composable
private fun ChatActionCard(action: ChatActionEntity, onConfirm: () -> Unit, onCancel: () -> Unit) {
    var busy by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = XColor.WheatSoft.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, XColor.Wheat.copy(alpha = 0.45f))
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when (action.type) {
                        "quick_record" -> "记账 / 饮食"
                        "schedule" -> "课表调整"
                        "todo" -> "待办"
                        "countdown" -> "倒数日"
                        else -> "记录"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = XColor.WheatDeep
                )
                Spacer(Modifier.weight(1f))
                Text("待确认", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
            }
            Spacer(Modifier.height(4.dp))
            Text(action.summary, style = MaterialTheme.typography.bodyMedium, color = XColor.Ink)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = { if (!busy) { busy = true; onCancel() } },
                    enabled = !busy,
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) { Text("不用", style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary) }
                TextButton(
                    onClick = { if (!busy) { busy = true; onConfirm() } },
                    enabled = !busy,
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) { Text(if (busy) "写入中…" else "确认写入", style = MaterialTheme.typography.labelMedium, color = XColor.Pine) }
            }
        }
    }
}

@Composable
private fun MessageBubble(
    message: ChatMessageEntity,
    aiName: String,
    avatarPath: String,
    userAvatarPath: String,
    onRetry: () -> Unit
) {
    if (message.role == "system") {
        Text(
            message.content,
            style = MaterialTheme.typography.labelSmall,
            color = XColor.InkTertiary,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
        )
        return
    }
    val isUser = message.role == "user"
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (!isUser) {
            XiaomanAvatar(30.dp, avatarPath)
            Spacer(Modifier.width(8.dp))
        }
        Column(
            Modifier.widthIn(max = 280.dp),
            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
        ) {
            if (message.proactive) {
                Text(
                    "$aiName 主动找你",
                    style = MaterialTheme.typography.labelSmall,
                    color = XColor.WheatDeep,
                    modifier = Modifier.padding(bottom = 3.dp, start = 2.dp)
                )
            }
            Surface(
                shape = if (isUser) {
                    RoundedCornerShape(16.dp, 16.dp, 5.dp, 16.dp)
                } else {
                    RoundedCornerShape(16.dp, 16.dp, 16.dp, 5.dp)
                },
                color = when {
                    isUser -> XColor.Pine
                    message.error -> XColor.DangerSoft
                    else -> XColor.Surface
                },
                border = if (isUser) null else BorderStroke(1.dp, if (message.error) XColor.Danger.copy(alpha = 0.3f) else XColor.Line)
            ) {
                Text(
                    message.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isUser) Color.White else XColor.Ink,
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    DateUtils.formatTime(message.time),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = XColor.InkTertiary,
                    modifier = Modifier.padding(top = 3.dp, start = 2.dp, end = 2.dp)
                )
                if (message.error) {
                    TextButton(onClick = onRetry, contentPadding = PaddingValues(horizontal = 4.dp)) {
                        Text("重试", style = MaterialTheme.typography.labelSmall, color = XColor.Danger)
                    }
                }
            }
        }
        if (isUser) {
            Spacer(Modifier.width(8.dp))
            UserAvatar(30.dp, userAvatarPath, "我")
        }
    }
}

private fun Long.toLocalDate(): LocalDate =
    java.time.Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()

private fun dateLabel(date: LocalDate): String = when (date) {
    LocalDate.now() -> "今天"
    LocalDate.now().minusDays(1) -> "昨天"
    else -> "${date.monthValue}月${date.dayOfMonth}日"
}
