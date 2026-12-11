package com.local.lifebook.feature.habit.stats

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.local.lifebook.core.database.entity.HabitEntity
import com.local.lifebook.core.database.entity.HabitRecordEntity
import com.local.lifebook.feature.habit.data.HabitRepository
import com.local.lifebook.feature.habit.domain.HabitHeatCell
import com.local.lifebook.feature.habit.domain.HabitHeatmap
import com.local.lifebook.feature.habit.domain.HabitSchedule
import com.local.lifebook.feature.habit.domain.HabitStats
import com.local.lifebook.feature.habit.domain.HabitStatsCalculator
import com.local.lifebook.navigation.HabitStatsRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

enum class HabitHeatmapMode(val label: String) {
    MONTH("月"),
    YEAR("年"),
}

data class HabitWeekBar(
    val label: String,
    val date: LocalDate,
    val ratio: Float,
    val count: Int,
    val target: Int,
    val completed: Boolean,
)

data class HabitStatsUiState(
    val habit: HabitEntity? = null,
    val stats: HabitStats? = null,
    val weekBars: List<HabitWeekBar> = emptyList(),
    val monthWeeks: List<List<HabitHeatCell?>> = emptyList(),
    val yearWeeks: List<List<HabitHeatCell?>> = emptyList(),
    val month: YearMonth = YearMonth.now(),
    val year: Int = LocalDate.now().year,
    val mode: HabitHeatmapMode = HabitHeatmapMode.MONTH,
    val loading: Boolean = true,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HabitStatsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    repository: HabitRepository,
) : ViewModel() {

    private val route: HabitStatsRoute = savedStateHandle.toRoute()
    private val today = LocalDate.now()

    private val month = MutableStateFlow(YearMonth.from(today))
    private val year = MutableStateFlow(today.year)
    private val mode = MutableStateFlow(HabitHeatmapMode.MONTH)

    private val habit = repository.habit(route.habitId)
    private val records = habit.flatMapLatest { current ->
        if (current == null) {
            flowOf(emptyList())
        } else {
            repository.records(current.id, current.startDate, today.toEpochDay())
        }
    }

    val uiState: StateFlow<HabitStatsUiState> = combine(
        habit,
        records,
        month,
        year,
        mode,
    ) { currentHabit, allRecords, currentMonth, currentYear, currentMode ->
        buildState(currentHabit, allRecords, currentMonth, currentYear, currentMode)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HabitStatsUiState(),
    )

    fun previousMonth() = month.update {
        if (it.isAfter(YearMonth.of(1900, 1))) it.minusMonths(1) else it
    }

    fun nextMonth() = month.update { if (it.isBefore(YearMonth.now().plusMonths(24))) it.plusMonths(1) else it }

    fun previousYear() = year.update { if (it > 1900) it - 1 else it }

    fun nextYear() = year.update { if (it < today.year + 10) it + 1 else it }

    fun setMode(value: HabitHeatmapMode) {
        mode.value = value
    }

    private fun buildState(
        habit: HabitEntity?,
        records: List<HabitRecordEntity>,
        month: YearMonth,
        year: Int,
        mode: HabitHeatmapMode,
    ): HabitStatsUiState {
        if (habit == null) {
            return HabitStatsUiState(month = month, year = year, mode = mode, loading = false)
        }
        val stats = HabitStatsCalculator.calculate(habit, records, today)
        val byDate = records.associateBy { it.date }
        val target = HabitSchedule.dailyTarget(habit)
        val week = HabitSchedule.weekRange(today)
        val weekBars = (0..6).map { offset ->
            val date = week.start.plusDays(offset.toLong())
            val count = byDate[date.toEpochDay()]?.count ?: 0
            HabitWeekBar(
                label = weekdayShort[offset],
                date = date,
                ratio = if (date.isAfter(today)) 0f else (count.toFloat() / target).coerceIn(0f, 1f),
                count = count,
                target = target,
                completed = count >= target,
            )
        }
        return HabitStatsUiState(
            habit = habit,
            stats = stats,
            weekBars = weekBars,
            monthWeeks = HabitHeatmap.monthWeeks(habit, records, month, today),
            yearWeeks = HabitHeatmap.yearWeeks(habit, records, year, today),
            month = month,
            year = year,
            mode = mode,
            loading = false,
        )
    }

    private companion object {
        val weekdayShort = arrayOf("一", "二", "三", "四", "五", "六", "日")
    }
}
