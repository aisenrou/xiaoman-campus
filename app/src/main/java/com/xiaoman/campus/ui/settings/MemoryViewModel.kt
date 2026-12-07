package com.xiaoman.campus.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.db.MemoryEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MemoryViewModel(private val container: AppContainer) : ViewModel() {
    val memories = container.memoryRepository.memories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun save(content: String, category: String, importance: Int, pinned: Boolean, editing: MemoryEntity?) {
        val text = content.trim()
        if (text.length < 2) return
        viewModelScope.launch {
            if (editing == null) {
                container.memoryRepository.add(
                    content = text,
                    category = category,
                    importance = importance,
                    source = "manual",
                    pinned = pinned
                )
            } else {
                container.memoryRepository.update(
                    editing.copy(
                        content = text,
                        category = category,
                        importance = importance,
                        pinned = pinned
                    )
                )
            }
        }
    }

    fun togglePin(memory: MemoryEntity) {
        viewModelScope.launch { container.memoryRepository.update(memory.copy(pinned = !memory.pinned)) }
    }

    fun delete(memory: MemoryEntity) {
        viewModelScope.launch { container.memoryRepository.delete(memory) }
    }
}
