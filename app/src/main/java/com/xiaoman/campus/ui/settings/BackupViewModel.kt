package com.xiaoman.campus.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.AppLogger
import com.xiaoman.campus.data.AppSettings
import com.xiaoman.campus.data.ImportReport
import com.xiaoman.campus.data.SK
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class BackupUiState(
    val settings: AppSettings = AppSettings(),
    val backups: List<File> = emptyList(),
    val busy: Boolean = false,
    val message: String? = null,
    val report: ImportReport? = null
)

class BackupViewModel(private val container: AppContainer) : ViewModel() {
    private val backups = MutableStateFlow(container.backupManager.listBackups())
    private val busy = MutableStateFlow(false)
    private val message = MutableStateFlow<String?>(null)
    private val report = MutableStateFlow<ImportReport?>(null)

    val state = combine(
        container.settingsStore.flow,
        backups,
        busy,
        message,
        report
    ) { settings, files, isBusy, msg, imported ->
        BackupUiState(settings, files, isBusy, msg, imported)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BackupUiState())

    fun refresh() {
        backups.value = container.backupManager.listBackups()
    }

    fun createBackup(includeApiKey: Boolean) {
        if (busy.value) return
        viewModelScope.launch {
            busy.value = true
            message.value = null
            container.backupManager.createBackup(includeApiKey)
                .onSuccess {
                    refresh()
                    message.value = "备份完成：${it.name}（${it.length() / 1024} KB）"
                }
                .onFailure { message.value = "备份失败：${it.message}" }
            busy.value = false
        }
    }

    fun restore(file: File) {
        if (busy.value) return
        viewModelScope.launch {
            busy.value = true
            message.value = null
            container.backupManager.importFile(file)
                .onSuccess {
                    report.value = it
                    refresh()
                    message.value = "恢复完成"
                }
                .onFailure { message.value = "恢复失败：${it.message}" }
            busy.value = false
        }
    }

    fun importFromUri(uri: Uri) {
        if (busy.value) return
        viewModelScope.launch {
            busy.value = true
            message.value = null
            container.backupManager.importFrom(uri)
                .onSuccess {
                    report.value = it
                    refresh()
                    message.value = "导入完成"
                }
                .onFailure { message.value = "导入失败：${it.message}" }
            busy.value = false
        }
    }

    fun export(uri: Uri, file: File) {
        viewModelScope.launch {
            container.backupManager.exportTo(uri, file)
                .onSuccess { message.value = "已导出到所选位置" }
                .onFailure { message.value = "导出失败：${it.message}" }
        }
    }

    fun delete(file: File) {
        if (container.backupManager.deleteBackup(file)) {
            refresh()
            message.value = "已删除备份"
        }
    }

    fun saveAuto(enabled: Boolean, hour: Int, keep: Int, includeApiKey: Boolean) {
        viewModelScope.launch {
            container.settingsStore.edit { p ->
                p[SK.AUTO_BACKUP] = enabled
                p[SK.AUTO_BACKUP_HOUR] = hour.coerceIn(0, 23)
                p[SK.AUTO_BACKUP_KEEP] = keep.coerceIn(1, 30)
                p[SK.BACKUP_INCLUDE_API_KEY] = includeApiKey
            }
            container.rescheduleWork(container.settingsStore.current())
            AppLogger.i("Backup", "自动备份设置：${if (enabled) "每天 ${hour}:00" else "关闭"}，保留 $keep 份")
        }
    }

    fun dismissMessage() { message.value = null }
    fun dismissReport() { report.value = null }
}
