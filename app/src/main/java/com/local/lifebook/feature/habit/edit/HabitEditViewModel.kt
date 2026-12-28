package com.local.lifebook.feature.habit.edit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.local.lifebook.core.database.entity.HabitEntity
import com.local.lifebook.core.model.HabitFrequency
import com.local.lifebook.feature.habit.HabitColors
import com.local.lifebook.feature.habit.data.HabitRepository
import com.local.lifebook.navigation.HabitEditRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HabitFormState(
    val id: Long = 0L,
    val name: String = "",
    val icon: String = "",
    val color: Int = 0,
    val frequency: HabitFrequency = HabitFrequency.DAILY,
    val targetCountText: String = "1",
    val weekdaysMask: Int = 0x1F,
    val startDate: LocalDate = LocalDate.now(),
    val remindEnabled: Boolean = false,
    val remindTime: Int = 540,
    val note: String = "",
    val archived: Boolean = false,
    val loading: Boolean = true,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val error: String? = null,
) {
    val isEditing: Boolean get() = id > 0L
}

@HiltViewModel
class HabitEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: HabitRepository,
) : ViewModel() {

    private val route: HabitEditRoute = savedStateHandle.toRoute()

    private val _state = MutableStateFlow(HabitFormState())
    val state: StateFlow<HabitFormState> = _state.asStateFlow()

    init {
        viewModelScope.launch { load(route.habitId) }
    }

    fun update(transform: (HabitFormState) -> HabitFormState) {
        _state.update { current -> transform(current).copy(error = null) }
    }

    fun save() {
        val current = _state.value
        if (current.loading || current.saving) return
        val name = current.name.trim()
        if (name.isEmpty()) {
            _state.update { it.copy(error = "请填写习惯名称") }
            return
        }
        val target = current.targetCountText.toIntOrNull() ?: 0
        if (target !in 1..999) {
            _state.update { it.copy(error = "目标次数需在 1 到 999 之间") }
            return
        }
        if (current.frequency == HabitFrequency.SPECIFIC_WEEKDAYS && current.weekdaysMask == 0) {
            _state.update { it.copy(error = "请至少选择一个打卡日") }
            return
        }

        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            runCatching {
                repository.save(
                    HabitEntity(
                        id = current.id,
                        name = name,
                        icon = current.icon,
                        color = current.color,
                        frequency = current.frequency,
                        targetCount = target,
                        weekdaysMask = if (current.frequency == HabitFrequency.SPECIFIC_WEEKDAYS) {
                            current.weekdaysMask
                        } else {
                            0
                        },
                        startDate = current.startDate.toEpochDay(),
                        remindTime = current.remindTime.takeIf { current.remindEnabled },
                        note = current.note.trim(),
                    ),
                )
            }.onSuccess {
                _state.update { it.copy(saving = false, saved = true) }
            }.onFailure { throwable ->
                _state.update { it.copy(saving = false, error = throwable.message ?: "保存失败") }
            }
        }
    }

    fun archive() {
        val id = _state.value.id
        if (id <= 0L) return
        viewModelScope.launch {
            repository.setArchived(id, true)
            _state.update { it.copy(saved = true) }
        }
    }

    fun delete() {
        val id = _state.value.id
        if (id <= 0L) return
        viewModelScope.launch {
            repository.habitSnapshot(id)?.let { repository.deleteWithRecords(it) }
            _state.update { it.copy(saved = true) }
        }
    }

    private suspend fun load(id: Long) {
        if (id <= 0L) {
            _state.update { it.copy(loading = false) }
            return
        }
        val habit = repository.habit(id).first()
        if (habit == null) {
            _state.update { it.copy(loading = false, error = "习惯不存在") }
            return
        }
        _state.value = HabitFormState(
            id = habit.id,
            name = habit.name,
            icon = habit.icon,
            color = HabitColors.normalize(habit.color),
            frequency = habit.frequency,
            targetCountText = habit.targetCount.coerceAtLeast(1).toString(),
            weekdaysMask = habit.weekdaysMask,
            startDate = LocalDate.ofEpochDay(habit.startDate),
            remindEnabled = habit.remindTime != null,
            remindTime = habit.remindTime ?: 540,
            note = habit.note,
            archived = habit.archived,
            loading = false,
        )
    }
}
