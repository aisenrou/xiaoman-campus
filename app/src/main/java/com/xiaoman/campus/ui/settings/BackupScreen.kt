@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class
)
package com.xiaoman.campus.ui.settings

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.DateUtils
import com.xiaoman.campus.ui.components.PageHeader
import com.xiaoman.campus.ui.components.PillSwitch
import com.xiaoman.campus.ui.components.Tag
import com.xiaoman.campus.ui.components.XiaomanCard
import com.xiaoman.campus.ui.theme.XColor
import com.xiaoman.campus.ui.util.SimpleVmFactory
import java.io.File
import java.util.Date

@Composable
fun BackupScreen(container: AppContainer, onBack: () -> Unit) {
    val vm: BackupViewModel = viewModel(factory = SimpleVmFactory { BackupViewModel(container) })
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pendingRestore by remember { mutableStateOf<File?>(null) }
    var pendingDelete by remember { mutableStateOf<File?>(null) }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var exportFile by remember { mutableStateOf<File?>(null) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pendingImportUri = uri
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val file = exportFile
        if (uri != null && file != null) vm.export(uri, file)
        exportFile = null
    }

    var autoEnabled by remember(state.settings) { mutableStateOf(state.settings.autoBackupEnabled) }
    var autoHour by remember(state.settings) { mutableStateOf(state.settings.autoBackupHour) }
    var keep by remember(state.settings) { mutableStateOf(state.settings.autoBackupKeep) }
    var includeKey by remember(state.settings) { mutableStateOf(state.settings.backupIncludeApiKey) }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            PageHeader(
                title = "备份与恢复",
                subtitle = "把数据装进一个 ZIP，随时带走",
                onBack = onBack
            )
        }
        item {
            XiaomanCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).background(XColor.PineSoft),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.Backup, contentDescription = null, tint = XColor.Pine) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("数据备份", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                        Text(
                            if (state.settings.lastBackupTime > 0) "上次备份 ${DateUtils.formatDateTime(state.settings.lastBackupTime)}"
                            else "还没有备份过",
                            style = MaterialTheme.typography.bodySmall,
                            color = XColor.InkSecondary
                        )
                    }
                    if (state.backups.isNotEmpty()) Tag("${state.backups.size} 份", XColor.PineSoft, XColor.PineDeep)
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { vm.createBackup(includeKey) },
                    enabled = !state.busy,
                    colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    if (state.busy) {
                        CircularProgressIndicator(Modifier.size(17.dp), color = Color.White, strokeWidth = 2.dp)
                        Spacer(Modifier.width(7.dp))
                    } else {
                        Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text("立即备份一份")
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("application/zip", "*/*")) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("从文件导入", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = {
                            val latest = state.backups.firstOrNull()
                            if (latest == null) {
                                Toast.makeText(context, "先备份一份再导出", Toast.LENGTH_SHORT).show()
                            } else {
                                exportFile = latest
                                exportLauncher.launch("xiaoman_backup.zip")
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("导出最新备份", style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (state.message != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(state.message.orEmpty(), style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
                }
            }
        }
        item {
            XiaomanCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("每日自动备份", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                        Text("到点自动打包，保留最近几份", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                    }
                    PillSwitch(autoEnabled) {
                        autoEnabled = it
                        vm.saveAuto(it, autoHour, keep, includeKey)
                    }
                }
                if (autoEnabled) {
                    Spacer(Modifier.height(8.dp))
                    Text("每天什么时候", style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary)
                    Spacer(Modifier.height(5.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(21, 22, 23, 0, 1).forEach { h ->
                            ChoiceChipMini(if (h == 0) "0:00" else "$h:00", autoHour == h) {
                                autoHour = h
                                vm.saveAuto(autoEnabled, h, keep, includeKey)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("保留份数", style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary)
                    Spacer(Modifier.height(5.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(3, 7, 14, 30).forEach { k ->
                            ChoiceChipMini("$k 份", keep == k) {
                                keep = k
                                vm.saveAuto(autoEnabled, autoHour, k, includeKey)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("备份里包含 API Key", style = MaterialTheme.typography.bodyMedium, color = XColor.Ink)
                        Text("方便换手机恢复，但文件要自己保管好", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
                    }
                    PillSwitch(includeKey) {
                        includeKey = it
                        vm.saveAuto(autoEnabled, autoHour, keep, it)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "ZIP 内含 data.json（账本、饮食、手账、课表、课表调整、番茄记录、待办、长期记忆、聊天等完整数据）和账本.csv、饮食记录.csv、日记.md、便签.md、课表.csv。",
                    style = MaterialTheme.typography.labelSmall,
                    color = XColor.InkTertiary
                )
            }
        }
        item {
            Text("备份列表", style = MaterialTheme.typography.titleSmall, color = XColor.Ink, modifier = Modifier.padding(start = 4.dp))
            Spacer(Modifier.height(6.dp))
            if (state.backups.isEmpty()) {
                XiaomanCard {
                    Text("还没有本地备份", style = MaterialTheme.typography.bodyMedium, color = XColor.InkSecondary)
                }
            }
        }
        items(state.backups, key = { it.name }) { file ->
            XiaomanCard(padding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(XColor.PineSoft),
                        contentAlignment = Alignment.Center
                    ) { Text("🗂️", fontSize = 17.sp) }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            DateUtils.formatDateTime(file.lastModified()),
                            style = MaterialTheme.typography.bodyMedium,
                            color = XColor.Ink,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            "${file.length() / 1024} KB · ${backupTimeOfDay(file)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = XColor.InkTertiary
                        )
                    }
                    IconButton(onClick = { pendingRestore = file }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Restore, contentDescription = "恢复", tint = XColor.Pine, modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = {
                            exportFile = file
                            exportLauncher.launch(file.name)
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = "导出", tint = XColor.Info, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { pendingDelete = file }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除", tint = XColor.InkTertiary, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        item {
            XiaomanCard(background = XColor.WheatSoft.copy(alpha = 0.4f), borderColor = Color.Transparent) {
                Text("恢复会覆盖当前数据", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                Text(
                    "导入或恢复前，小满会自动再做一份安全备份，放轻松。",
                    style = MaterialTheme.typography.bodySmall,
                    color = XColor.InkSecondary
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    if (pendingRestore != null) {
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text("恢复这份备份？") },
            text = { Text("当前数据会被备份里的内容覆盖。小满会先自动做一份安全备份。") },
            confirmButton = {
                TextButton(onClick = {
                    val f = pendingRestore
                    pendingRestore = null
                    f?.let(vm::restore)
                }) { Text("恢复", color = XColor.Pine) }
            },
            dismissButton = { TextButton(onClick = { pendingRestore = null }) { Text("取消") } }
        )
    }
    if (pendingImportUri != null) {
        AlertDialog(
            onDismissRequest = { pendingImportUri = null },
            title = { Text("从文件导入？") },
            text = { Text("会覆盖当前数据，并自动保留一份恢复前的安全备份。") },
            confirmButton = {
                TextButton(onClick = {
                    val uri = pendingImportUri
                    pendingImportUri = null
                    uri?.let(vm::importFromUri)
                }) { Text("导入", color = XColor.Pine) }
            },
            dismissButton = { TextButton(onClick = { pendingImportUri = null }) { Text("取消") } }
        )
    }
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除这份备份？") },
            text = { Text("删除后就找不回来了。") },
            confirmButton = {
                TextButton(onClick = {
                    val f = pendingDelete
                    pendingDelete = null
                    f?.let(vm::delete)
                }) { Text("删除", color = XColor.Danger) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("取消") } }
        )
    }
    if (state.report != null) {
        AlertDialog(
            onDismissRequest = { vm.dismissReport() },
            title = { Text("导入完成") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(state.report!!.summary(), style = MaterialTheme.typography.bodyMedium)
                    Text(if (state.report!!.settingsRestored) "设置也一起恢复了" else "只恢复了数据", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
                }
            },
            confirmButton = { TextButton(onClick = { vm.dismissReport() }) { Text("好") } }
        )
    }
}

private fun backupTimeOfDay(file: File): String =
    java.text.SimpleDateFormat("HH:mm", java.util.Locale.CHINA).format(Date(file.lastModified()))

@Composable
private fun ChoiceChipMini(text: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(9.dp),
        color = if (selected) XColor.Pine else XColor.Surface,
        border = BorderStroke(1.dp, if (selected) XColor.Pine else XColor.Line)
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) Color.White else XColor.InkSecondary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}
