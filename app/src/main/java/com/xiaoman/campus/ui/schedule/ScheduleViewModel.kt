package com.xiaoman.campus.ui.schedule

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.AppLogger
import com.xiaoman.campus.data.AppSettings
import com.xiaoman.campus.data.DateUtils
import com.xiaoman.campus.data.SK
import com.xiaoman.campus.data.db.CourseEntity
import com.xiaoman.campus.data.db.ScheduleExceptionEntity
import com.xiaoman.campus.data.schedule.ScheduleParseResult
import com.xiaoman.campus.data.schedule.ScheduleParsers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ScheduleUiState(
    val settings: AppSettings = AppSettings(),
    val courses: List<CourseEntity> = emptyList(),
    val exceptions: List<ScheduleExceptionEntity> = emptyList(),
    val currentWeek: Int = 1,
    val selectedWeek: Int = 1
)

data class ImportUiState(
    val loading: Boolean = false,
    val result: ScheduleParseResult? = null,
    val error: String? = null
)

class ScheduleViewModel(private val container: AppContainer) : ViewModel() {

    private val weekOverride = MutableStateFlow<Int?>(null)

    val state = combine(
        container.settingsStore.flow,
        container.scheduleRepository.courses(),
        container.scheduleRepository.exceptions(),
        weekOverride
    ) { settings, courses, exceptions, override ->
        val current = DateUtils.currentWeek(settings.semesterStart, settings.totalWeeks)
        val selected = (override ?: current).coerceIn(1, settings.totalWeeks.coerceAtLeast(1))
        ScheduleUiState(settings, courses, exceptions, current, selected)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ScheduleUiState())

    val importState = MutableStateFlow(ImportUiState())

    fun selectWeek(week: Int) {
        weekOverride.value = week
    }

    fun resetToCurrent() {
        weekOverride.value = null
    }

    fun parse(content: String, fileName: String, semesterStart: String) {
        importState.value = ImportUiState(loading = true)
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { ScheduleParsers.parse(content, fileName, semesterStart) }
            }
            importState.value = result.fold(
                onSuccess = { ImportUiState(result = it) },
                onFailure = {
                    AppLogger.e("Schedule", "课表解析异常", it)
                    ImportUiState(error = it.message ?: "解析失败")
                }
            )
        }
    }

    fun clearImport() {
        importState.value = ImportUiState()
    }

    fun importParsed(result: ScheduleParseResult, replace: Boolean, semesterStart: String, totalWeeks: Int, onDone: () -> Unit) {
        viewModelScope.launch {
            container.settingsStore.edit { p ->
                if (semesterStart.isNotBlank()) p[SK.SEMESTER_START] = semesterStart
                p[SK.TOTAL_WEEKS] = totalWeeks.coerceIn(1, 30)
            }
            container.scheduleRepository.importCourses(result, replace)
            weekOverride.value = null
            importState.value = ImportUiState()
            onDone()
        }
    }

    fun saveSemester(semesterStart: String, totalWeeks: Int) {
        viewModelScope.launch {
            container.settingsStore.edit { p ->
                if (semesterStart.isNotBlank()) p[SK.SEMESTER_START] = semesterStart
                p[SK.TOTAL_WEEKS] = totalWeeks.coerceIn(1, 30)
            }
            weekOverride.value = null
        }
    }

    fun saveCourse(course: CourseEntity) {
        viewModelScope.launch {
            if (course.id == 0L) container.scheduleRepository.add(course)
            else container.scheduleRepository.update(course)
        }
    }

    fun deleteCourse(course: CourseEntity) {
        viewModelScope.launch { container.scheduleRepository.delete(course) }
    }

    fun addException(exception: ScheduleExceptionEntity) {
        viewModelScope.launch { container.scheduleRepository.addException(exception) }
    }

    fun deleteException(exception: ScheduleExceptionEntity) {
        viewModelScope.launch { container.scheduleRepository.deleteException(exception) }
    }

    fun clearAll() {
        viewModelScope.launch { container.scheduleRepository.clear() }
    }
}
