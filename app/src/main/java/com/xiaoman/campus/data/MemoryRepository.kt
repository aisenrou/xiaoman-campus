package com.xiaoman.campus.data

import com.xiaoman.campus.data.db.MemoryDao
import com.xiaoman.campus.data.db.MemoryEntity
import kotlinx.coroutines.flow.Flow

class MemoryRepository(private val dao: MemoryDao) {
    fun memories(): Flow<List<MemoryEntity>> = dao.observeAll()

    suspend fun getAll(): List<MemoryEntity> = dao.getAll()

    suspend fun add(
        content: String,
        category: String = "习惯",
        keywords: String = "",
        importance: Int = 2,
        source: String = "chat",
        pinned: Boolean = false
    ): Long {
        val clean = content.trim().take(1200)
        if (clean.length < 2) return 0
        val existing = dao.getAll()
        val similar = existing.firstOrNull { sameMemory(it.content, clean) }
        if (similar != null) {
            dao.update(
                similar.copy(
                    content = if (clean.length > similar.content.length) clean else similar.content,
                    keywords = (similar.keywords + "," + keywords).trim(',').take(300),
                    importance = maxOf(similar.importance, importance),
                    updatedAt = System.currentTimeMillis()
                )
            )
            return similar.id
        }
        val id = dao.insert(
            MemoryEntity(
                category = category,
                content = clean,
                keywords = keywords.take(300),
                importance = importance.coerceIn(1, 3),
                source = source,
                pinned = pinned
            )
        )
        AppLogger.i("Memory", "记住：$clean")
        return id
    }

    suspend fun update(memory: MemoryEntity) = dao.update(memory.copy(updatedAt = System.currentTimeMillis()))

    suspend fun delete(memory: MemoryEntity) = dao.delete(memory)

    suspend fun clear() = dao.clear()

    suspend fun importAll(list: List<MemoryEntity>) {
        dao.clear()
        dao.insertAll(list)
    }

    suspend fun upsertDailySnapshot(date: String, content: String) {
        if (content.isBlank()) return
        val prefix = "【数据 $date】"
        val all = dao.getAll()
        val existing = all.firstOrNull {
            it.source == "data" && it.content.startsWith("【数据 $date】")
        }
        val full = prefix + content
        if (existing != null) {
            if (existing.content != full) {
                dao.update(
                    existing.copy(
                        content = full.take(1500),
                        keywords = "数据,索引,$date",
                        importance = 2,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
        } else {
            dao.insert(
                MemoryEntity(
                    category = "数据",
                    content = full.take(1500),
                    keywords = "数据,索引,$date",
                    importance = 2,
                    source = "data"
                )
            )
        }
    }

    suspend fun relevant(query: String, limit: Int = 8): List<MemoryEntity> {
        val all = dao.getAll()
        if (all.isEmpty()) return emptyList()
        val tokens = tokens(query)
        val scored = all.asSequence()
            // 每日数据快照已经由校园上下文单独提供，不再当成“记忆”，否则很生硬。
            .filter { it.source != "data" }
            .map { memory ->
                var score = memory.importance * 1.6
                if (memory.pinned) score += 12
                if (memory.source == "manual") score += 1
                val haystack = memory.content + " " + memory.keywords + " " + memory.category
                tokens.forEach { token ->
                    if (token.length >= 2 && haystack.contains(token, ignoreCase = true)) score += 3.5
                }
                val days = ((System.currentTimeMillis() - memory.updatedAt) / 86_400_000L).coerceAtLeast(0)
                score += (5 - days).coerceAtLeast(0) * 0.25
                memory to score
            }.sortedByDescending { it.second }
        val top = scored.take(limit.coerceAtLeast(1)).map { it.first }.toList()
        if (top.isNotEmpty()) dao.touch(top.map { it.id })
        return top
    }

    fun buildContext(memories: List<MemoryEntity>): String {
        if (memories.isEmpty()) return ""
        return buildString {
            appendLine("[你们之间的一些事]")
            memories.forEach { m ->
                appendLine("- ${m.content.trim().take(160)}")
            }
            appendLine("这些只是你自然记得的背景，不是台词。一次回复最多带出 1 条，别逐条念，也别说“我记得你说过”“根据记忆”这种话。")
        }
    }

    private fun tokens(text: String): List<String> {
        val cleaned = text.lowercase().replace(Regex("[\\s，。！？、,.!?；;：:\"'“”‘’（）()【】\\[\\]]"), " ")
        val words = cleaned.split(' ').filter { it.length >= 2 }
        val grams = mutableListOf<String>()
        cleaned.filter { !it.isWhitespace() }.windowed(2, 1, partialWindows = false).forEach { grams.add(it) }
        return (words + grams).distinct().take(60)
    }

    private fun sameMemory(a: String, b: String): Boolean {
        val na = a.replace(Regex("[\\s，。！？,.!?]"), "")
        val nb = b.replace(Regex("[\\s，。！？,.!?]"), "")
        if (na == nb) return true
        if (na.length >= 8 && nb.length >= 8 && (na.contains(nb) || nb.contains(na))) return true
        val shorter = if (na.length < nb.length) na else nb
        val longer = if (shorter == na) nb else na
        if (shorter.length < 6) return false
        var hits = 0
        for (i in 0..shorter.length - 2) {
            if (longer.contains(shorter.substring(i, i + 2))) hits++
        }
        return hits.toFloat() / (shorter.length - 1).coerceAtLeast(1) > 0.72f
    }
}
