package com.local.lifebook.feature.habit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.local.lifebook.core.database.entity.HabitEntity
import com.local.lifebook.core.database.entity.HabitRecordEntity
import com.local.lifebook.core.settings.SettingsRepository
import com.local.lifebook.feature.habit.data.HabitRepository
import com.local.lifebook.feature.habit.domain.HabitRhythm
import com.local.lifebook.feature.habit.domain.HabitSchedule
import com.local.lifebook.feature.habit.domain.HabitStatsCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 今日打卡页。一次加载全部习惯从最早开始日到今天的记录，
 * 使连续天数在列表上也能准确计算；数据量按个人习惯规模完全可控。
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HabitViewModel @Inject constructor(
    private val repository: HabitRepository,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    private val today = LocalDate.now()

    private val records = repository.allHabits.flatMapLatest { habits ->
        val from = habits.minOfOrNull { it.startDate } ?: today.toEpochDay()
        repository.recordsInRange(from.coerceAtMost(today.toEpochDay()), today.toEpochDay())
    }

    private val makeupWindow = settingsRepository.settings
        .map { it.makeupWindowDays }
        .distinctUntilChanged()

    val uiState: StateFlow<HabitUiState> = combine(
        repository.activeHabits,
        repository.allHabits,
        records,
        makeupWindow,
    ) { active, all, allRecords, window ->
        buildState(active, all, allRecords, window)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HabitUiState(today = today),
    )

    fun toggleToday(item: HabitTodayItem) {
        if (item.completedToday) {
            viewModelScope.launch {
                repository.clearRecord(item.habit.id, today.toEpochDay())
            }
        } else if (item.dailyTarget > 1) {
            // 多次型习惯：每次点击 +1，进度环同步推进
            checkIn(item, (item.todayCount + 1).coerceAtMost(item.dailyTarget))
        } else {
            checkIn(item, 1)
        }
    }

    fun adjustCount(item: HabitTodayItem, delta: Int) {
        val target = item.dailyTarget
        val newCount = (item.todayCount + delta).coerceIn(0, target)
        if (newCount == 0) {
            viewModelScope.launch { repository.clearRecord(item.habit.id, today.toEpochDay()) }
        } else {
            checkIn(item, newCount)
        }
    }

    fun backfill(item: HabitTodayItem, date: LocalDate) {
        viewModelScope.launch {
            repository.checkIn(
                habitId = item.habit.id,
                date = date.toEpochDay(),
                count = item.dailyTarget,
                isMakeup = true,
            )
        }
    }

    fun archive(item: HabitTodayItem) {
        viewModelScope.launch { repository.setArchived(item.habit.id, true) }
    }

    fun restore(habit: HabitEntity) {
        viewModelScope.launch { repository.setArchived(habit.id, false) }
    }

    fun delete(item: HabitTodayItem) {
        viewModelScope.launch { repository.deleteWithRecords(item.habit) }
    }

    private fun checkIn(item: HabitTodayItem, count: Int) {
        viewModelScope.launch {
            repository.checkIn(
                habitId = item.habit.id,
                date = today.toEpochDay(),
                count = count,
            )
        }
    }

    private fun buildState(
        active: List<HabitEntity>,
        all: List<HabitEntity>,
        allRecords: List<HabitRecordEntity>,
        makeupWindowDays: Int,
    ): HabitUiState {
        val byHabit = allRecords.groupBy { it.habitId }
        val todayEpoch = today.toEpochDay()
        val items = active.map { habit ->
            val habitRecords = byHabit[habit.id].orEmpty()
            val todayRecord = habitRecords.firstOrNull { it.date == todayEpoch }
            val target = HabitSchedule.dailyTarget(habit)
            val periodRange = HabitSchedule.periodRange(habit, today)
            val periodCount = if (periodRange == null) {
                0
            } else {
                val from = periodRange.start.toEpochDay()
                val to = periodRange.endInclusive.toEpochDay()
                habitRecords.filter { it.date in from..to }.sumOf { it.count }
            }
            val stats = HabitStatsCalculator.calculate(habit, habitRecords, today)
            val recentDays = (0 until makeupWindowDays).map { offset ->
                val date = today.minusDays(offset.toLong())
                val record = habitRecords.firstOrNull { it.date == date.toEpochDay() }
                HabitRecentDay(
                    date = date,
                    count = record?.count ?: 0,
                    scheduled = HabitSchedule.isScheduled(habit, date),
                    isMakeup = record?.isMakeup == true,
                )
            }
            HabitTodayItem(
                habit = habit,
                todayCount = todayRecord?.count ?: 0,
                dailyTarget = target,
                completedToday = (todayRecord?.count ?: 0) >= target,
                scheduledToday = HabitSchedule.isScheduled(habit, today),
                isMakeupToday = todayRecord?.isMakeup == true,
                periodLabel = HabitSchedule.periodLabel(habit),
                periodCount = periodCount,
                periodTarget = habit.targetCount.coerceAtLeast(1),
                frequencyText = HabitSchedule.frequencyLabel(habit),
                currentStreak = stats.currentStreak,
                recentDays = recentDays,
            )
        }
        val rhythm = HabitRhythm.summarize(active, allRecords, today)
        return HabitUiState(
            items = items,
            archivedHabits = all.filter { it.archived },
            makeupWindowDays = makeupWindowDays.coerceIn(1, 31),
            today = today,
            weekCheckins = rhythm.weekCheckins,
            longestStreak = items.maxOfOrNull { it.currentStreak } ?: 0,
            weekDays = rhythm.days,
        )
    }
}
