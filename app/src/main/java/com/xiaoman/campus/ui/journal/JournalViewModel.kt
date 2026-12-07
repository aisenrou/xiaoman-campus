package com.xiaoman.campus.ui.journal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.DateUtils
import com.xiaoman.campus.data.MoneyUtils
import com.xiaoman.campus.data.db.DiaryEntity
import com.xiaoman.campus.data.db.NoteEntity
import com.xiaoman.campus.data.db.TodoEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

class JournalViewModel(private val container: AppContainer) : ViewModel() {

    val notes = container.journalRepository.notes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val diaries = container.journalRepository.diaries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todos = container.todoRepository.todos()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings = container.settingsStore.flow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), com.xiaoman.campus.data.AppSettings())

    fun saveDiary(diary: DiaryEntity) {
        viewModelScope.launch { container.journalRepository.saveDiary(diary) }
    }

    fun deleteDiary(diary: DiaryEntity) {
        viewModelScope.launch { container.journalRepository.deleteDiary(diary) }
    }

    fun saveNote(note: NoteEntity) {
        viewModelScope.launch { container.journalRepository.saveNote(note) }
    }

    fun deleteNote(note: NoteEntity) {
        viewModelScope.launch { container.journalRepository.deleteNote(note) }
    }

    fun saveTodo(todo: TodoEntity) {
        viewModelScope.launch {
            if (todo.id == 0L) container.todoRepository.add(todo)
            else container.todoRepository.update(todo)
        }
    }

    fun toggleTodo(todo: TodoEntity) {
        viewModelScope.launch { container.todoRepository.toggle(todo) }
    }

    fun deleteTodo(todo: TodoEntity) {
        viewModelScope.launch { container.todoRepository.delete(todo) }
    }

    suspend fun dailySummary(date: LocalDate): String {
        return runCatching {
            val start = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val end = date.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() - 1
            val transactions = container.ledgerRepository.getBetween(start, end)
            val meals = container.foodRepository.getMeals(date.toString())
            val nutrition = container.foodRepository.summarize(meals)
            val courses = container.scheduleRepository.getAll()
            val settings = container.settingsStore.current()
            val week = DateUtils.currentWeek(settings.semesterStart, settings.totalWeeks)
            val todayCourses = container.scheduleRepository.coursesOn(courses, date.dayOfWeek.value, week)
            buildString {
                append("【今日小结】\n")
                if (transactions.isNotEmpty()) {
                    val expense = transactions.filter { it.type == "expense" }.sumOf { it.amount }
                    val income = transactions.filter { it.type == "income" }.sumOf { it.amount }
                    append("💰 今天支出 ¥${MoneyUtils.format(expense)}")
                    if (income > 0) append("，收入 ¥${MoneyUtils.format(income)}")
                    append("\n")
                    transactions.take(5).forEach {
                        append("· ${it.category} ${it.note.ifBlank { it.account }} ¥${MoneyUtils.formatShort(it.amount)}\n")
                    }
                } else {
                    append("💰 今天没有记账\n")
                }
                if (meals.isNotEmpty()) {
                    val byMeal = meals.groupBy { it.mealType }
                    append("🍚 ")
                    append(byMeal.entries.joinToString("；") { (type, list) ->
                        "$type ${list.joinToString("、") { it.foodName }}"
                    })
                    append("\n")
                    append("约 ${nutrition.kcal.toInt()} kcal · 蛋白质 ${nutrition.protein.toInt()}g · 碳水 ${nutrition.carbs.toInt()}g · 脂肪 ${nutrition.fat.toInt()}g\n")
                } else {
                    append("🍚 今天没有记录饮食\n")
                }
                if (todayCourses.isNotEmpty()) {
                    append("📚 今天有 ${todayCourses.size} 节课：")
                    append(todayCourses.take(4).joinToString("、") { it.name })
                    append("\n")
                }
                val pendingTodos = container.todoRepository.pending()
                if (pendingTodos.isNotEmpty()) {
                    append("📝 还有 ${pendingTodos.size} 件待办，最近一件：${pendingTodos.first().title}\n")
                }
            }.trim()
        }.getOrElse { "【今日小结】\n今天的数据没取出来，先写点心情吧。" }
    }
}
