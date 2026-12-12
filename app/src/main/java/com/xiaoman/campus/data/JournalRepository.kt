package com.xiaoman.campus.data

import com.xiaoman.campus.data.db.DiaryDao
import com.xiaoman.campus.data.db.DiaryEntity
import com.xiaoman.campus.data.db.NoteDao
import com.xiaoman.campus.data.db.NoteEntity
import kotlinx.coroutines.flow.Flow

class JournalRepository(
    private val noteDao: NoteDao,
    private val diaryDao: DiaryDao
) {
    fun notes(): Flow<List<NoteEntity>> = noteDao.observeAll()
    fun diaries(): Flow<List<DiaryEntity>> = diaryDao.observeAll()
    fun diariesOn(date: String): Flow<List<DiaryEntity>> = diaryDao.observeByDate(date)

    suspend fun saveNote(note: NoteEntity): Long =
        if (note.id == 0L) noteDao.insert(note) else {
            noteDao.update(note); note.id
        }

    suspend fun deleteNote(note: NoteEntity) = noteDao.delete(note)

    suspend fun saveDiary(diary: DiaryEntity): Long =
        if (diary.id == 0L) diaryDao.insert(diary.copy(updatedAt = System.currentTimeMillis()))
        else {
            diaryDao.update(diary.copy(updatedAt = System.currentTimeMillis())); diary.id
        }

    suspend fun deleteDiary(diary: DiaryEntity) = diaryDao.delete(diary)

    suspend fun getAllDiaries(): List<DiaryEntity> = diaryDao.getAll()
    suspend fun getAllNotes(): List<NoteEntity> = noteDao.getAll()

    /** 旧版本的便签页已经合并进日记；把遗留便签转成当天日记，避免内容永远看不到。 */
    suspend fun migrateNotesToDiaries() {
        val notes = noteDao.getAll()
        if (notes.isEmpty()) return
        val existed = diaryDao.getAll().map { it.content.trim() }.toMutableSet()
        notes.forEach { note ->
            val content = note.content.trim()
            if (content.isBlank() || !existed.add(content)) return@forEach
            val date = java.time.Instant.ofEpochMilli(note.createdAt)
                .atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString()
            diaryDao.insert(
                DiaryEntity(
                    date = date,
                    title = note.title.ifBlank { content.take(18) },
                    content = note.content,
                    mood = "平静",
                    tags = note.tags.ifBlank { "便签迁移" },
                    images = note.images,
                    pinned = note.pinned
                )
            )
            noteDao.delete(note)
        }
    }
    suspend fun clearAll() {
        noteDao.clear()
        diaryDao.clear()
    }

    suspend fun importAll(notes: List<NoteEntity>, diaries: List<DiaryEntity>) {
        noteDao.clear(); diaryDao.clear()
        noteDao.insertAll(notes); diaryDao.insertAll(diaries)
    }

    fun streakDays(diaries: List<DiaryEntity>): Int {
        if (diaries.isEmpty()) return 0
        val dates = diaries.map { it.date }.toSet()
        var d = java.time.LocalDate.now()
        if (d.toString() !in dates) d = d.minusDays(1)
        var streak = 0
        while (d.toString() in dates) {
            streak++
            d = d.minusDays(1)
        }
        return streak
    }
}
