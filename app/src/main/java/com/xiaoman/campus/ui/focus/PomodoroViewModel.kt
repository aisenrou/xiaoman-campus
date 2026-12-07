package com.xiaoman.campus.ui.focus

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.AppSettings
import com.xiaoman.campus.data.DateUtils
import com.xiaoman.campus.data.SK
import com.xiaoman.campus.data.db.CourseEntity
import com.xiaoman.campus.data.db.PomodoroSessionEntity
import com.xiaoman.campus.data.db.ScheduleExceptionEntity
import com.xiaoman.campus.data.pomodoro.PomodoroDayStats
import com.xiaoman.campus.data.pomodoro.PomodoroManager
import com.xiaoman.campus.data.pomodoro.PomodoroMode
import com.xiaoman.campus.data.pomodoro.PomodoroState
import com.xiaoman.campus.data.weather.WeatherState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

data class ScheduleSnapshot(
    val settings: AppSettings = AppSettings(),
    val todayCourses: List<CourseEntity> = emptyList(),
    val exceptions: List<ScheduleExceptionEntity> = emptyList()
)

class PomodoroViewModel(private val container: AppContainer) : ViewModel() {
    private val manager = container.pomodoroManager
    val timer: StateFlow<PomodoroState> = manager.state
    val weather: StateFlow<WeatherState> = container.weatherRepository.state

    val settings = container.settingsStore.flow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    private val todayStart = LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val weekStart = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        .atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()

    val todaySessions = container.pomodoroRepository.sessionsBetween(todayStart, todayStart + 86_400_000L)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val weekSessions = container.pomodoroRepository.sessionsBetween(weekStart, weekStart + 7 * 86_400_000L)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allSessions = container.pomodoroRepository.sessions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todayStats: StateFlow<PomodoroDayStats> = todaySessions
        .map { container.pomodoroRepository.stats(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PomodoroDayStats())

    val weekStats: StateFlow<PomodoroDayStats> = weekSessions
        .map { container.pomodoroRepository.stats(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PomodoroDayStats())

    val schedule = combine(
        container.settingsStore.flow,
        container.scheduleRepository.courses(),
        container.scheduleRepository.exceptions()
    ) { s, courses, exceptions ->
        ScheduleSnapshot(
            settings = s,
            todayCourses = container.scheduleRepository.effectiveTodayCourses(courses, exceptions, s.semesterStart, s.totalWeeks),
            exceptions = exceptions
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ScheduleSnapshot())

    private val _lastStartedMode = MutableStateFlow(PomodoroMode.STRICT)
    val lastStartedMode: StateFlow<PomodoroMode> = _lastStartedMode

    fun start(focusMinutes: Int, breakMinutes: Int, taskType: String, taskName: String, mode: PomodoroMode): Boolean {
        val ok = manager.startFocus(focusMinutes, breakMinutes, taskName, taskType, mode)
        if (ok) {
            _lastStartedMode.value = mode
            viewModelScope.launch {
                container.settingsStore.edit { p ->
                    p[SK.POMODORO_FOCUS_MIN] = focusMinutes.coerceIn(1, 180)
                    p[SK.POMODORO_BREAK_MIN] = breakMinutes.coerceIn(1, 60)
                }
            }
        }
        return ok
    }

    fun pause() = manager.pause()
    fun resume() = manager.resume()
    fun giveUp() = manager.giveUp()
    fun skipBreak() = manager.skipBreak()

    fun deleteSession(session: PomodoroSessionEntity) {
        viewModelScope.launch { container.pomodoroRepository.delete(session) }
    }

    fun refreshWeather() {
        viewModelScope.launch { container.weatherRepository.ensureFresh() }
    }

    fun nextCourse(): CourseEntity? {
        val now = java.time.LocalTime.now()
        val snapshot = schedule.value
        return snapshot.todayCourses.firstOrNull { c ->
            val start = runCatching {
                java.time.LocalTime.parse(
                    com.xiaoman.campus.data.schedule.SectionTimes.sections.getOrNull(c.startSlot - 1)?.start ?: "08:00"
                )
            }.getOrNull() ?: return@firstOrNull false
            val end = runCatching {
                java.time.LocalTime.parse(
                    com.xiaoman.campus.data.schedule.SectionTimes.sections.getOrNull(c.endSlot - 1)?.end ?: "09:40"
                )
            }.getOrNull() ?: start
            end.isAfter(now)
        }
    }

    fun todayLabel(): String = "${DateUtils.cnDate(LocalDate.now())} · ${DateUtils.weekdayCn(LocalDate.now())}"
}
