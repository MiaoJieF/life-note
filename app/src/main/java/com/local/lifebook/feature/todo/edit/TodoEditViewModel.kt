package com.local.lifebook.feature.todo.edit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.local.lifebook.core.database.entity.TodoEntity
import com.local.lifebook.core.database.entity.TodoListEntity
import com.local.lifebook.core.model.RepeatRule
import com.local.lifebook.core.model.RepeatType
import com.local.lifebook.core.model.TodoPriority
import com.local.lifebook.core.reminder.ReminderCoordinator
import com.local.lifebook.core.settings.SettingsRepository
import com.local.lifebook.core.time.toLocalDate
import com.local.lifebook.feature.todo.data.TodoRepository
import com.local.lifebook.feature.todo.reminder.TodoReminderScheduler
import com.local.lifebook.navigation.TodoEditRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TodoFormState(
    val id: Long = 0L,
    val listId: Long = 0L,
    val lists: List<TodoListEntity> = emptyList(),
    val title: String = "",
    val note: String = "",
    val dueEnabled: Boolean = false,
    val dueDate: LocalDate = LocalDate.now(),
    /** 一天中的分钟数 */
    val dueTime: Int = 540,
    /** null 表示不提醒，0 表示准时 */
    val remindMinutes: Int? = null,
    val priority: TodoPriority = TodoPriority.NONE,
    val repeatType: RepeatType = RepeatType.NONE,
    val weekdaysMask: Int = 0,
    val monthlyDay: Int = LocalDate.now().dayOfMonth,
    val yearlyMonth: Int = LocalDate.now().monthValue,
    val yearlyDay: Int = LocalDate.now().dayOfMonth,
    val everyNDays: Int = 2,
    val tagsText: String = "",
    val subtasks: List<TodoEntity> = emptyList(),
    val pendingSubtasks: List<String> = emptyList(),
    val newSubtaskText: String = "",
    val loading: Boolean = true,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val error: String? = null,
    val completedAt: Long? = null,
    val sortOrder: Int = 0,
    val notificationsEnabled: Boolean = true,
) {
    val isEditing: Boolean get() = id > 0L
}

@HiltViewModel
class TodoEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: TodoRepository,
    private val scheduler: TodoReminderScheduler,
    private val settingsRepository: SettingsRepository,
    private val reminderCoordinator: ReminderCoordinator,
) : ViewModel() {

    private val route: TodoEditRoute = savedStateHandle.toRoute()

    private val _state = MutableStateFlow(TodoFormState())
    val state: StateFlow<TodoFormState> = _state.asStateFlow()

    init {
        viewModelScope.launch { load() }
    }

    fun update(transform: (TodoFormState) -> TodoFormState) {
        _state.update(transform)
    }

    /** 编辑页轻提示里直接打开应用内通知开关并重排提醒 */
    fun enableNotifications() {
        viewModelScope.launch {
            settingsRepository.setNotificationsEnabled(true)
            runCatching { reminderCoordinator.rescheduleAll() }
            _state.update { it.copy(notificationsEnabled = true) }
        }
    }

    fun setRepeatType(type: RepeatType) {
        _state.update { current ->
            when (type) {
                RepeatType.WEEKLY -> current.copy(
                    repeatType = type,
                    weekdaysMask = current.weekdaysMask.takeIf { it != 0 }
                        ?: (1 shl (current.dueDate.dayOfWeek.value - 1)),
                )

                RepeatType.MONTHLY -> current.copy(
                    repeatType = type,
                    monthlyDay = current.dueDate.dayOfMonth,
                )

                RepeatType.YEARLY -> current.copy(
                    repeatType = type,
                    yearlyMonth = current.dueDate.monthValue,
                    yearlyDay = current.dueDate.dayOfMonth,
                )

                RepeatType.EVERY_N_DAYS -> current.copy(
                    repeatType = type,
                    everyNDays = current.everyNDays.coerceAtLeast(1),
                )

                else -> current.copy(repeatType = type)
            }
        }
    }

    fun addSubtask() {
        val title = _state.value.newSubtaskText.trim()
        if (title.isEmpty()) return
        val current = _state.value
        if (current.isEditing) {
            viewModelScope.launch {
                repository.save(
                    TodoEntity(
                        listId = current.listId,
                        title = title,
                        parentId = current.id,
                        sortOrder = current.subtasks.size,
                    ),
                )
                _state.update {
                    it.copy(
                        subtasks = repository.subtasks(current.id).first(),
                        newSubtaskText = "",
                    )
                }
            }
        } else {
            _state.update {
                it.copy(
                    pendingSubtasks = it.pendingSubtasks + title,
                    newSubtaskText = "",
                )
            }
        }
    }

    fun removePendingSubtask(index: Int) {
        _state.update {
            it.copy(pendingSubtasks = it.pendingSubtasks.filterIndexed { i, _ -> i != index })
        }
    }

    fun toggleSubtask(subtask: TodoEntity) {
        val completedAt = if (subtask.completedAt == null) System.currentTimeMillis() else null
        viewModelScope.launch {
            repository.setCompleted(subtask.id, completedAt)
            _state.update { current ->
                current.copy(
                    subtasks = current.subtasks.map {
                        if (it.id == subtask.id) it.copy(completedAt = completedAt) else it
                    },
                )
            }
        }
    }

    fun deleteSubtask(subtask: TodoEntity) {
        viewModelScope.launch {
            repository.delete(subtask)
            _state.update { current ->
                current.copy(subtasks = current.subtasks.filterNot { it.id == subtask.id })
            }
        }
    }

    fun save() {
        val current = _state.value
        if (current.loading || current.saving) return
        val title = current.title.trim()
        if (title.isEmpty()) {
            _state.update { it.copy(error = "请填写任务标题") }
            return
        }
        if (current.listId <= 0L) {
            _state.update { it.copy(error = "请先选择一个清单") }
            return
        }

        val dueAt = if (current.dueEnabled) {
            current.dueDate
                .atTime(current.dueTime / 60, current.dueTime % 60)
                .atZone(java.time.ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        } else {
            null
        }
        val remindAt = dueAt?.let { due ->
            current.remindMinutes?.let { minutes -> due - minutes * 60_000L }
        }

        val repeatRule = buildRepeatRule(current)
        val entity = TodoEntity(
            id = current.id,
            listId = current.listId,
            title = title,
            note = current.note.trim(),
            dueAt = dueAt,
            remindAt = remindAt,
            priority = current.priority,
            repeatRule = repeatRule,
            tags = normalizeTags(current.tagsText),
            parentId = null,
            completedAt = current.completedAt,
            sortOrder = current.sortOrder,
        )

        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            runCatching {
                val id = repository.save(entity)
                current.pendingSubtasks.forEachIndexed { index, subtaskTitle ->
                    repository.save(
                        TodoEntity(
                            listId = entity.listId,
                            title = subtaskTitle,
                            parentId = id,
                            sortOrder = index,
                        ),
                    )
                }
                scheduler.cancel(id)
                val saved = entity.copy(id = id)
                if (saved.completedAt == null) scheduler.schedule(saved)
            }.onSuccess {
                _state.update { it.copy(saving = false, saved = true) }
            }.onFailure { throwable ->
                _state.update {
                    it.copy(saving = false, error = throwable.message ?: "保存失败")
                }
            }
        }
    }

    fun delete() {
        val current = _state.value
        if (current.id <= 0L) return
        viewModelScope.launch {
            repository.todo(current.id)?.let { repository.deleteWithSubtasks(it) }
            scheduler.cancel(current.id)
            _state.update { it.copy(saved = true) }
        }
    }

    private suspend fun load() {
        val lists = repository.lists.first()
        val settings = settingsRepository.settings.first()
        if (route.todoId <= 0L) {
            val listId = route.listId.takeIf { id -> lists.any { it.id == id } }
                ?: lists.firstOrNull()?.id
                ?: 0L
            // 新建任务预填设置里的默认提醒；-1 表示不提醒
            val defaultRemind = settings.defaultRemindMinutes.takeIf { it >= 0 }
            _state.update {
                it.copy(
                    lists = lists,
                    listId = listId,
                    remindMinutes = defaultRemind,
                    notificationsEnabled = settings.notificationsEnabled,
                    loading = false,
                )
            }
            return
        }

        val entity = repository.todo(route.todoId)
        if (entity == null) {
            _state.update { it.copy(lists = lists, loading = false, error = "任务不存在") }
            return
        }
        val dueDate = entity.dueAt?.toLocalDate() ?: LocalDate.now()
        val dueTime = entity.dueAt?.let { millis ->
            val time = java.time.Instant.ofEpochMilli(millis)
                .atZone(java.time.ZoneId.systemDefault())
                .toLocalTime()
            time.hour * 60 + time.minute
        } ?: 540
        val remindOffset = if (entity.dueAt != null && entity.remindAt != null) {
            ((entity.dueAt - entity.remindAt) / 60_000L).toInt().coerceAtLeast(0)
        } else {
            null
        }
        val rule = entity.repeatRule
        _state.value = TodoFormState(
            id = entity.id,
            listId = entity.listId,
            lists = lists,
            title = entity.title,
            note = entity.note,
            dueEnabled = entity.dueAt != null,
            dueDate = dueDate,
            dueTime = dueTime,
            remindMinutes = remindOffset,
            priority = entity.priority,
            repeatType = rule?.type ?: RepeatType.NONE,
            weekdaysMask = rule?.weekdaysMask?.takeIf { it != 0 }
                ?: (1 shl (dueDate.dayOfWeek.value - 1)),
            monthlyDay = rule?.dayOfMonth?.takeIf { it in 1..31 } ?: dueDate.dayOfMonth,
            yearlyMonth = rule?.month?.takeIf { it in 1..12 } ?: dueDate.monthValue,
            yearlyDay = rule?.day?.takeIf { it in 1..31 } ?: dueDate.dayOfMonth,
            everyNDays = rule?.everyNDays?.takeIf { it > 0 } ?: 2,
            tagsText = entity.tags,
            subtasks = repository.subtasks(entity.id).first(),
            loading = false,
            completedAt = entity.completedAt,
            sortOrder = entity.sortOrder,
            notificationsEnabled = settings.notificationsEnabled,
        )
    }

    private fun buildRepeatRule(state: TodoFormState): RepeatRule? = when (state.repeatType) {
        RepeatType.NONE -> null
        RepeatType.DAILY -> RepeatRule(type = RepeatType.DAILY)
        RepeatType.WEEKLY -> RepeatRule.weekly(
            state.weekdaysMask.takeIf { it != 0 }
                ?: (1 shl (state.dueDate.dayOfWeek.value - 1)),
        )

        RepeatType.MONTHLY -> RepeatRule.monthly(state.monthlyDay.coerceIn(1, 31))
        RepeatType.YEARLY -> RepeatRule.yearly(
            state.yearlyMonth.coerceIn(1, 12),
            state.yearlyDay.coerceIn(1, 31),
        )

        RepeatType.EVERY_N_DAYS -> RepeatRule.everyNDays(state.everyNDays.coerceAtLeast(1))
    }

    private fun normalizeTags(raw: String): String =
        raw.split(',', '，')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(",")
}
