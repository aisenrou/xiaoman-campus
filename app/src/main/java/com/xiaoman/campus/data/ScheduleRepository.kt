package com.xiaoman.campus.data

import com.xiaoman.campus.data.db.CourseDao
import com.xiaoman.campus.data.db.CourseEntity
import com.xiaoman.campus.data.db.ScheduleExceptionDao
import com.xiaoman.campus.data.db.ScheduleExceptionEntity
import com.xiaoman.campus.data.schedule.ParsedCourse
import com.xiaoman.campus.data.schedule.ScheduleParseResult
import com.xiaoman.campus.data.schedule.SectionTimes
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalTime

class ScheduleRepository(
    private val dao: CourseDao,
    private val exceptionDao: ScheduleExceptionDao,
    private val settingsStore: SettingsStore
) {
    fun courses(): Flow<List<CourseEntity>> = dao.observeAll()
    fun exceptions(): Flow<List<ScheduleExceptionEntity>> = exceptionDao.observeAll()

    suspend fun getAll(): List<CourseEntity> = dao.getAll()
    suspend fun getExceptions(): List<ScheduleExceptionEntity> = exceptionDao.getAll()

    suspend fun add(course: CourseEntity): Long {
        val id = dao.insert(course.withColor())
        AppLogger.i("Schedule", "新增课程：${course.name} ${dayLabel(course.dayOfWeek)} 第${course.startSlot}-${course.endSlot}节")
        return id
    }

    suspend fun update(course: CourseEntity) = dao.update(course.withColor())

    suspend fun delete(course: CourseEntity) = dao.delete(course)

    suspend fun clear() {
        dao.clear()
        exceptionDao.clear()
    }

    suspend fun importCourses(result: ScheduleParseResult, replace: Boolean = true) {
        if (replace) dao.clear()
        val list = result.courses.map { it.toEntity().withColor() }
        dao.insertAll(list)
        AppLogger.i("Schedule", "导入课程 ${list.size} 门（${result.format}）")
    }

    suspend fun importEntities(list: List<CourseEntity>) {
        dao.clear()
        dao.insertAll(list)
    }

    suspend fun addException(exception: ScheduleExceptionEntity): Long {
        val id = exceptionDao.insert(exception)
        AppLogger.i("Schedule", "新增课表调整：${exception.type} ${exception.date} ${exception.name}")
        return id
    }

    suspend fun deleteException(exception: ScheduleExceptionEntity) = exceptionDao.delete(exception)

    suspend fun clearExceptions() = exceptionDao.clear()

    fun isActive(course: CourseEntity, week: Int): Boolean {
        if (week !in course.startWeek..course.endWeek) return false
        return when (course.weekType) {
            "ODD" -> week % 2 == 1
            "EVEN" -> week % 2 == 0
            else -> true
        }
    }

    fun coursesOn(courses: List<CourseEntity>, dayOfWeek: Int, week: Int): List<CourseEntity> =
        courses.filter { it.dayOfWeek == dayOfWeek && isActive(it, week) }.sortedBy { it.startSlot }

    fun todayCourses(courses: List<CourseEntity>, week: Int): List<CourseEntity> =
        coursesOn(courses, LocalDate.now().dayOfWeek.value, week)

    fun nextCourse(courses: List<CourseEntity>, week: Int): CourseEntity? {
        val now = LocalTime.now()
        val today = todayCourses(courses, week)
        return today.firstOrNull { course ->
            runCatching { LocalTime.parse(SectionTimes.sections.getOrNull(course.startSlot - 1)?.start ?: "08:00") }
                .getOrNull()?.let { it.isAfter(now) } ?: false
        }
    }

    suspend fun currentWeek(): Int {
        val s = settingsStore.current()
        return DateUtils.currentWeek(s.semesterStart, s.totalWeeks)
    }

    /**
     * 某一天实际要上的课：先按调休映射周几，再应用停课/窜课/补课。
     */
    fun effectiveCoursesForDate(
        date: LocalDate,
        courses: List<CourseEntity>,
        exceptions: List<ScheduleExceptionEntity>,
        semesterStart: String,
        totalWeeks: Int
    ): List<CourseEntity> {
        val week = DateUtils.weekOf(date, semesterStart, totalWeeks)
        val dayExceptions = exceptions.filter { it.date == date.toString() }
        val dayMap = dayExceptions.filter { it.type == "DAY_MAP" }.maxByOrNull { it.createdAt }
        val mappedDay = dayMap?.mappedDayOfWeek ?: date.dayOfWeek.value
        val rest = dayMap != null && dayMap.mappedDayOfWeek == 0

        val list = if (rest) mutableListOf()
        else courses.filter { it.dayOfWeek == mappedDay && isActive(it, week) }.toMutableList()

        // 停课
        dayExceptions.filter { it.type == "CANCEL" }.forEach { ex ->
            list.removeAll { course -> match(course, ex) }
        }
        // 窜课：换节次 / 教室 / 老师
        dayExceptions.filter { it.type == "MOVE" }.forEach { ex ->
            val index = list.indexOfFirst { course -> match(course, ex) }
            if (index >= 0) {
                val old = list[index]
                list[index] = old.copy(
                    startSlot = if (ex.startSlot > 0) ex.startSlot else old.startSlot,
                    endSlot = if (ex.endSlot > 0) ex.endSlot else old.endSlot,
                    location = ex.location.ifBlank { old.location },
                    teacher = ex.teacher.ifBlank { old.teacher },
                    note = ex.note.ifBlank { old.note }
                )
            }
        }
        // 补课
        dayExceptions.filter { it.type == "ADD" }.forEach { ex ->
            if (ex.name.isNotBlank()) {
                list.add(
                    CourseEntity(
                        id = -ex.id,
                        name = ex.name,
                        teacher = ex.teacher,
                        location = ex.location,
                        dayOfWeek = date.dayOfWeek.value,
                        startSlot = ex.startSlot.coerceIn(1, 12),
                        endSlot = ex.endSlot.coerceIn(ex.startSlot.coerceAtLeast(1), 12),
                        startWeek = week,
                        endWeek = week,
                        weekType = "ALL",
                        color = ex.id.toInt().let { (it and Int.MAX_VALUE) % 8 + 1 },
                        note = ex.note
                    )
                )
            }
        }
        return list.sortedBy { it.startSlot }
    }

    fun effectiveTodayCourses(
        courses: List<CourseEntity>,
        exceptions: List<ScheduleExceptionEntity>,
        semesterStart: String,
        totalWeeks: Int
    ): List<CourseEntity> =
        effectiveCoursesForDate(LocalDate.now(), courses, exceptions, semesterStart, totalWeeks)

    private fun match(course: CourseEntity, ex: ScheduleExceptionEntity): Boolean {
        if (ex.sourceCourseId > 0 && course.id == ex.sourceCourseId) return true
        return ex.name.isNotBlank() && (course.name == ex.name || course.name.contains(ex.name))
    }

    companion object {
        fun dayLabel(day: Int): String = when (day) {
            1 -> "周一"; 2 -> "周二"; 3 -> "周三"; 4 -> "周四"; 5 -> "周五"; 6 -> "周六"; 7 -> "周日"; else -> "休息"
        }

        fun ParsedCourse.toEntity() = CourseEntity(
            name = name, teacher = teacher, location = location, dayOfWeek = dayOfWeek,
            startSlot = startSlot, endSlot = endSlot, startWeek = startWeek, endWeek = endWeek,
            weekType = weekType, color = color, note = note
        )

        fun CourseEntity.withColor(): CourseEntity =
            if (color > 0) this else copy(color = (name.hashCode() and Int.MAX_VALUE) % 8 + 1)
    }
}
