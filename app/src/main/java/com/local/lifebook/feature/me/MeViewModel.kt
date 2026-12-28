package com.local.lifebook.feature.me

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.local.lifebook.core.reminder.ReminderCoordinator
import com.local.lifebook.core.settings.AppSettings
import com.local.lifebook.core.settings.SettingsRepository
import com.local.lifebook.core.time.endExclusiveMillis
import com.local.lifebook.core.time.startOfDayMillis
import com.local.lifebook.feature.anniversary.data.AnniversaryRepository
import com.local.lifebook.feature.diary.data.DiaryRepository
import com.local.lifebook.feature.focus.data.FocusRepository
import com.local.lifebook.feature.habit.data.HabitRepository
import com.local.lifebook.feature.ledger.data.LedgerRepository
import com.local.lifebook.feature.me.domain.MeAggregator
import com.local.lifebook.feature.me.domain.MeToolSummary
import com.local.lifebook.feature.reading.data.ReadingRepository
import com.local.lifebook.feature.schedule.data.ScheduleRepository
import com.local.lifebook.feature.todo.data.TodoRepository
import com.local.lifebook.feature.weight.data.WeightRepository
import com.local.lifebook.feature.weight.domain.WeightUnit
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MeUiState(
    val loading: Boolean = true,
    val summary: MeToolSummary = MeToolSummary(),
    val settings: AppSettings = AppSettings(),
)

/** 我的页聚合：只读各模块 Repository，每张工具卡的状态都来自真实本地数据。 */
@HiltViewModel
class MeViewModel @Inject constructor(
    todoRepository: TodoRepository,
    scheduleRepository: ScheduleRepository,
    anniversaryRepository: AnniversaryRepository,
    diaryRepository: DiaryRepository,
    weightRepository: WeightRepository,
    focusRepository: FocusRepository,
    readingRepository: ReadingRepository,
    habitRepository: HabitRepository,
    ledgerRepository: LedgerRepository,
    settingsRepository: SettingsRepository,
    private val reminderCoordinator: ReminderCoordinator,
) : ViewModel() {

    private val today = LocalDate.now()
    private val dayStart = today.startOfDayMillis()
    private val dayEnd = today.endExclusiveMillis()
    private val monthStart = MeAggregator.monthStartMillis(today)
    private val monthEnd = MeAggregator.monthEndExclusiveMillis(today)

    private val planningFlow = combine(
        todoRepository.allTodos,
        scheduleRepository.allSchedules,
        anniversaryRepository.anniversaries,
        diaryRepository.allDiaries,
    ) { todos, schedules, anniversaries, diaries ->
        PlanningSummary(
            todoPending = MeAggregator.todoPending(todos),
            scheduleToday = MeAggregator.scheduleToday(schedules, today),
            anniversaryText = MeAggregator.anniversaryText(anniversaries, today),
            diaryText = MeAggregator.diaryText(diaries, today),
        )
    }

    private val weightFlow = combine(
        weightRepository.records,
        settingsRepository.settings,
    ) { records, settings ->
        MeAggregator.weightText(records, WeightUnit.fromStorage(settings.weightUnit))
    }

    private val focusTodayFlow = focusRepository.sessions(dayStart, dayEnd)
        .map { MeAggregator.focusMinutesToday(it) }

    private val monthlyFlow = combine(
        ledgerRepository.allTransactions(monthStart, monthEnd),
        habitRepository.recordsInRange(
            today.withDayOfMonth(1).toEpochDay(),
            today.withDayOfMonth(1).plusMonths(1).minusDays(1).toEpochDay(),
        ),
        focusRepository.sessions(monthStart, monthEnd),
        readingRepository.allExcerpts,
        diaryRepository.allDiaries,
    ) { transactions, habitRecords, focusSessions, excerpts, diaries ->
        MeAggregator.monthlyRecordCount(
            transactions = transactions.size,
            habitRecords = habitRecords.size,
            focusSessions = focusSessions.size,
            excerpts = excerpts.count { MeAggregator.isInMonth(it.createdAt, today) },
            diaries = diaries.count {
                val date = LocalDate.ofEpochDay(it.date)
                date.year == today.year && date.monthValue == today.monthValue
            },
        )
    }

    val state: StateFlow<MeUiState> = combine(
        planningFlow,
        weightFlow,
        focusTodayFlow,
        monthlyFlow,
        settingsRepository.settings,
    ) { planning, weightText, focusMinutes, monthlyRecords, settings ->
        MeUiState(
            loading = false,
            summary = MeToolSummary(
                todoPending = planning.todoPending,
                scheduleToday = planning.scheduleToday,
                anniversaryText = planning.anniversaryText,
                diaryText = planning.diaryText,
                weightText = weightText,
                focusMinutesToday = focusMinutes,
                monthlyRecords = monthlyRecords,
            ),
            settings = settings,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MeUiState(),
    )

    /** 系统通知权限恢复后，按最新数据重新安排提醒 */
    fun rescheduleReminders() {
        viewModelScope.launch {
            runCatching { reminderCoordinator.rescheduleAll() }
        }
    }

    private data class PlanningSummary(
        val todoPending: Int,
        val scheduleToday: Int,
        val anniversaryText: String,
        val diaryText: String,
    )
}