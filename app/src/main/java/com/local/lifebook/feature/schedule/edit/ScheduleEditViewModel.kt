package com.local.lifebook.feature.schedule.edit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.local.lifebook.core.database.entity.ScheduleEntity
import com.local.lifebook.core.model.RepeatRule
import com.local.lifebook.core.model.RepeatType
import com.local.lifebook.core.reminder.ReminderCoordinator
import com.local.lifebook.core.settings.SettingsRepository
import com.local.lifebook.core.time.endExclusiveMillis
import com.local.lifebook.core.time.startOfDayMillis
import com.local.lifebook.core.time.toLocalDate
import com.local.lifebook.feature.schedule.data.ScheduleRepository
import com.local.lifebook.feature.schedule.reminder.ScheduleReminderScheduler
import com.local.lifebook.navigation.ScheduleEditRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ScheduleFormState(
    val id: Long = 0L,
    val title: String = "",
    val allDay: Boolean = false,
    val startDate: LocalDate = LocalDate.now(),
    val startTime: Int = 540,
    val endEnabled: Boolean = false,
    val endDate: LocalDate = LocalDate.now(),
    val endTime: Int = 600,
    val location: String = "",
    val note: String = "",
    val color: Int = 0,
    /** -1 表示不提醒 */
    val remindMinutes: Int = -1,
    val repeatType: RepeatType = RepeatType.NONE,
    val weekdaysMask: Int = 0,
    val monthlyDay: Int = LocalDate.now().dayOfMonth,
    val yearlyMonth: Int = LocalDate.now().monthValue,
    val yearlyDay: Int = LocalDate.now().dayOfMonth,
    val everyNDays: Int = 2,
    val loading: Boolean = true,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val error: String? = null,
    val notificationsEnabled: Boolean = true,
) {
    val isEditing: Boolean get() = id > 0L
}

@HiltViewModel
class ScheduleEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: ScheduleRepository,
    private val scheduler: ScheduleReminderScheduler,
    private val settingsRepository: SettingsRepository,
    private val reminderCoordinator: ReminderCoordinator,
) : ViewModel() {

    private val route: ScheduleEditRoute = savedStateHandle.toRoute()

    private val _state = MutableStateFlow(ScheduleFormState())
    val state: StateFlow<ScheduleFormState> = _state.asStateFlow()

    init {
        viewModelScope.launch { load() }
    }

    fun update(transform: (ScheduleFormState) -> ScheduleFormState) {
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
                        ?: (1 shl (current.startDate.dayOfWeek.value - 1)),
                )

                RepeatType.MONTHLY -> current.copy(
                    repeatType = type,
                    monthlyDay = current.startDate.dayOfMonth,
                )

                RepeatType.YEARLY -> current.copy(
                    repeatType = type,
                    yearlyMonth = current.startDate.monthValue,
                    yearlyDay = current.startDate.dayOfMonth,
                )

                RepeatType.EVERY_N_DAYS -> current.copy(
                    repeatType = type,
                    everyNDays = current.everyNDays.coerceAtLeast(1),
                )

                else -> current.copy(repeatType = type)
            }
        }
    }

    fun save() {
        val current = _state.value
        if (current.loading || current.saving) return
        val title = current.title.trim()
        if (title.isEmpty()) {
            _state.update { it.copy(error = "请填写日程标题") }
            return
        }

        val zone = ZoneId.systemDefault()
        val startAt = if (current.allDay) {
            current.startDate.startOfDayMillis()
        } else {
            current.startDate
                .atTime(current.startTime / 60, current.startTime % 60)
                .atZone(zone)
                .toInstant()
                .toEpochMilli()
        }
        val endAt = when {
            !current.endEnabled -> null
            current.allDay -> current.endDate.endExclusiveMillis() - 1L
            else -> current.endDate
                .atTime(current.endTime / 60, current.endTime % 60)
                .atZone(zone)
                .toInstant()
                .toEpochMilli()
        }
        if (endAt != null && endAt <= startAt) {
            _state.update { it.copy(error = "结束时间需要晚于开始时间") }
            return
        }

        val entity = ScheduleEntity(
            id = current.id,
            title = title,
            startAt = startAt,
            endAt = endAt,
            allDay = current.allDay,
            location = current.location.trim(),
            note = current.note.trim(),
            color = current.color,
            remindMinutes = current.remindMinutes,
            repeatRule = buildRepeatRule(current),
        )

        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            runCatching {
                val id = repository.save(entity)
                scheduler.cancel(id)
                scheduler.schedule(entity.copy(id = id))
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
        val id = _state.value.id
        if (id <= 0L) return
        viewModelScope.launch {
            repository.schedule(id)?.let { repository.delete(it) }
            scheduler.cancel(id)
            _state.update { it.copy(saved = true) }
        }
    }

    private suspend fun load() {
        val settings = settingsRepository.settings.first()
        if (route.scheduleId <= 0L) {
            val date = if (route.dateEpochDay > 0L) {
                LocalDate.ofEpochDay(route.dateEpochDay)
            } else {
                LocalDate.now()
            }
            _state.update {
                it.copy(
                    startDate = date,
                    endDate = date,
                    monthlyDay = date.dayOfMonth,
                    yearlyMonth = date.monthValue,
                    yearlyDay = date.dayOfMonth,
                    weekdaysMask = 1 shl (date.dayOfWeek.value - 1),
                    // 新建日程预填设置里的默认提醒（-1 表示不提醒）
                    remindMinutes = settings.defaultRemindMinutes,
                    notificationsEnabled = settings.notificationsEnabled,
                    loading = false,
                )
            }
            return
        }

        val entity = repository.schedule(route.scheduleId)
        if (entity == null) {
            _state.update { it.copy(loading = false, error = "日程不存在") }
            return
        }
        val startDate = entity.startAt.toLocalDate()
        val startTime = entity.startAt.toLocalTimeOfDay()
        val endDate = entity.endAt?.toLocalDate() ?: startDate
        val endTime = entity.endAt?.toLocalTimeOfDay() ?: 600
        val rule = entity.repeatRule
        _state.value = ScheduleFormState(
            id = entity.id,
            title = entity.title,
            allDay = entity.allDay,
            startDate = startDate,
            startTime = startTime,
            endEnabled = entity.endAt != null,
            endDate = endDate,
            endTime = endTime,
            location = entity.location,
            note = entity.note,
            color = entity.color,
            remindMinutes = entity.remindMinutes,
            repeatType = rule?.type ?: RepeatType.NONE,
            weekdaysMask = rule?.weekdaysMask?.takeIf { it != 0 }
                ?: (1 shl (startDate.dayOfWeek.value - 1)),
            monthlyDay = rule?.dayOfMonth?.takeIf { it in 1..31 } ?: startDate.dayOfMonth,
            yearlyMonth = rule?.month?.takeIf { it in 1..12 } ?: startDate.monthValue,
            yearlyDay = rule?.day?.takeIf { it in 1..31 } ?: startDate.dayOfMonth,
            everyNDays = rule?.everyNDays?.takeIf { it > 0 } ?: 2,
            loading = false,
            notificationsEnabled = settings.notificationsEnabled,
        )
    }

    private fun buildRepeatRule(state: ScheduleFormState): RepeatRule? = when (state.repeatType) {
        RepeatType.NONE -> null
        RepeatType.DAILY -> RepeatRule(type = RepeatType.DAILY)
        RepeatType.WEEKLY -> RepeatRule.weekly(
            state.weekdaysMask.takeIf { it != 0 }
                ?: (1 shl (state.startDate.dayOfWeek.value - 1)),
        )

        RepeatType.MONTHLY -> RepeatRule.monthly(state.monthlyDay.coerceIn(1, 31))
        RepeatType.YEARLY -> RepeatRule.yearly(
            state.yearlyMonth.coerceIn(1, 12),
            state.yearlyDay.coerceIn(1, 31),
        )

        RepeatType.EVERY_N_DAYS -> RepeatRule.everyNDays(state.everyNDays.coerceAtLeast(1))
    }
}

private fun Long.toLocalTimeOfDay(): Int {
    val time = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalTime()
    return time.hour * 60 + time.minute
}
