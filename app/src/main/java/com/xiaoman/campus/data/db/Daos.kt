package com.xiaoman.campus.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY time DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE time BETWEEN :start AND :end ORDER BY time DESC")
    fun observeBetween(start: Long, end: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE time BETWEEN :start AND :end ORDER BY time DESC")
    suspend fun getBetween(start: Long, end: Long): List<TransactionEntity>

    @Query("SELECT * FROM transactions ORDER BY time DESC")
    suspend fun getAll(): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(t: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(list: List<TransactionEntity>)

    @Update
    suspend fun update(t: TransactionEntity)

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TransactionEntity?

    @Delete
    suspend fun delete(t: TransactionEntity)

    @Query("DELETE FROM transactions")
    suspend fun clear()

    @Query("SELECT externalId FROM transactions WHERE externalId != ''")
    suspend fun getExternalIds(): List<String>
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY pinned DESC, updatedAt DESC")
    fun observeAll(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes ORDER BY pinned DESC, updatedAt DESC")
    suspend fun getAll(): List<NoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(n: NoteEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(list: List<NoteEntity>)

    @Update
    suspend fun update(n: NoteEntity)

    @Delete
    suspend fun delete(n: NoteEntity)

    @Query("DELETE FROM notes")
    suspend fun clear()
}

@Dao
interface DiaryDao {
    @Query("SELECT * FROM diaries ORDER BY date DESC, updatedAt DESC")
    fun observeAll(): Flow<List<DiaryEntity>>

    @Query("SELECT * FROM diaries WHERE date = :date ORDER BY updatedAt DESC")
    fun observeByDate(date: String): Flow<List<DiaryEntity>>

    @Query("SELECT * FROM diaries ORDER BY date DESC, updatedAt DESC")
    suspend fun getAll(): List<DiaryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(d: DiaryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(list: List<DiaryEntity>)

    @Update
    suspend fun update(d: DiaryEntity)

    @Delete
    suspend fun delete(d: DiaryEntity)

    @Query("DELETE FROM diaries")
    suspend fun clear()
}

@Dao
interface CustomFoodDao {
    @Query("SELECT * FROM custom_foods ORDER BY id DESC")
    fun observeAll(): Flow<List<CustomFoodEntity>>

    @Query("SELECT * FROM custom_foods ORDER BY id DESC")
    suspend fun getAll(): List<CustomFoodEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(f: CustomFoodEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(list: List<CustomFoodEntity>)

    @Delete
    suspend fun delete(f: CustomFoodEntity)

    @Query("DELETE FROM custom_foods")
    suspend fun clear()
}

@Dao
interface MealDao {
    @Query("SELECT * FROM meal_entries WHERE date = :date ORDER BY time ASC")
    fun observeByDate(date: String): Flow<List<MealEntryEntity>>

    @Query("SELECT * FROM meal_entries WHERE date = :date ORDER BY time ASC")
    suspend fun getByDate(date: String): List<MealEntryEntity>

    @Query("SELECT * FROM meal_entries WHERE date BETWEEN :startDate AND :endDate ORDER BY time ASC")
    fun observeBetween(startDate: String, endDate: String): Flow<List<MealEntryEntity>>

    @Query("SELECT * FROM meal_entries WHERE date BETWEEN :startDate AND :endDate ORDER BY time ASC")
    suspend fun getBetween(startDate: String, endDate: String): List<MealEntryEntity>

    @Query("SELECT * FROM meal_entries ORDER BY time DESC")
    suspend fun getAll(): List<MealEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(m: MealEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(list: List<MealEntryEntity>)

    @Update
    suspend fun update(m: MealEntryEntity)

    @Query("SELECT * FROM meal_entries WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): MealEntryEntity?

    @Delete
    suspend fun delete(m: MealEntryEntity)

    @Query("DELETE FROM meal_entries")
    suspend fun clear()
}

@Dao
interface CourseDao {
    @Query("SELECT * FROM courses ORDER BY dayOfWeek ASC, startSlot ASC")
    fun observeAll(): Flow<List<CourseEntity>>

    @Query("SELECT * FROM courses ORDER BY dayOfWeek ASC, startSlot ASC")
    suspend fun getAll(): List<CourseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(c: CourseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(list: List<CourseEntity>)

    @Update
    suspend fun update(c: CourseEntity)

    @Delete
    suspend fun delete(c: CourseEntity)

    @Query("DELETE FROM courses")
    suspend fun clear()
}

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_messages ORDER BY time ASC")
    fun observeAll(): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages ORDER BY time ASC")
    suspend fun getAll(): List<ChatMessageEntity>

    @Query("SELECT * FROM chat_messages ORDER BY time DESC LIMIT :n")
    suspend fun getRecent(n: Int): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(m: ChatMessageEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(list: List<ChatMessageEntity>)

    @Query("DELETE FROM chat_messages")
    suspend fun clear()

    @Query("DELETE FROM chat_messages WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface WaterDao {
    @Query("SELECT * FROM water_logs WHERE date = :date")
    fun observeByDate(date: String): Flow<List<WaterLogEntity>>

    @Query("SELECT * FROM water_logs WHERE date = :date")
    suspend fun getByDate(date: String): List<WaterLogEntity>

    @Query("SELECT * FROM water_logs ORDER BY time DESC")
    suspend fun getAll(): List<WaterLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(w: WaterLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(list: List<WaterLogEntity>)

    @Query("DELETE FROM water_logs WHERE date = :date")
    suspend fun clearByDate(date: String)

    @Query("DELETE FROM water_logs")
    suspend fun clear()
}

@Dao
interface ScheduleExceptionDao {
    @Query("SELECT * FROM schedule_exceptions ORDER BY date ASC, createdAt ASC")
    fun observeAll(): Flow<List<ScheduleExceptionEntity>>

    @Query("SELECT * FROM schedule_exceptions ORDER BY date ASC, createdAt ASC")
    suspend fun getAll(): List<ScheduleExceptionEntity>

    @Query("SELECT * FROM schedule_exceptions WHERE date BETWEEN :start AND :end ORDER BY date ASC")
    suspend fun getBetween(start: String, end: String): List<ScheduleExceptionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(e: ScheduleExceptionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(list: List<ScheduleExceptionEntity>)

    @Update
    suspend fun update(e: ScheduleExceptionEntity)

    @Delete
    suspend fun delete(e: ScheduleExceptionEntity)

    @Query("DELETE FROM schedule_exceptions")
    suspend fun clear()
}

@Dao
interface TodoDao {
    @Query("SELECT * FROM todos ORDER BY done ASC, dueDate ASC, createdAt DESC")
    fun observeAll(): Flow<List<TodoEntity>>

    @Query("SELECT * FROM todos ORDER BY done ASC, dueDate ASC, createdAt DESC")
    suspend fun getAll(): List<TodoEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(t: TodoEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(list: List<TodoEntity>)

    @Update
    suspend fun update(t: TodoEntity)

    @Delete
    suspend fun delete(t: TodoEntity)

    @Query("DELETE FROM todos")
    suspend fun clear()
}

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memories ORDER BY pinned DESC, importance DESC, updatedAt DESC")
    fun observeAll(): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories ORDER BY pinned DESC, importance DESC, updatedAt DESC")
    suspend fun getAll(): List<MemoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(m: MemoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(list: List<MemoryEntity>)

    @Update
    suspend fun update(m: MemoryEntity)

    @Delete
    suspend fun delete(m: MemoryEntity)

    @Query("UPDATE memories SET lastUsedAt = :time WHERE id IN (:ids)")
    suspend fun touch(ids: List<Long>, time: Long = System.currentTimeMillis())

    @Query("DELETE FROM memories")
    suspend fun clear()
}

@Dao
interface AutoLedgerDao {
    @Query("SELECT * FROM auto_ledger_candidates WHERE status = 'pending' ORDER BY time DESC")
    fun observePending(): Flow<List<AutoLedgerCandidateEntity>>

    @Query("SELECT * FROM auto_ledger_candidates ORDER BY time DESC")
    suspend fun getAll(): List<AutoLedgerCandidateEntity>

    @Query("SELECT * FROM auto_ledger_candidates WHERE status = 'pending' ORDER BY time DESC")
    suspend fun getPending(): List<AutoLedgerCandidateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(c: AutoLedgerCandidateEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(list: List<AutoLedgerCandidateEntity>)

    @Update
    suspend fun update(c: AutoLedgerCandidateEntity)

    @Delete
    suspend fun delete(c: AutoLedgerCandidateEntity)

    @Query("DELETE FROM auto_ledger_candidates")
    suspend fun clear()
}

@Dao
interface BodyMetricDao {
    @Query("SELECT * FROM body_metrics ORDER BY time DESC")
    fun observeAll(): Flow<List<BodyMetricEntity>>

    @Query("SELECT * FROM body_metrics ORDER BY time DESC")
    suspend fun getAll(): List<BodyMetricEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(m: BodyMetricEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(list: List<BodyMetricEntity>)

    @Delete
    suspend fun delete(m: BodyMetricEntity)

    @Query("DELETE FROM body_metrics")
    suspend fun clear()
}

@Dao
interface SupplementLogDao {
    @Query("SELECT * FROM supplement_logs WHERE date = :date ORDER BY time DESC")
    fun observeByDate(date: String): Flow<List<SupplementLogEntity>>

    @Query("SELECT * FROM supplement_logs ORDER BY time DESC")
    suspend fun getAll(): List<SupplementLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(s: SupplementLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(list: List<SupplementLogEntity>)

    @Delete
    suspend fun delete(s: SupplementLogEntity)

    @Query("DELETE FROM supplement_logs")
    suspend fun clear()
}

@Dao
interface SocialLedgerDao {
    @Query("SELECT * FROM social_ledger ORDER BY time DESC")
    fun observeAll(): Flow<List<SocialLedgerEntity>>

    @Query("SELECT * FROM social_ledger ORDER BY time DESC")
    suspend fun getAll(): List<SocialLedgerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(s: SocialLedgerEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(list: List<SocialLedgerEntity>)

    @Update
    suspend fun update(s: SocialLedgerEntity)

    @Delete
    suspend fun delete(s: SocialLedgerEntity)

    @Query("DELETE FROM social_ledger")
    suspend fun clear()
}

@Dao
interface ChatActionDao {
    @Query("SELECT * FROM chat_actions WHERE status = 'pending' ORDER BY createdAt ASC")
    fun observePending(): Flow<List<ChatActionEntity>>

    @Query("SELECT * FROM chat_actions ORDER BY createdAt DESC")
    suspend fun getAll(): List<ChatActionEntity>

    @Query("SELECT * FROM chat_actions WHERE type = 'quick_record' AND status = 'done' ORDER BY createdAt DESC LIMIT 1")
    suspend fun latestDoneQuickRecord(): ChatActionEntity?

    @Query("SELECT * FROM chat_actions WHERE type = 'quick_record' AND status = 'pending' ORDER BY createdAt DESC LIMIT 1")
    suspend fun latestPendingQuickRecord(): ChatActionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(a: ChatActionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(list: List<ChatActionEntity>)

    @Update
    suspend fun update(a: ChatActionEntity)

    @Delete
    suspend fun delete(a: ChatActionEntity)


    @Query("DELETE FROM chat_actions")
    suspend fun clear()
}

@Dao
interface XiaomanDiaryDao {
    @Query("SELECT * FROM xiaoman_diaries ORDER BY date DESC")
    fun observeAll(): Flow<List<XiaomanDiaryEntity>>

    @Query("SELECT * FROM xiaoman_diaries ORDER BY date DESC")
    suspend fun getAll(): List<XiaomanDiaryEntity>

    @Query("SELECT * FROM xiaoman_diaries WHERE date = :date LIMIT 1")
    suspend fun getByDate(date: String): XiaomanDiaryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(d: XiaomanDiaryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(list: List<XiaomanDiaryEntity>)

    @Update
    suspend fun update(d: XiaomanDiaryEntity)

    @Delete
    suspend fun delete(d: XiaomanDiaryEntity)

    @Query("DELETE FROM xiaoman_diaries")
    suspend fun clear()
}

@Dao
interface PomodoroDao {
    @Query("SELECT * FROM pomodoro_sessions ORDER BY startedAt DESC")
    fun observeAll(): Flow<List<PomodoroSessionEntity>>

    @Query("SELECT * FROM pomodoro_sessions WHERE startedAt BETWEEN :start AND :end ORDER BY startedAt DESC")
    fun observeBetween(start: Long, end: Long): Flow<List<PomodoroSessionEntity>>

    @Query("SELECT * FROM pomodoro_sessions ORDER BY startedAt DESC")
    suspend fun getAll(): List<PomodoroSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(s: PomodoroSessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(list: List<PomodoroSessionEntity>)

    @Delete
    suspend fun delete(s: PomodoroSessionEntity)

    @Query("DELETE FROM pomodoro_sessions")
    suspend fun clear()
}

@Dao
interface CountdownDao {
    @Query("SELECT * FROM countdowns ORDER BY pinned DESC, date ASC")
    fun observeAll(): Flow<List<CountdownEntity>>

    @Query("SELECT * FROM countdowns ORDER BY pinned DESC, date ASC")
    suspend fun getAll(): List<CountdownEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(c: CountdownEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(list: List<CountdownEntity>)

    @Update
    suspend fun update(c: CountdownEntity)

    @Delete
    suspend fun delete(c: CountdownEntity)

    @Query("DELETE FROM countdowns")
    suspend fun clear()
}
