package com.xiaoman.campus.data.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.xiaoman.campus.data.AppLogger
import com.xiaoman.campus.data.SK
import com.xiaoman.campus.data.SettingsStore
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

data class HealthSnapshot(
    val steps: Long = 0,
    val distanceKm: Double = 0.0,
    val activeCalories: Double = 0.0,
    val sleepMinutes: Int = 0,
    val spo2Avg: Double = 0.0,
    val spo2Min: Double = 0.0,
    val heartRateAvg: Int = 0,
    val heartRateMin: Int = 0,
    val heartRateMax: Int = 0,
    val respiratoryRate: Double = 0.0,
    val updatedAt: Long = System.currentTimeMillis(),
    val source: String = "health_connect"
) {
    val hasAny: Boolean
        get() = steps > 0 || sleepMinutes > 0 || spo2Avg > 0 || heartRateAvg > 0

    fun dateLabel(): String = runCatching {
        Instant.ofEpochMilli(updatedAt).atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("M月d日"))
    }.getOrDefault("")

    fun summaryText(): String = buildString {
        if (steps > 0) append("今天 ${steps} 步")
        if (distanceKm > 0) {
            if (isNotEmpty()) append("，")
            append("${"%.1f".format(distanceKm)} 公里")
        }
        if (activeCalories > 0) {
            if (isNotEmpty()) append("，")
            append("活动消耗 ${activeCalories.roundToInt()} kcal")
        }
        if (sleepMinutes > 0) {
            if (isNotEmpty()) append("；")
            append("最近睡眠 ${sleepMinutes / 60} 小时 ${sleepMinutes % 60} 分")
        }
        if (spo2Avg > 0) {
            if (isNotEmpty()) append("；")
            append("血氧平均 ${"%.0f".format(spo2Avg)}%")
            if (spo2Min > 0) append("，最低 ${"%.0f".format(spo2Min)}%")
        }
        if (heartRateAvg > 0) {
            if (isNotEmpty()) append("；")
            append("心率平均 $heartRateAvg 次/分（$heartRateMin-$heartRateMax）")
        }
        if (respiratoryRate > 0) {
            if (isNotEmpty()) append("；")
            append("呼吸频率 ${"%.1f".format(respiratoryRate)} 次/分")
        }
    }
}

/** 通过系统 Health Connect 读取小米/OPPO/Google Fit 等健康 App 同步过来的数据。 */
class HealthConnectRepository(private val context: Context, private val settingsStore: SettingsStore) {

    val permissions: Set<String> = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(DistanceRecord::class),
        HealthPermission.getReadPermission(ActiveCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class),
        HealthPermission.getReadPermission(OxygenSaturationRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class),
        HealthPermission.getReadPermission(RespiratoryRateRecord::class)
    )

    fun status(): Int = runCatching { HealthConnectClient.getSdkStatus(context) }.getOrDefault(0)

    private fun clientOrNull(): HealthConnectClient? = runCatching {
        if (status() != HealthConnectClient.SDK_AVAILABLE) null
        else HealthConnectClient.getOrCreate(context)
    }.getOrNull()

    suspend fun grantedPermissions(): Set<String> = runCatching {
        clientOrNull()?.permissionController?.getGrantedPermissions().orEmpty()
    }.getOrDefault(emptySet())

    suspend fun hasPermissions(): Boolean = grantedPermissions().containsAll(permissions)

    suspend fun snapshotOrNull(): HealthSnapshot? = runCatching {
        val client = clientOrNull() ?: return null
        val granted = client.permissionController.getGrantedPermissions()
        if (!granted.containsAll(permissions)) return null
        val zone = ZoneId.systemDefault()
        val todayStart = LocalDate.now().atStartOfDay(zone).toInstant()
        val now = Instant.now()

        val steps = client.readRecords(
            ReadRecordsRequest(StepsRecord::class, TimeRangeFilter.between(todayStart, now), pageSize = 5000)
        ).records.sumOf { it.count }

        val distance = client.readRecords(
            ReadRecordsRequest(DistanceRecord::class, TimeRangeFilter.between(todayStart, now), pageSize = 5000)
        ).records.sumOf { it.distance.inKilometers }

        val calories = client.readRecords(
            ReadRecordsRequest(ActiveCaloriesBurnedRecord::class, TimeRangeFilter.between(todayStart, now), pageSize = 5000)
        ).records.sumOf { it.energy.inKilocalories }

        val sleepSessions = client.readRecords(
            ReadRecordsRequest(
                SleepSessionRecord::class,
                TimeRangeFilter.between(now.minus(30, ChronoUnit.HOURS), now),
                pageSize = 500
            )
        ).records
        val sleepMinutes = sleepSessions.sumOf {
            ChronoUnit.MINUTES.between(it.startTime, it.endTime).toInt().coerceAtLeast(0)
        }.coerceAtMost(16 * 60)

        val spo2Records = client.readRecords(
            ReadRecordsRequest(
                OxygenSaturationRecord::class,
                TimeRangeFilter.between(now.minus(24, ChronoUnit.HOURS), now),
                pageSize = 5000
            )
        ).records.map { it.percentage.value }
        val spo2Avg = if (spo2Records.isEmpty()) 0.0 else spo2Records.average()
        val spo2Min = spo2Records.minOrNull() ?: 0.0

        val heartSamples = client.readRecords(
            ReadRecordsRequest(
                HeartRateRecord::class,
                TimeRangeFilter.between(now.minus(24, ChronoUnit.HOURS), now),
                pageSize = 5000
            )
        ).records.flatMap { it.samples }.map { it.beatsPerMinute }
        val heartAvg = if (heartSamples.isEmpty()) 0 else heartSamples.average().roundToInt()
        val heartMin = heartSamples.minOrNull()?.toInt() ?: 0
        val heartMax = heartSamples.maxOrNull()?.toInt() ?: 0

        val respiratory = client.readRecords(
            ReadRecordsRequest(
                RespiratoryRateRecord::class,
                TimeRangeFilter.between(now.minus(24, ChronoUnit.HOURS), now),
                pageSize = 5000
            )
        ).records.map { it.rate }.let { if (it.isEmpty()) 0.0 else it.average() }

        HealthSnapshot(
            steps = steps,
            distanceKm = distance,
            activeCalories = calories,
            sleepMinutes = sleepMinutes,
            spo2Avg = spo2Avg,
            spo2Min = spo2Min,
            heartRateAvg = heartAvg,
            heartRateMin = heartMin,
            heartRateMax = heartMax,
            respiratoryRate = respiratory
        )
    }.onFailure {
        AppLogger.w("Health", "读取 Health Connect 失败：${it.message}")
    }.getOrNull()

    /** 保存从健康 App 截图识别或手动填写的快照，作为 Health Connect 的兜底。 */
    suspend fun saveManualSnapshot(snapshot: HealthSnapshot) {
        val json = JSONObject().apply {
            put("steps", snapshot.steps)
            put("distanceKm", snapshot.distanceKm)
            put("activeCalories", snapshot.activeCalories)
            put("sleepMinutes", snapshot.sleepMinutes)
            put("spo2Avg", snapshot.spo2Avg)
            put("spo2Min", snapshot.spo2Min)
            put("heartRateAvg", snapshot.heartRateAvg)
            put("heartRateMin", snapshot.heartRateMin)
            put("heartRateMax", snapshot.heartRateMax)
            put("respiratoryRate", snapshot.respiratoryRate)
            put("updatedAt", snapshot.updatedAt)
        }.toString()
        settingsStore.setString(SK.HEALTH_MANUAL_SNAPSHOT, json)
    }

    suspend fun clearManualSnapshot() {
        settingsStore.setString(SK.HEALTH_MANUAL_SNAPSHOT, "")
    }

    suspend fun manualSnapshot(): HealthSnapshot? = runCatching {
        val raw = settingsStore.current().healthManualSnapshot
        if (raw.isBlank()) return null
        val o = JSONObject(raw)
        HealthSnapshot(
            steps = o.optLong("steps", 0),
            distanceKm = o.optDouble("distanceKm", 0.0),
            activeCalories = o.optDouble("activeCalories", 0.0),
            sleepMinutes = o.optInt("sleepMinutes", 0),
            spo2Avg = o.optDouble("spo2Avg", 0.0),
            spo2Min = o.optDouble("spo2Min", 0.0),
            heartRateAvg = o.optInt("heartRateAvg", 0),
            heartRateMin = o.optInt("heartRateMin", 0),
            heartRateMax = o.optInt("heartRateMax", 0),
            respiratoryRate = o.optDouble("respiratoryRate", 0.0),
            updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
            source = "manual"
        )
    }.getOrNull()

    /** 优先用 Health Connect，没有数据时退回截图/手动快照。 */
    suspend fun effectiveSnapshot(): HealthSnapshot? {
        val live = snapshotOrNull()
        if (live != null && live.hasAny) return live
        return manualSnapshot()
    }
}
