package com.local.lifebook.feature.todo.data

import androidx.room.withTransaction
import com.local.lifebook.core.database.LifeBookDatabase
import com.local.lifebook.core.database.dao.TodoDao
import com.local.lifebook.core.database.entity.TodoEntity
import com.local.lifebook.core.database.entity.TodoListEntity
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

@Singleton
class TodoRepository @Inject constructor(
    private val database: LifeBookDatabase,
    private val todoDao: TodoDao,
) {

    val lists: Flow<List<TodoListEntity>> = todoDao.observeLists()

    /** 所有顶层任务 */
    val allTodos: Flow<List<TodoEntity>> = todoDao.observeAll()

    /** 所有子任务 */
    val allSubtasks: Flow<List<TodoEntity>> = todoDao.observeAllSubtasks()

    fun todosOfList(listId: Long): Flow<List<TodoEntity>> = todoDao.observeTodosOfList(listId)

    fun dueInRange(from: Long, to: Long): Flow<List<TodoEntity>> = todoDao.observeDueInRange(from, to)

    fun overdue(now: Long): Flow<List<TodoEntity>> = todoDao.observeOverdue(now)

    fun subtasks(parentId: Long): Flow<List<TodoEntity>> = todoDao.observeSubtasks(parentId)

    suspend fun saveList(list: TodoListEntity): Long = todoDao.upsertList(list)

    suspend fun deleteListWithTodos(list: TodoListEntity) {
        database.withTransaction {
            todoDao.deleteTodosOfList(list.id)
            todoDao.deleteList(list)
        }
    }

    suspend fun todo(id: Long): TodoEntity? = todoDao.getById(id)

    suspend fun save(todo: TodoEntity): Long = todoDao.upsert(todo)

    suspend fun delete(todo: TodoEntity) = todoDao.delete(todo)

    /** 删除任务时一并删除子任务，避免留下孤儿记录 */
    suspend fun deleteWithSubtasks(todo: TodoEntity) {
        database.withTransaction {
            todoDao.deleteSubtasks(todo.id)
            todoDao.delete(todo)
        }
    }

    /** 未完成且带提醒的任务，重启后重排闹钟用 */
    suspend fun pendingReminders(): List<TodoEntity> = todoDao.observePendingReminders().first()

    suspend fun setCompleted(id: Long, completedAt: Long?) = todoDao.setCompleted(id, completedAt)

    suspend fun updateSortOrder(id: Long, sortOrder: Int) = todoDao.updateSortOrder(id, sortOrder)
}
