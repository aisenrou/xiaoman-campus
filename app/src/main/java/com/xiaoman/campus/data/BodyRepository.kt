package com.xiaoman.campus.data

import com.xiaoman.campus.data.db.BodyMetricDao
import com.xiaoman.campus.data.db.BodyMetricEntity
import com.xiaoman.campus.data.db.SupplementLogDao
import com.xiaoman.campus.data.db.SupplementLogEntity
import kotlinx.coroutines.flow.Flow

class BodyMetricsRepository(private val dao: BodyMetricDao) {
    fun observeAll(): Flow<List<BodyMetricEntity>> = dao.observeAll()
    suspend fun getAll(): List<BodyMetricEntity> = dao.getAll()

    suspend fun add(heightCm: Double, weightKg: Double, note: String = "", time: Long = System.currentTimeMillis()): Long =
        dao.insert(
            BodyMetricEntity(
                date = DateUtils.todayKey(),
                time = time,
                heightCm = heightCm.coerceIn(0.0, 260.0),
                weightKg = weightKg.coerceIn(0.0, 400.0),
                note = note
            )
        )

    suspend fun delete(metric: BodyMetricEntity) = dao.delete(metric)
    suspend fun clear() = dao.clear()
    suspend fun importAll(list: List<BodyMetricEntity>) {
        dao.clear()
        dao.insertAll(list)
    }
}

class SupplementRepository(private val dao: SupplementLogDao) {
    fun today(): Flow<List<SupplementLogEntity>> = dao.observeByDate(DateUtils.todayKey())
    suspend fun getAll(): List<SupplementLogEntity> = dao.getAll()

    suspend fun add(name: String, dosage: String = "", note: String = "", date: String = DateUtils.todayKey()): Long =
        dao.insert(
            SupplementLogEntity(
                date = date,
                name = name.trim().ifBlank { "补剂" }.take(40),
                dosage = dosage.trim().take(40),
                note = note
            )
        )

    suspend fun delete(item: SupplementLogEntity) = dao.delete(item)
    suspend fun clear() = dao.clear()
    suspend fun importAll(list: List<SupplementLogEntity>) {
        dao.clear()
        dao.insertAll(list)
    }
}
