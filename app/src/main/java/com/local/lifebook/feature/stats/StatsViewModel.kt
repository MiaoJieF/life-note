package com.local.lifebook.feature.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.local.lifebook.core.database.entity.AnniversaryEntity
import com.local.lifebook.core.database.entity.BookEntity
import com.local.lifebook.core.database.entity.DiaryEntity
import com.local.lifebook.core.database.entity.ExcerptEntity
import com.local.lifebook.core.database.entity.ScheduleEntity
import com.local.lifebook.core.database.entity.TodoEntity
import com.local.lifebook.core.model.TransactionKind
import com.local.lifebook.core.time.endExclusiveMillis
import com.local.lifebook.core.time.startOfDayMillis
import com.local.lifebook.feature.anniversary.data.AnniversaryRepository
import com.local.lifebook.feature.diary.data.DiaryRepository
import com.local.lifebook.feature.focus.data.FocusRepository
import com.local.lifebook.feature.habit.data.HabitRepository
import com.local.lifebook.feature.ledger.data.LedgerRepository
import com.local.lifebook.feature.reading.data.ReadingRepository
import com.local.lifebook.feature.schedule.data.ScheduleRepository
import com.local.lifebook.feature.stats.domain.OverviewStats
import com.local.lifebook.feature.stats.domain.OverviewStatsCalculator
import com.local.lifebook.feature.stats.domain.StatsInput
import com.local.lifebook.feature.todo.data.TodoRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class StatsUiState(
    val loading: Boolean = true,
    val stats: OverviewStats = OverviewStats(),
)

@HiltViewModel
class StatsViewModel @Inject constructor(
    todoRepository: TodoRepository,
    habitRepository: HabitRepository,
    ledgerRepository: LedgerRepository,
    focusRepository: FocusRepository,
    readingRepository: ReadingRepository,
    diaryRepository: DiaryRepository,
    anniversaryRepository: AnniversaryRepository,
    scheduleRepository: ScheduleRepository,
) : ViewModel() {

    private val today = LocalDate.now()
    private val todayStart = today.startOfDayMillis()
    private val todayEnd = today.endExclusiveMillis()
    private val monthStart = today.withDayOfMonth(1).startOfDayMillis()
    private val monthEnd = today.plusMonths(1).withDayOfMonth(1).startOfDayMillis()
    private val weekStartDay = today.minusDays((today.dayOfWeek.value - 1).toLong())
    private val weekStart = weekStartDay.startOfDayMillis()

    private val ledger = combine(
        ledgerRepository.allTransactions(monthStart, monthEnd),
        ledgerRepository.categories(TransactionKind.EXPENSE),
    ) { transactions, categories -> transactions to categories }

    private val habits = combine(
        habitRepository.activeHabits,
        habitRepository.recordsInRange(today.minusDays(6).toEpochDay(), today.toEpochDay()),
    ) { list, records -> list to records }

    private val focus = combine(
        focusRepository.sessions(todayStart, todayEnd),
        focusRepository.sessions(weekStart, todayEnd),
    ) { todaySessions, weekSessions -> todaySessions to weekSessions }

    private val planning = combine(
        todoRepository.allTodos,
        todoRepository.allSubtasks,
        scheduleRepository.allSchedules,
    ) { todos, subtasks, schedules ->
        PlanningData(todos = todos + subtasks, schedules = schedules)
    }

    private val content = combine(
        readingRepository.books,
        readingRepository.allExcerpts,
        diaryRepository.allDiaries,
        anniversaryRepository.anniversaries,
    ) { books, excerpts, diaries, anniversaries ->
        ContentData(books, excerpts, diaries, anniversaries)
    }

    val state: StateFlow<StatsUiState> = combine(
        ledger,
        habits,
        focus,
        planning,
        content,
    ) { ledgerData, habitData, focusData, planningData, contentData ->
        StatsUiState(
            loading = false,
            stats = OverviewStatsCalculator.build(
                input = StatsInput(
                    monthTransactions = ledgerData.first,
                    categories = ledgerData.second,
                    habits = habitData.first,
                    habitRecords = habitData.second,
                    todayFocusSessions = focusData.first,
                    weekFocusSessions = focusData.second,
                    todos = planningData.todos,
                    schedules = planningData.schedules,
                    books = contentData.books,
                    excerpts = contentData.excerpts,
                    diaries = contentData.diaries,
                    anniversaries = contentData.anniversaries,
                ),
                today = today,
                now = System.currentTimeMillis(),
            ),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StatsUiState(),
    )

    private data class PlanningData(
        val todos: List<TodoEntity>,
        val schedules: List<ScheduleEntity>,
    )

    private data class ContentData(
        val books: List<BookEntity>,
        val excerpts: List<ExcerptEntity>,
        val diaries: List<DiaryEntity>,
        val anniversaries: List<AnniversaryEntity>,
    )
}
