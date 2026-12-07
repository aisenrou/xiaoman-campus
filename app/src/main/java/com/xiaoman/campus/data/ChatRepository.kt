package com.xiaoman.campus.data

import com.xiaoman.campus.data.db.ChatDao
import com.xiaoman.campus.data.db.ChatMessageEntity
import kotlinx.coroutines.flow.Flow

class ChatRepository(private val dao: ChatDao) {
    fun messages(): Flow<List<ChatMessageEntity>> = dao.observeAll()

    suspend fun recent(limit: Int = 20): List<ChatMessageEntity> = dao.getRecent(limit).reversed()

    suspend fun addUser(content: String): Long {
        AppLogger.i("Chat", "用户发送 ${content.length} 字")
        return dao.insert(ChatMessageEntity(role = "user", content = content))
    }

    suspend fun addAssistant(content: String, proactive: Boolean = false, error: Boolean = false): Long {
        AppLogger.i("Chat", if (proactive) "AI 主动发言 ${content.length} 字" else "AI 回复 ${content.length} 字")
        return dao.insert(
            ChatMessageEntity(
                role = "assistant", content = content, time = System.currentTimeMillis(),
                proactive = proactive, error = error
            )
        )
    }

    suspend fun addSystem(content: String): Long {
        AppLogger.i("Chat", "系统记录：${content.take(40)}")
        return dao.insert(ChatMessageEntity(role = "system", content = content))
    }

    suspend fun clear() {
        dao.clear()
        AppLogger.i("Chat", "聊天记录已清空")
    }

    suspend fun getAll(): List<ChatMessageEntity> = dao.getAll()

    suspend fun importAll(list: List<ChatMessageEntity>) {
        dao.clear(); dao.insertAll(list)
    }
}
