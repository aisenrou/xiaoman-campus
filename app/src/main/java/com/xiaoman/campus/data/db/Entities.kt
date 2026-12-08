package com.xiaoman.campus.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String = "expense", // expense / income
    val amount: Double = 0.0,
    val category: String = "其他",
    val account: String = "微信",
    val tags: String = "",
    val note: String = "",
    val time: Long = System.currentTimeMillis(),
    val source: String = "manual", // manual / ai / fixed / bill
    @ColumnInfo(defaultValue = "''") val externalId: String = "" // 账单导入去重用
)

@Serializable
@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String = "",
    val content: String = "",
    val color: Int = 0,
    val pinned: Boolean = false,
    val tags: String = "",
    @ColumnInfo(defaultValue = "''") val images: String = "", // 本地图片路径，逗号分隔
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "diaries")
data class DiaryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String = "", // yyyy-MM-dd
    val title: String = "",
    val content: String = "",
    val mood: String = "平静",
    val weather: String = "晴",
    val tags: String = "",
    @ColumnInfo(defaultValue = "''") val images: String = "",
    val pinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "custom_foods")
data class CustomFoodEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String = "",
    val aliases: String = "",
    val category: String = "其他",
    val unit: String = "份",
    val servingGrams: Int = 100,
    val kcal: Double = 0.0,
    val protein: Double = 0.0,
    val fat: Double = 0.0,
    val carbs: Double = 0.0,
    val sugar: Double = 0.0,
    val sodium: Double = 0.0,
    val fiber: Double = 0.0,
    val va: Double = 0.0,
    val vc: Double = 0.0,
    val ve: Double = 0.0,
    val vb1: Double = 0.0,
    val vb2: Double = 0.0,
    val calcium: Double = 0.0,
    val iron: Double = 0.0,
    val zinc: Double = 0.0,
    val potassium: Double = 0.0
)

@Serializable
@Entity(tableName = "meal_entries")
data class MealEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String = "", // yyyy-MM-dd
    val time: Long = System.currentTimeMillis(),
    val mealType: String = "午餐",
    val foodId: String = "",
    val foodName: String = "",
    val category: String = "",
    val grams: Double = 0.0,
    val kcal: Double = 0.0,
    val protein: Double = 0.0,
    val fat: Double = 0.0,
    val carbs: Double = 0.0,
    val sugar: Double = 0.0,
    val sodium: Double = 0.0,
    val fiber: Double = 0.0,
    val va: Double = 0.0,
    val vc: Double = 0.0,
    val ve: Double = 0.0,
    val vb1: Double = 0.0,
    val vb2: Double = 0.0,
    val calcium: Double = 0.0,
    val iron: Double = 0.0,
    val zinc: Double = 0.0,
    val potassium: Double = 0.0,
    val note: String = ""
)

@Serializable
@Entity(tableName = "courses")
data class CourseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String = "",
    val teacher: String = "",
    val location: String = "",
    val dayOfWeek: Int = 1, // 1 = 周一
    val startSlot: Int = 1,
    val endSlot: Int = 2,
    val startWeek: Int = 1,
    val endWeek: Int = 16,
    val weekType: String = "ALL", // ALL / ODD / EVEN
    val color: Int = 0,
    val note: String = ""
)

@Serializable
@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String = "user", // user / assistant / system
    val content: String = "",
    val time: Long = System.currentTimeMillis(),
    val proactive: Boolean = false,
    val error: Boolean = false
)

@Serializable
@Entity(tableName = "water_logs")
data class WaterLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String = "",
    val ml: Int = 0,
    val time: Long = System.currentTimeMillis()
)

/**
 * 课表临时调整：
 * DAY_MAP 调休（某天按周几上课，mappedDayOfWeek=0 表示休息）
 * MOVE 窜课（某天的某门课换时间/教室）
 * ADD 补课（某天临时加一门课）
 * CANCEL 停课（某天取消某门课）
 */
@Serializable
@Entity(tableName = "schedule_exceptions")
data class ScheduleExceptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String = "", // yyyy-MM-dd
    val type: String = "DAY_MAP",
    val sourceCourseId: Long = 0,
    val name: String = "",
    val teacher: String = "",
    val location: String = "",
    val mappedDayOfWeek: Int = 0,
    val startSlot: Int = 0,
    val endSlot: Int = 0,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "pomodoro_sessions")
data class PomodoroSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val task: String = "",
    val category: String = "学习",
    val plannedMinutes: Int = 25,
    val actualSeconds: Int = 0,
    val startedAt: Long = System.currentTimeMillis(),
    val endedAt: Long = System.currentTimeMillis(),
    val completed: Boolean = false,
    val strictMode: Boolean = false,
    val overlayMode: Boolean = false,
    val note: String = ""
)

@Serializable
@Entity(tableName = "todos")
data class TodoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String = "",
    val detail: String = "",
    val dueDate: String = "", // yyyy-MM-dd
    val courseName: String = "",
    val priority: String = "normal", // normal / high
    val done: Boolean = false,
    val source: String = "manual", // manual / ai
    @ColumnInfo(defaultValue = "''") val images: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long = 0L
)

@Serializable
@Entity(tableName = "countdowns")
data class CountdownEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String = "",
    val date: String = "", // yyyy-MM-dd
    val type: String = "countdown", // countdown / anniversary
    val note: String = "",
    val repeatYearly: Boolean = false,
    val color: Int = 0,
    val pinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "auto_ledger_candidates")
data class AutoLedgerCandidateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String = "",
    val appName: String = "",
    val title: String = "",
    val text: String = "",
    val amount: Double = 0.0,
    val direction: String = "expense",
    val time: Long = System.currentTimeMillis(),
    val status: String = "pending", // pending / confirmed / rejected
    val externalKey: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "memories")
data class MemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String = "习惯",
    val content: String = "",
    val keywords: String = "",
    val importance: Int = 2,
    val source: String = "chat", // chat / data / manual
    val pinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val lastUsedAt: Long = 0L
)

@Serializable
@Entity(tableName = "xiaoman_diaries")
data class XiaomanDiaryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String = "",
    val content: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "body_metrics")
data class BodyMetricEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String = "",
    val time: Long = System.currentTimeMillis(),
    val heightCm: Double = 0.0,
    val weightKg: Double = 0.0,
    val note: String = ""
)

@Serializable
@Entity(tableName = "supplement_logs")
data class SupplementLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String = "",
    val time: Long = System.currentTimeMillis(),
    val name: String = "",
    val dosage: String = "",
    val note: String = ""
)

@Serializable
@Entity(tableName = "social_ledger")
data class SocialLedgerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String = "",
    val time: Long = System.currentTimeMillis(),
    val type: String = "gift", // gift / aa
    val direction: String = "out", // out: 我给出 / 垫付；in: 我收到
    val person: String = "",
    val amount: Double = 0.0,
    val participants: Int = 2,
    val share: Double = 0.0,
    val note: String = "",
    val settled: Boolean = false
)

@Serializable
@Entity(tableName = "chat_actions")
data class ChatActionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String = "", // quick_record / schedule / todo
    val summary: String = "",
    val payload: String = "",
    val status: String = "pending", // pending / done / reverted / rejected / failed
    val result: String = "",
    val sourceText: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
