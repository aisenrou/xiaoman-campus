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
import com.xiaoman.campus.data.ai.AiTurn
import com.xiaoman.campus.data.schedule.ParsedCourse
import com.xiaoman.campus.data.schedule.ScheduleParseResult
import com.xiaoman.campus.data.schedule.ScheduleParsers
import com.xiaoman.campus.data.schedule.SectionTimes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray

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
            val parsed = result.getOrNull()
            // 本地规则认不出来（或网页只勉强认出 1 门）时，用用户自己的 AI 接口兜底，适配更多教务系统。
            val looksHtml = fileName.endsWith(".html", true) || fileName.endsWith(".htm", true) ||
                content.trimStart().startsWith("<")
            val parsedCourses = parsed?.courses.orEmpty()
            val weakParse = parsed == null || parsedCourses.isEmpty() || (looksHtml && parsedCourses.size < 2)
            if (weakParse && content.length > 80) {
                val aiCourses = withContext(Dispatchers.IO) {
                    runCatching { aiParseSchedule(content) }
                        .onFailure { AppLogger.w("Schedule", "AI 课表识别失败：${it.message}") }
                        .getOrDefault(emptyList())
                }
                if (aiCourses.isNotEmpty()) {
                    importState.value = ImportUiState(
                        result = ScheduleParseResult(
                            courses = aiCourses,
                            warnings = listOf("本地规则没认出来，已用 AI 自适应解析，请核对一遍"),
                            format = "AI 自适应"
                        )
                    )
                    return@launch
                }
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

    private suspend fun aiParseSchedule(content: String): List<ParsedCourse> {
        val settings = container.settingsStore.current()
        if (!settings.aiConfigured) return emptyList()
        val maxSlot = SectionTimes.sections.size
        val prompt = buildString {
            appendLine("下面是一所学校教务系统课表页面的 HTML 或文本，请提取所有课程。")
            appendLine("只输出 JSON 数组，不要解释、不要 Markdown。每项字段：")
            appendLine("name(课程名), teacher(老师), location(教室), dayOfWeek(1-7 的整数), startSlot(开始第几节), endSlot(结束第几节), startWeek(起始周), endWeek(结束周), weekType(ALL/ODD/EVEN)。")
            appendLine("没有的信息留空字符串或使用默认值。当前学期每天最多 $maxSlot 节。")
            appendLine("内容：")
            append(content.take(30_000))
        }
        val raw = container.aiClient.chat(
            listOf(
                AiTurn("system", "你是课表结构识别器，只输出合法 JSON 数组。"),
                AiTurn("user", prompt)
            ),
            temperature = 0.1f,
            maxTokens = 4000
        ).getOrNull() ?: return emptyList()
        val start = raw.indexOf('[')
        val end = raw.lastIndexOf(']')
        if (start < 0 || end <= start) return emptyList()
        val array = runCatching { JSONArray(raw.substring(start, end + 1)) }.getOrNull() ?: return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val o = array.optJSONObject(i) ?: continue
                val name = o.optString("name").trim()
                if (name.isBlank()) continue
                val day = o.optInt("dayOfWeek", 1).coerceIn(1, 7)
                val startSlot = o.optInt("startSlot", 1).coerceIn(1, maxSlot)
                val endSlot = o.optInt("endSlot", startSlot + 1).coerceIn(startSlot, maxSlot)
                add(
                    ParsedCourse(
                        name = name.take(40),
                        teacher = o.optString("teacher").take(20),
                        location = o.optString("location").take(24),
                        dayOfWeek = day,
                        startSlot = startSlot,
                        endSlot = endSlot,
                        startWeek = o.optInt("startWeek", 1).coerceIn(1, 30),
                        endWeek = o.optInt("endWeek", 20).coerceIn(1, 30),
                        weekType = o.optString("weekType", "ALL").uppercase()
                            .let { if (it in setOf("ALL", "ODD", "EVEN")) it else "ALL" }
                    )
                )
            }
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
