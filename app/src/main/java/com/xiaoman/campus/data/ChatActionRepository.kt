package com.xiaoman.campus.data

import com.xiaoman.campus.data.db.ChatActionDao
import com.xiaoman.campus.data.db.ChatActionEntity
import kotlinx.coroutines.flow.Flow

class ChatActionRepository(private val dao: ChatActionDao) {
    fun pending(): Flow<List<ChatActionEntity>> = dao.observePending()

    suspend fun insert(action: ChatActionEntity): Long = dao.insert(action)

    suspend fun update(action: ChatActionEntity) = dao.update(action)

    suspend fun delete(action: ChatActionEntity) = dao.delete(action)

    suspend fun getAll(): List<ChatActionEntity> = dao.getAll()

    suspend fun latestDoneQuick(): ChatActionEntity? = dao.latestDoneQuickRecord()

    suspend fun latestPendingQuick(): ChatActionEntity? = dao.latestPendingQuickRecord()

    suspend fun clear() = dao.clear()

    suspend fun importAll(list: List<ChatActionEntity>) {
        dao.clear()
        dao.insertAll(list)
    }
}
