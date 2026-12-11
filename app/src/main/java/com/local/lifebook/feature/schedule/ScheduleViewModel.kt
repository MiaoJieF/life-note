package com.local.lifebook.feature.schedule

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.local.lifebook.core.database.entity.ScheduleEntity
import com.local.lifebook.core.time.endExclusiveMillis
import com.local.lifebook.core.time.startMillis
import com.local.lifebook.core.time.startOfDayMillis
import com.local.lifebook.core.time.toLocalDate
import com.local.lifebook.feature.schedule.data.ScheduleRepository
import com.local.lifebook.feature.schedule.domain.ScheduleOccurrence
import com.local.lifebook.feature.schedule.domain.ScheduleRecurrence
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class ScheduleUiState(
    val loading: Boolean = true,
    val month: YearMonth = YearMonth.now(),
    val selectedDate: LocalDate = LocalDate.now(),
    val markedDates: Set<LocalDate> = emptySet(),
    val dayItems: List<ScheduleOccurrence> = emptyList(),
    val monthCount: Int = 0,
)

@HiltViewModel
class ScheduleViewModel @Inject constructor(
    repository: ScheduleRepository,
) : ViewModel() {

    private val month = MutableStateFlow(YearMonth.now())
    private val selectedDate = MutableStateFlow(LocalDate.now())

    val state: StateFlow<ScheduleUiState> = combine(
        repository.allSchedules,
        month,
        selectedDate,
    ) { schedules, currentMonth, currentDate ->
        buildState(schedules, currentMonth, currentDate)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ScheduleUiState(),
    )

    fun previousMonth() {
        changeMonth(month.value.minusMonths(1))
    }

    fun nextMonth() {
        changeMonth(month.value.plusMonths(1))
    }

    fun goToday() {
        val today = LocalDate.now()
        month.value = YearMonth.from(today)
        selectedDate.value = today
    }

    fun selectDate(date: LocalDate) {
        selectedDate.value = date
        month.value = YearMonth.from(date)
    }

    private fun changeMonth(target: YearMonth) {
        month.value = target
        val today = LocalDate.now()
        selectedDate.value = if (YearMonth.from(today) == target) {
            today
        } else {
            target.atDay(1)
        }
    }

    private fun buildState(
        schedules: List<ScheduleEntity>,
        currentMonth: YearMonth,
        currentDate: LocalDate,
    ): ScheduleUiState {
        val monthStart = currentMonth.startMillis()
        val monthEnd = currentMonth.endExclusiveMillis()
        val monthOccurrences = schedules.flatMap { schedule ->
            ScheduleRecurrence.occurrencesInRange(schedule, monthStart, monthEnd)
        }

        val marked = buildSet {
            monthOccurrences.forEach { occurrence ->
                val startDate = occurrence.startAt.toLocalDate()
                val endDate = if (occurrence.durationMillis > 0L) {
                    (occurrence.endAt - 1L).toLocalDate()
                } else {
                    startDate
                }
                var date = maxOf(startDate, currentMonth.atDay(1))
                val last = minOf(endDate, currentMonth.atEndOfMonth())
                while (!date.isAfter(last)) {
                    add(date)
                    date = date.plusDays(1)
                }
            }
        }

        val dayStart = currentDate.startOfDayMillis()
        val dayEnd = currentDate.endExclusiveMillis()
        val dayItems = monthOccurrences
            .filter { occurrence ->
                if (occurrence.durationMillis > 0L) {
                    occurrence.startAt < dayEnd && occurrence.endAt > dayStart
                } else {
                    occurrence.startAt >= dayStart && occurrence.startAt < dayEnd
                }
            }
            .sortedWith(
                compareByDescending<ScheduleOccurrence> { it.allDay }
                    .thenBy { it.startAt },
            )

        return ScheduleUiState(
            loading = false,
            month = currentMonth,
            selectedDate = currentDate,
            markedDates = marked,
            dayItems = dayItems,
            monthCount = monthOccurrences.size,
        )
    }
}
