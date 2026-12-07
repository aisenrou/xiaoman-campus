package com.xiaoman.campus.data

import com.xiaoman.campus.data.db.XiaomanDiaryDao
import com.xiaoman.campus.data.db.XiaomanDiaryEntity
import kotlinx.coroutines.flow.Flow

class XiaomanDiaryRepository(private val dao: XiaomanDiaryDao) {
    fun diaries(): Flow<List<XiaomanDiaryEntity>> = dao.observeAll()

    suspend fun getAll(): List<XiaomanDiaryEntity> = dao.getAll()

    suspend fun getByDate(date: String): XiaomanDiaryEntity? = dao.getByDate(date)

    suspend fun save(date: String, content: String): Long {
        val existing = dao.getByDate(date)
        return if (existing == null) {
            dao.insert(XiaomanDiaryEntity(date = date, content = content))
        } else {
            dao.update(existing.copy(content = content, updatedAt = System.currentTimeMillis()))
            existing.id
        }
    }

    suspend fun delete(diary: XiaomanDiaryEntity) = dao.delete(diary)

    suspend fun clear() = dao.clear()

    suspend fun importAll(list: List<XiaomanDiaryEntity>) {
        dao.clear()
        dao.insertAll(list)
    }
}
