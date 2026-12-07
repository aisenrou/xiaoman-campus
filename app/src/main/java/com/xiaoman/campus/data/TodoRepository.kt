package com.xiaoman.campus.data

import com.xiaoman.campus.data.db.TodoDao
import com.xiaoman.campus.data.db.TodoEntity
import kotlinx.coroutines.flow.Flow

class TodoRepository(private val dao: TodoDao) {
    fun todos(): Flow<List<TodoEntity>> = dao.observeAll()

    suspend fun getAll(): List<TodoEntity> = dao.getAll()

    suspend fun add(todo: TodoEntity): Long {
        val id = dao.insert(todo.copy(title = todo.title.take(80)))
        AppLogger.i("Todo", "新增待办：${todo.title}${if (todo.dueDate.isNotBlank()) " · ${todo.dueDate}" else ""}")
        return id
    }

    suspend fun update(todo: TodoEntity) = dao.update(todo)

    suspend fun toggle(todo: TodoEntity) {
        dao.update(todo.copy(done = !todo.done, completedAt = if (todo.done) 0L else System.currentTimeMillis()))
    }

    suspend fun delete(todo: TodoEntity) = dao.delete(todo)

    suspend fun clear() = dao.clear()

    suspend fun importAll(list: List<TodoEntity>) {
        dao.clear()
        dao.insertAll(list)
    }

    suspend fun pending(): List<TodoEntity> = dao.getAll().filter { !it.done }
}
