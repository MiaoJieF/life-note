package com.local.lifebook.feature.anniversary.edit

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.local.lifebook.core.database.entity.AnniversaryEntity
import com.local.lifebook.core.model.AnniversaryDirection
import com.local.lifebook.core.model.RepeatType
import com.local.lifebook.core.time.LunarCalendar
import com.local.lifebook.core.time.dayNameOf
import com.local.lifebook.core.time.monthNameOf
import com.local.lifebook.feature.anniversary.data.AnniversaryRepository
import com.local.lifebook.feature.anniversary.domain.AnniversaryReminderPlanner
import com.local.lifebook.feature.anniversary.reminder.AnniversaryReminderScheduler
import com.local.lifebook.navigation.AnniversaryEditRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import androidx.navigation.toRoute

/** 编辑表单状态。日期选择统一先落到公历，农历字段只在该模式下参与保存。 */
data class AnniversaryFormState(
    val id: Long = 0L,
    val title: String = "",
    val direction: AnniversaryDirection = AnniversaryDirection.COUNTDOWN,
    val isLunar: Boolean = false,
    val solarDate: LocalDate = LocalDate.now(),
    val lunarMonth: Int = 1,
    val lunarDay: Int = 1,
    val isLeapMonth: Boolean = false,
    val lunarStartYearText: String = currentLunarYear().toString(),
    val repeatType: RepeatType = RepeatType.NONE,
    val remindDays: Set<Int> = emptySet(),
    val remindTime: Int? = null,
    val pinned: Boolean = false,
    val color: Int = 0,
    val icon: String = "",
    val note: String = "",
    val loading: Boolean = true,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val error: String? = null,
) {
    val isEditing: Boolean get() = id > 0L
}

@HiltViewModel
class AnniversaryEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: AnniversaryRepository,
    private val scheduler: AnniversaryReminderScheduler,
) : ViewModel() {

    private val route: AnniversaryEditRoute = savedStateHandle.toRoute()

    private val _state = MutableStateFlow(AnniversaryFormState())
    val state: StateFlow<AnniversaryFormState> = _state.asStateFlow()

    init {
        viewModelScope.launch { load(route.anniversaryId) }
    }

    fun update(transform: (AnniversaryFormState) -> AnniversaryFormState) {
        _state.update(transform)
    }

    fun save() {
        val current = _state.value
        if (current.loading || current.saving) return
        val title = current.title.trim()
        if (title.isEmpty()) {
            _state.update { it.copy(error = "请填写纪念日标题") }
            return
        }

        val targetEpochDay = if (current.isLunar) {
            resolveLunarTarget(current) ?: run {
                val monthText = (if (current.isLeapMonth) "闰" else "") + monthNameOf(current.lunarMonth)
                _state.update {
                    it.copy(error = "所选农历$monthText${dayNameOf(current.lunarDay)}不存在，请调整月份或日期")
                }
                return
            }
        } else {
            current.solarDate.toEpochDay()
        }

        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            val entity = AnniversaryEntity(
                id = current.id,
                title = title,
                targetDate = targetEpochDay,
                isLunar = current.isLunar,
                lunarMonth = current.lunarMonth.takeIf { current.isLunar },
                lunarDay = current.lunarDay.takeIf { current.isLunar },
                isLeapMonth = current.isLunar && current.isLeapMonth,
                repeatType = current.repeatType,
                direction = current.direction,
                remindDaysBefore = current.remindDays.sorted().joinToString(","),
                remindTime = current.remindTime,
                pinned = current.pinned,
                color = current.color,
                icon = current.icon,
                note = current.note.trim(),
            )
            runCatching { repository.save(entity) }
                .onSuccess { _state.update { it.copy(saving = false, saved = true) } }
                .onFailure { throwable ->
                    _state.update { it.copy(saving = false, error = throwable.message ?: "保存失败") }
                }
        }
    }

    fun delete() {
        val id = _state.value.id
        if (id <= 0L) return
        viewModelScope.launch {
            repository.anniversary(id).first()?.let { repository.delete(it) }
            scheduler.cancel(id)
            _state.update { it.copy(saved = true) }
        }
    }

    private suspend fun load(id: Long) {
        if (id <= 0L) {
            _state.update { it.copy(loading = false) }
            return
        }
        val entity = repository.anniversary(id).first()
        if (entity == null) {
            _state.update { it.copy(loading = false, error = "纪念日不存在") }
            return
        }
        val solarDate = LocalDate.ofEpochDay(entity.targetDate)
        val lunarDate = if (entity.isLunar) LunarCalendar.solarToLunar(solarDate) else null
        _state.value = AnniversaryFormState(
            id = entity.id,
            title = entity.title,
            direction = entity.direction,
            isLunar = entity.isLunar,
            solarDate = solarDate,
            lunarMonth = entity.lunarMonth ?: lunarDate?.month ?: 1,
            lunarDay = entity.lunarDay ?: lunarDate?.day ?: 1,
            isLeapMonth = entity.isLeapMonth,
            lunarStartYearText = (lunarDate?.year ?: currentLunarYear()).toString(),
            repeatType = entity.repeatType,
            remindDays = AnniversaryReminderPlanner.parseDaysBefore(entity.remindDaysBefore).toSet(),
            remindTime = entity.remindTime,
            pinned = entity.pinned,
            color = entity.color,
            icon = entity.icon,
            note = entity.note,
            loading = false,
        )
    }

    /**
     * 农历目标日期：
     * - 正数：使用用户填写的起始农历年，要求该年确实存在所选闰月；
     * - 倒数：从当前农历年开始向后查找第一个未来日期，闰月不存在则顺延。
     */
    private fun resolveLunarTarget(state: AnniversaryFormState): Long? {
        if (state.direction == AnniversaryDirection.COUNT_UP) {
            val year = state.lunarStartYearText.toIntOrNull() ?: return null
            return LunarCalendar.lunarToSolar(
                year = year,
                month = state.lunarMonth,
                day = state.lunarDay,
                isLeapMonth = state.isLeapMonth,
            )?.toEpochDay()
        }

        val today = LocalDate.now()
        val startYear = currentLunarYear()
        for (year in startYear..LunarCalendar.MAX_YEAR) {
            val date = LunarCalendar.lunarToSolar(
                year = year,
                month = state.lunarMonth,
                day = state.lunarDay,
                isLeapMonth = state.isLeapMonth,
            ) ?: continue
            if (!date.isBefore(today)) return date.toEpochDay()
        }
        return null
    }
}

private fun currentLunarYear(): Int {
    val today = LocalDate.now()
    return LunarCalendar.solarToLunar(today)?.year ?: today.year
}
