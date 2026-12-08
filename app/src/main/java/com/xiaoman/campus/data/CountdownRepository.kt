package com.xiaoman.campus.data

import com.xiaoman.campus.data.db.CountdownDao
import com.xiaoman.campus.data.db.CountdownEntity
import kotlinx.coroutines.flow.Flow

class CountdownRepository(private val dao: CountdownDao) {
    fun observeAll(): Flow<List<CountdownEntity>> = dao.observeAll()

    suspend fun getAll(): List<CountdownEntity> = dao.getAll()

    suspend fun add(item: CountdownEntity): Long = dao.insert(item)

    suspend fun update(item: CountdownEntity) =
        dao.update(item.copy(updatedAt = System.currentTimeMillis()))

    suspend fun delete(item: CountdownEntity) = dao.delete(item)

    suspend fun clear() = dao.clear()

    suspend fun importAll(list: List<CountdownEntity>) {
        dao.clear()
        dao.insertAll(list)
    }
}
