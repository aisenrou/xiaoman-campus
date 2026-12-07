package com.xiaoman.campus.data.pomodoro

import android.content.Context
import android.os.SystemClock
import com.xiaoman.campus.data.AppLogger
import com.xiaoman.campus.data.NotificationUtils
import com.xiaoman.campus.data.db.PomodoroDao
import com.xiaoman.campus.data.db.PomodoroSessionEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class PomodoroPhase { IDLE, FOCUS, BREAK }
enum class PomodoroMode { STRICT, OVERLAY }

data class PomodoroState(
    val phase: PomodoroPhase = PomodoroPhase.IDLE,
    val paused: Boolean = false,
    val mode: PomodoroMode = PomodoroMode.STRICT,
    val task: String = "",
    val category: String = "学习",
    val round: Int = 0,
    val totalSeconds: Int = 0,
    val remainingSeconds: Int = 0,
    val focusMinutes: Int = 25,
    val breakMinutes: Int = 5,
    val startedAt: Long = 0L,
    val interruptions: Int = 0
) {
    val isRunning: Boolean get() = phase != PomodoroPhase.IDLE
    val isFocus: Boolean get() = phase == PomodoroPhase.FOCUS
    val progress: Float get() = if (totalSeconds <= 0) 0f else (1f - remainingSeconds.toFloat() / totalSeconds).coerceIn(0f, 1f)
    val remainingText: String get() = format(remainingSeconds)
    val timeText: String get() = format(if (phase == PomodoroPhase.FOCUS) focusMinutes * 60 else breakMinutes * 60)

    companion object {
        fun format(seconds: Int): String {
            val s = seconds.coerceAtLeast(0)
            return String.format(Locale.US, "%02d:%02d", s / 60, s % 60)
        }
    }
}

data class PomodoroDayStats(
    val focusMinutes: Int = 0,
    val sessions: Int = 0,
    val completed: Int = 0,
    val byCategory: List<Pair<String, Int>> = emptyList()
)

class PomodoroRepository(private val dao: PomodoroDao) {
    fun sessions(): Flow<List<PomodoroSessionEntity>> = dao.observeAll()

    fun sessionsBetween(start: Long, end: Long): Flow<List<PomodoroSessionEntity>> = dao.observeBetween(start, end)

    suspend fun getAll(): List<PomodoroSessionEntity> = dao.getAll()

    suspend fun add(session: PomodoroSessionEntity): Long = dao.insert(session)

    suspend fun delete(session: PomodoroSessionEntity) = dao.delete(session)

    suspend fun clear() = dao.clear()

    suspend fun importAll(list: List<PomodoroSessionEntity>) {
        dao.clear()
        dao.insertAll(list)
    }

    fun stats(sessions: List<PomodoroSessionEntity>): PomodoroDayStats {
        val focus = sessions.filter { it.plannedMinutes > 0 }
        val byCategory = focus.groupBy { it.category }
            .mapValues { entry -> entry.value.sumOf { it.actualSeconds } / 60 }
            .toList().sortedByDescending { it.second }
        return PomodoroDayStats(
            focusMinutes = focus.sumOf { it.actualSeconds } / 60,
            sessions = focus.size,
            completed = focus.count { it.completed },
            byCategory = byCategory
        )
    }
}

class PomodoroManager(
    private val context: Context,
    private val repository: PomodoroRepository,
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow(PomodoroState())
    val state = _state.asStateFlow()

    private var ticker: Job? = null
    private var endRealtime: Long = 0L

    fun startFocus(
        focusMinutes: Int,
        breakMinutes: Int,
        task: String,
        category: String,
        mode: PomodoroMode
    ): Boolean {
        if (_state.value.phase != PomodoroPhase.IDLE) return false
        val focus = focusMinutes.coerceIn(1, 180)
        val rest = breakMinutes.coerceIn(1, 60)
        val round = (_state.value.round + 1).coerceAtLeast(1)
        _state.value = PomodoroState(
            phase = PomodoroPhase.FOCUS,
            paused = false,
            mode = mode,
            task = task.ifBlank { "专注" },
            category = category,
            round = round,
            totalSeconds = focus * 60,
            remainingSeconds = focus * 60,
            focusMinutes = focus,
            breakMinutes = rest,
            startedAt = System.currentTimeMillis()
        )
        startTicker()
        AppLogger.i("Pomodoro", "开始专注：$task ${focus}分钟 · ${if (mode == PomodoroMode.STRICT) "严格" else "悬浮窗"}")
        return true
    }

    fun pause() {
        val s = _state.value
        if (!s.isRunning || s.paused) return
        val remaining = remainingNow()
        ticker?.cancel()
        _state.value = s.copy(paused = true, remainingSeconds = remaining)
        AppLogger.d("Pomodoro", "暂停")
    }

    fun resume() {
        val s = _state.value
        if (!s.isRunning || !s.paused) return
        _state.value = s.copy(paused = false)
        startTicker()
        AppLogger.d("Pomodoro", "继续")
    }

    fun giveUp() {
        val s = _state.value
        if (!s.isRunning) return
        if (s.phase == PomodoroPhase.FOCUS) {
            val elapsed = (s.totalSeconds - remainingNow()).coerceAtLeast(0)
            recordSession(s, elapsedSeconds = elapsed, completed = false)
        }
        ticker?.cancel()
        _state.value = PomodoroState(
            round = s.round,
            mode = s.mode,
            focusMinutes = s.focusMinutes,
            breakMinutes = s.breakMinutes
        )
        AppLogger.i("Pomodoro", "结束/放弃当前计时")
    }

    fun skipBreak() {
        if (_state.value.phase != PomodoroPhase.BREAK) return
        ticker?.cancel()
        _state.value = _state.value.copy(phase = PomodoroPhase.IDLE, paused = false, remainingSeconds = 0, totalSeconds = 0)
    }

    fun markInterruption() {
        val s = _state.value
        if (s.phase == PomodoroPhase.FOCUS && s.interruptions < 99) {
            _state.value = s.copy(interruptions = s.interruptions + 1)
            AppLogger.w("Pomodoro", "专注中离开了页面，中断次数=${s.interruptions + 1}")
        }
    }

    fun resetAfterIdle() {
        if (_state.value.phase != PomodoroPhase.IDLE) return
        _state.value = PomodoroState(
            round = _state.value.round,
            mode = _state.value.mode,
            focusMinutes = _state.value.focusMinutes,
            breakMinutes = _state.value.breakMinutes
        )
    }

    private fun startTicker() {
        ticker?.cancel()
        val s = _state.value
        endRealtime = SystemClock.elapsedRealtime() + s.remainingSeconds * 1000L
        ticker = scope.launch {
            while (true) {
                delay(500)
                val current = _state.value
                if (!current.isRunning || current.paused) break
                val remaining = ((endRealtime - SystemClock.elapsedRealtime()) / 1000L).toInt().coerceAtLeast(0)
                if (remaining != current.remainingSeconds) {
                    _state.value = current.copy(remainingSeconds = remaining)
                }
                if (remaining <= 0) {
                    onPhaseFinished()
                    break
                }
            }
        }
    }

    private fun remainingNow(): Int {
        val s = _state.value
        if (s.paused) return s.remainingSeconds
        return ((endRealtime - SystemClock.elapsedRealtime()) / 1000L).toInt().coerceAtLeast(0)
    }

    private fun onPhaseFinished() {
        val s = _state.value
        if (s.phase == PomodoroPhase.FOCUS) {
            recordSession(s, s.totalSeconds, completed = true)
            NotificationUtils.postPomodoroDone(
                context,
                "专注完成",
                "${s.task} · ${s.focusMinutes} 分钟，休息一下吧"
            )
            val rest = s.breakMinutes
            _state.value = s.copy(
                phase = PomodoroPhase.BREAK,
                paused = false,
                totalSeconds = rest * 60,
                remainingSeconds = rest * 60
            )
            AppLogger.i("Pomodoro", "专注完成，进入休息 ${rest} 分钟")
            startTicker()
        } else if (s.phase == PomodoroPhase.BREAK) {
            NotificationUtils.postPomodoroDone(context, "休息结束", "下一轮专注准备好了吗")
            _state.value = s.copy(
                phase = PomodoroPhase.IDLE,
                paused = false,
                totalSeconds = 0,
                remainingSeconds = 0
            )
            AppLogger.i("Pomodoro", "休息结束")
        }
    }

    private fun recordSession(s: PomodoroState, elapsedSeconds: Int, completed: Boolean) {
        if (elapsedSeconds <= 0 && !completed) return
        scope.launch {
            runCatching {
                repository.add(
                    PomodoroSessionEntity(
                        task = s.task,
                        category = s.category,
                        plannedMinutes = s.focusMinutes,
                        actualSeconds = if (completed) s.focusMinutes * 60 else elapsedSeconds,
                        startedAt = if (s.startedAt > 0) s.startedAt else System.currentTimeMillis() - elapsedSeconds * 1000L,
                        endedAt = System.currentTimeMillis(),
                        completed = completed,
                        strictMode = s.mode == PomodoroMode.STRICT,
                        overlayMode = s.mode == PomodoroMode.OVERLAY,
                        note = buildString {
                            if (!completed) append("提前结束")
                            if (s.interruptions > 0) {
                                if (isNotEmpty()) append("，")
                                append("离开${s.interruptions}次")
                            }
                        }
                    )
                )
            }.onFailure { AppLogger.e("Pomodoro", "记录专注失败", it) }
        }
    }

    companion object {
        fun todayStart(): Long = java.time.LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        fun todayEnd(): Long = todayStart() + 24 * 3600_000L
        fun prettyTime(millis: Long): String = SimpleDateFormat("HH:mm", Locale.CHINA).format(Date(millis))
    }
}
