package com.xiaoman.campus.data

import com.xiaoman.campus.data.db.AutoLedgerCandidateEntity
import com.xiaoman.campus.data.db.AutoLedgerDao
import kotlinx.coroutines.flow.Flow

class AutoLedgerRepository(private val dao: AutoLedgerDao) {
    fun pending(): Flow<List<AutoLedgerCandidateEntity>> = dao.observePending()
    suspend fun getPending(): List<AutoLedgerCandidateEntity> = dao.getPending()
    suspend fun getAll(): List<AutoLedgerCandidateEntity> = dao.getAll()
    suspend fun add(c: AutoLedgerCandidateEntity): Long = dao.insert(c)
    suspend fun update(c: AutoLedgerCandidateEntity) = dao.update(c)
    suspend fun delete(c: AutoLedgerCandidateEntity) = dao.delete(c)
    suspend fun clear() = dao.clear()
    suspend fun importAll(list: List<AutoLedgerCandidateEntity>) {
        dao.clear()
        dao.insertAll(list)
    }

    suspend fun isDuplicate(externalKey: String, time: Long): Boolean =
        dao.getAll().any { it.externalKey == externalKey && kotlin.math.abs(it.time - time) < 10 * 60_000L }
}
