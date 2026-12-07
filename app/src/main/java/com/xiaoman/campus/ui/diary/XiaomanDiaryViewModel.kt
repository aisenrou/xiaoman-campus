package com.xiaoman.campus.ui.diary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.AppLogger
import com.xiaoman.campus.data.db.XiaomanDiaryEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class XiaomanDiaryViewModel(private val container: AppContainer) : ViewModel() {
    val settings = container.settingsStore.flow
    val diaries = container.xiaomanDiaryRepository.diaries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val generating = MutableStateFlow(false)
    val message = MutableStateFlow<String?>(null)

    fun generateToday() {
        if (generating.value) return
        viewModelScope.launch {
            generating.value = true
            message.value = null
            container.xiaomanDiaryService.generateToday(force = true)
                .onSuccess { diary ->
                    message.value = if (diary == null) "今天还没有聊天，写不出日记" else "今天的日记写好了"
                }
                .onFailure {
                    AppLogger.w("XiaomanDiary", "手动生成失败：${it.message}")
                    message.value = it.message?.take(80) ?: "这次没写成"
                }
            generating.value = false
        }
    }

    fun delete(diary: XiaomanDiaryEntity) {
        viewModelScope.launch {
            container.xiaomanDiaryRepository.delete(diary)
        }
    }
}
