package com.local.lifebook.feature.todo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.local.lifebook.core.database.entity.TodoEntity
import com.local.lifebook.core.database.entity.TodoListEntity
import com.local.lifebook.feature.todo.data.TodoRepository
import com.local.lifebook.feature.todo.domain.TodoRange
import com.local.lifebook.feature.todo.domain.TodoTimeRules
import com.local.lifebook.feature.todo.reminder.TodoReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 列表页的一行任务，子任务进度用于展示「2/5」 */
data class TodoTaskItem(
    val entity: TodoEntity,
    val subtaskTotal: Int,
    val subtaskDone: Int,
    val overdue: Boolean,
)

data class TodoListOption(
    val id: Long,
    val name: String,
    val color: Int,
    val taskCount: Int,
)

data class TodoUiState(
    val loading: Boolean = true,
    val range: TodoRange = TodoRange.TODAY,
    val lists: List<TodoListOption> = emptyList(),
    val selectedListId: Long? = null,
    val items: List<TodoTaskItem> = emptyList(),
)

@HiltViewModel
class TodoViewModel @Inject constructor(
    private val repository: TodoRepository,
    private val scheduler: TodoReminderScheduler,
) : ViewModel() {

    private data class Selection(val range: TodoRange, val listId: Long?)

    private val selection = MutableStateFlow(Selection(TodoRange.TODAY, null))

    val state: StateFlow<TodoUiState> = combine(
        repository.lists,
        repository.allTodos,
        repository.allSubtasks,
        selection,
    ) { lists, todos, subtasks, current ->
        buildState(lists, todos, subtasks, current)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TodoUiState(),
    )

    init {
        viewModelScope.launch {
            // 首次进入时准备一个默认清单，避免「有任务但无处可放」
            if (repository.lists.first().isEmpty()) {
                repository.saveList(TodoListEntity(name = "我的待办"))
            }
        }
    }

    fun setRange(range: TodoRange) {
        selection.value = Selection(range, selection.value.listId)
    }

    fun selectList(listId: Long?) {
        selection.value = Selection(TodoRange.LIST, listId)
    }

    fun toggleCompleted(todo: TodoEntity) {
        viewModelScope.launch {
            val completedAt = if (todo.completedAt == null) System.currentTimeMillis() else null
            repository.setCompleted(todo.id, completedAt)
            val updated = todo.copy(completedAt = completedAt)
            if (completedAt == null) {
                scheduler.schedule(updated)
            } else {
                scheduler.cancel(todo.id)
            }
        }
    }

    fun delete(todo: TodoEntity) {
        viewModelScope.launch {
            scheduler.cancel(todo.id)
            repository.deleteWithSubtasks(todo)
        }
    }

    fun saveList(list: TodoListEntity) {
        viewModelScope.launch { repository.saveList(list) }
    }

    fun createList(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = repository.saveList(TodoListEntity(name = name.trim()))
            selection.value = Selection(TodoRange.LIST, id)
        }
    }

    fun deleteList(list: TodoListEntity) {
        viewModelScope.launch {
            repository.allTodos.first()
                .filter { it.listId == list.id }
                .forEach { scheduler.cancel(it.id) }
            repository.deleteListWithTodos(list)
            if (selection.value.listId == list.id) {
                selection.value = Selection(TodoRange.TODAY, null)
            }
        }
    }

    private fun buildState(
        lists: List<TodoListEntity>,
        todos: List<TodoEntity>,
        subtasks: List<TodoEntity>,
        selection: Selection,
    ): TodoUiState {
        val now = System.currentTimeMillis()
        val today = LocalDate.now()
        val options = lists.map { list ->
            TodoListOption(
                id = list.id,
                name = list.name,
                color = list.color,
                taskCount = todos.count { it.listId == list.id && it.completedAt == null },
            )
        }
        val selectedListId = selection.listId?.takeIf { id -> lists.any { it.id == id } }

        val bounds = TodoTimeRules.bounds(selection.range, today)
        val visible = todos
            .filter { todo ->
                when (selection.range) {
                    TodoRange.ALL -> true
                    TodoRange.LIST -> selectedListId == null || todo.listId == selectedListId
                    TodoRange.TODAY, TodoRange.WEEK -> {
                        if (todo.completedAt != null || todo.dueAt == null) {
                            false
                        } else {
                            val overdue = todo.dueAt < now
                            val inWindow = bounds != null &&
                                todo.dueAt >= bounds.first && todo.dueAt < bounds.second
                            overdue || inWindow
                        }
                    }
                }
            }

        val subtasksByParent = subtasks.groupBy { it.parentId }
        val items = visible.map { todo ->
            val children = subtasksByParent[todo.id].orEmpty()
            TodoTaskItem(
                entity = todo,
                subtaskTotal = children.size,
                subtaskDone = children.count { it.completedAt != null },
                overdue = TodoTimeRules.isOverdue(todo.dueAt, todo.completedAt, now),
            )
        }

        return TodoUiState(
            loading = false,
            range = selection.range,
            lists = options,
            selectedListId = selectedListId,
            items = items,
        )
    }
}
