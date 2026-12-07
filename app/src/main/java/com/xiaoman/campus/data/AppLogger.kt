package com.xiaoman.campus.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object AppLogger {

    enum class Level { DEBUG, INFO, WARN, ERROR }

    data class Entry(
        val time: Long,
        val level: Level,
        val tag: String,
        val message: String
    ) {
        fun timeText(): String = SimpleDateFormat("MM-dd HH:mm:ss", Locale.CHINA).format(Date(time))
        fun line(): String = "${timeText()} ${level.name}/$tag: $message"
    }

    private const val MAX_MEMORY = 600
    private const val KEEP_DAYS = 7
    private val buffer = ArrayList<Entry>(MAX_MEMORY)
    private val _entries = MutableStateFlow<List<Entry>>(emptyList())
    val entries: StateFlow<List<Entry>> = _entries.asStateFlow()

    @Volatile private var logDir: File? = null
    private val lock = Any()

    fun init(context: Context) {
        synchronized(lock) {
            logDir = File(context.filesDir, "logs").apply { mkdirs() }
            cleanup()
        }
        i("App", "小满启动 · ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA).format(Date())}")
    }

    fun d(tag: String, msg: String) = add(Level.DEBUG, tag, msg)
    fun i(tag: String, msg: String) = add(Level.INFO, tag, msg)
    fun w(tag: String, msg: String) = add(Level.WARN, tag, msg)

    fun e(tag: String, msg: String, throwable: Throwable? = null) {
        val detail = if (throwable == null) msg else "$msg | ${throwable.javaClass.simpleName}: ${throwable.message}"
        add(Level.ERROR, tag, detail)
    }

    private fun add(level: Level, tag: String, msg: String) {
        val safe = redact(msg)
        val entry = Entry(System.currentTimeMillis(), level, tag, safe)
        synchronized(lock) {
            buffer.add(entry)
            if (buffer.size > MAX_MEMORY) buffer.removeAt(0)
            _entries.value = buffer.toList()
            runCatching {
                val dir = logDir ?: return@synchronized
                val day = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                val file = File(dir, "xiaoman-$day.log")
                file.appendText("${entry.line()}\n")
            }
        }
    }

    private fun redact(text: String): String {
        var out = text
        // 不记录完整密钥
        out = out.replace(Regex("(?i)(sk-[A-Za-z0-9_\\-]{6})[A-Za-z0-9_\\-]+"), "$1***")
        out = out.replace(Regex("(?i)(api[_-]?key\\s*[=:]\\s*)[^\\s,}\"]+"), "$1***")
        out = out.replace(Regex("(?i)(authorization\\s*[=:]\\s*bearer\\s+)[^\\s,}\"]+"), "$1***")
        return out
    }

    fun recent(limit: Int = 300): List<Entry> = entries.value.takeLast(limit)

    fun logFiles(): List<File> = logDir?.listFiles()?.sortedByDescending { it.name } ?: emptyList()

    fun readFile(file: File): String = runCatching { file.readText() }.getOrDefault("")

    fun allText(): String = logFiles().joinToString("\n\n") { f -> "===== ${f.name} =====\n${f.readText()}" }

    fun clear() {
        synchronized(lock) {
            buffer.clear()
            _entries.value = emptyList()
            logDir?.listFiles()?.forEach { it.delete() }
        }
        i("AppLogger", "日志已清空")
    }

    private fun cleanup() {
        val dir = logDir ?: return
        val cutoff = System.currentTimeMillis() - KEEP_DAYS * 24L * 3600 * 1000
        dir.listFiles()?.forEach { f ->
            val cal = Calendar.getInstance().apply { timeInMillis = f.lastModified() }
            if (cal.timeInMillis < cutoff) f.delete()
        }
    }
}
