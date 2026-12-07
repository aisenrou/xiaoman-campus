package com.xiaoman.campus.data

import com.xiaoman.campus.data.db.SocialLedgerDao
import com.xiaoman.campus.data.db.SocialLedgerEntity
import kotlinx.coroutines.flow.Flow

class SocialLedgerRepository(private val dao: SocialLedgerDao) {
    fun all(): Flow<List<SocialLedgerEntity>> = dao.observeAll()
    suspend fun getAll(): List<SocialLedgerEntity> = dao.getAll()

    suspend fun add(item: SocialLedgerEntity): Long {
        val type = if (item.type == "aa") "aa" else "gift"
        val share = if (type == "aa") {
            item.share.takeIf { it > 0 }
                ?: (item.amount / item.participants.coerceAtLeast(2))
        } else item.amount
        return dao.insert(
            item.copy(
                date = item.date.ifBlank { DateUtils.todayKey() },
                person = item.person.trim().take(30),
                amount = item.amount.coerceAtLeast(0.0),
                participants = item.participants.coerceAtLeast(2),
                share = share.coerceAtLeast(0.0),
                note = item.note.trim().take(200)
            )
        )
    }

    suspend fun update(item: SocialLedgerEntity) = dao.update(item)
    suspend fun delete(item: SocialLedgerEntity) = dao.delete(item)
    suspend fun clear() = dao.clear()
    suspend fun importAll(list: List<SocialLedgerEntity>) {
        dao.clear()
        dao.insertAll(list)
    }
}
