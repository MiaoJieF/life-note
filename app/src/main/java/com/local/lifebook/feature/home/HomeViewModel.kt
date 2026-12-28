package com.local.lifebook.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.local.lifebook.core.database.entity.AnniversaryEntity
import com.local.lifebook.core.database.entity.TodoEntity
import com.local.lifebook.core.reminder.MissedReminderNotice
import com.local.lifebook.core.reminder.ReminderTicket
import com.local.lifebook.core.time.LunarCalendar
import com.local.lifebook.core.time.endExclusiveMillis
import com.local.lifebook.core.time.startOfDayMillis
import com.local.lifebook.core.settings.SettingsRepository
import com.local.lifebook.feature.anniversary.data.AnniversaryRepository
import com.local.lifebook.feature.home.domain.HomeLayout
import com.local.lifebook.feature.home.domain.HomeModule
import com.local.lifebook.feature.focus.data.FocusRepository
import com.local.lifebook.feature.habit.data.HabitRepository
import com.local.lifebook.feature.home.domain.HomeAggregator
import com.local.lifebook.feature.home.domain.HomeExcerptSummary
import com.local.lifebook.feature.home.domain.HomeFocusSummary
import com.local.lifebook.feature.home.domain.HomeGreeting
import com.local.lifebook.feature.home.domain.HomeHabitItem
import com.local.lifebook.feature.home.domain.HomeLedgerSummary
import com.local.lifebook.feature.home.domain.HomeSnapshot
import com.local.lifebook.feature.home.domain.HomeTodoItem
import com.local.lifebook.feature.ledger.data.LedgerRepository
import com.local.lifebook.feature.reading.data.ReadingRepository
import com.local.lifebook.feature.todo.data.TodoRepository
import com.local.lifebook.feature.todo.reminder.TodoReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val loading: Boolean = true,
    val today: LocalDate = LocalDate.now(),
    val lunarText: String? = null,
    val greeting: String = "",
    val snapshot: HomeSnapshot = HomeSnapshot(),
    val layout: HomeLayout = HomeLayout(),
    val missed: List<ReminderTicket> = emptyList(),
)

/**
 * 首页聚合：只读取各模块 Repository，不直接访问 DAO。
 * 六张卡片的数据范围在构造时固定为「今天 / 近 7 天」，减少首页实时计算量。
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val todoRepository: TodoRepository,
    private val habitRepository: HabitRepository,
    private val anniversaryRepository: AnniversaryRepository,
    private val ledgerRepository: LedgerRepository,
    private val focusRepository: FocusRepository,
    private val readingRepository: ReadingRepository,
    private val todoReminderScheduler: TodoReminderScheduler,
    private val settingsRepository: SettingsRepository,
    private val missedReminderNotice: MissedReminderNotice,
) : ViewModel() {

    private val today = LocalDate.now()
    private val startOfToday = today.startOfDayMillis()
    private val endOfToday = today.endExclusiveMillis()
    private val monthStart = today.withDayOfMonth(1).startOfDayMillis()
    private val monthEnd = today.withDayOfMonth(1).plusMonths(1).startOfDayMillis()

    private val habits = habitRepository.activeHabits

    /** 连续天数需要历史记录，因此从最早的开始日一直取到今天 */
    private val habitRecords = habits.flatMapLatest { list ->
        val from = list.minOfOrNull { it.startDate } ?: today.toEpochDay()
        habitRepository.recordsInRange(minOf(from, today.toEpochDay()), today.toEpochDay())
    }

    private val habitItems = combine(habits, habitRecords) { list, records ->
        HomeAggregator.todayHabits(list, records, today)
    }

    /** 取当前自然月全部流水，用于本月结余；近 7 天序列仍由聚合器按日归组 */
    private val ledgerSummary = ledgerRepository.allTransactions(monthStart, monthEnd)
        .map { HomeAggregator.ledgerSummary(it, today) }

    private val focusSummary = focusRepository.sessions(startOfToday, endOfToday)
        .map { HomeAggregator.focusSummary(it) }

    private val recentExcerpt = combine(
        readingRepository.books,
        readingRepository.allExcerpts,
    ) { books, excerpts ->
        HomeAggregator.recentExcerpt(books, excerpts)
    }

    private val layoutFlow = settingsRepository.settings.map { settings ->
        HomeLayout.from(settings.homeModuleOrder, settings.homeHiddenModules)
    }

    private val coreState = combine(
        todoRepository.allTodos,
        habitItems,
        anniversaryRepository.anniversaries,
        ledgerSummary,
        combine(focusSummary, recentExcerpt) { focus, excerpt -> focus to excerpt },
    ) { todos, habits, anniversaries, ledger, extra ->
        buildState(todos, habits, anniversaries, ledger, extra.first, extra.second)
    }

    private val layoutAndMissed = combine(
        layoutFlow,
        missedReminderNotice.missed,
    ) { layout, missed -> layout to missed }

    val state: StateFlow<HomeUiState> = combine(coreState, layoutAndMissed) { core, extra ->
        core.copy(layout = extra.first, missed = extra.second)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(
            today = today,
            lunarText = LunarCalendar.solarToLunar(today)?.text,
            missed = missedReminderNotice.missed.value,
        ),
    )

    fun dismissMissedReminders() {
        missedReminderNotice.dismiss()
    }

    /** 调整模块顺序；offset 为负向上移、为正向下移 */
    fun moveHomeModule(module: HomeModule, offset: Int) {
        val order = state.value.layout.order.toMutableList()
        val index = order.indexOf(module)
        val target = index + offset
        if (index < 0 || target !in order.indices) return
        order.removeAt(index)
        order.add(target, module)
        viewModelScope.launch {
            settingsRepository.setHomeModuleOrder(order.map { it.id })
        }
    }

    fun setHomeModuleVisible(module: HomeModule, visible: Boolean) {
        val hidden = state.value.layout.hidden.toMutableSet()
        if (visible) hidden.remove(module) else hidden.add(module)
        viewModelScope.launch {
            settingsRepository.setHomeHiddenModules(hidden.map { it.id })
        }
    }

    fun resetHomeLayout() {
        viewModelScope.launch { settingsRepository.resetHomeLayout() }
    }

    fun toggleTodo(item: HomeTodoItem) {
        viewModelScope.launch {
            val completedAt = if (item.entity.completedAt == null) System.currentTimeMillis() else null
            todoRepository.setCompleted(item.entity.id, completedAt)
            if (completedAt == null) {
                todoReminderScheduler.schedule(item.entity.copy(completedAt = null))
            } else {
                todoReminderScheduler.cancel(item.entity.id)
            }
        }
    }

    fun toggleHabit(item: HomeHabitItem) {
        viewModelScope.launch {
            val todayEpoch = today.toEpochDay()
            if (item.completedToday) {
                habitRepository.clearRecord(item.habit.id, todayEpoch)
            } else {
                val next = if (item.dailyTarget > 1) {
                    (item.todayCount + 1).coerceAtMost(item.dailyTarget)
                } else {
                    1
                }
                habitRepository.checkIn(item.habit.id, todayEpoch, next)
            }
        }
    }

    private fun buildState(
        todos: List<TodoEntity>,
        habits: List<HomeHabitItem>,
        anniversaries: List<AnniversaryEntity>,
        ledger: HomeLedgerSummary,
        focus: HomeFocusSummary,
        recentExcerpt: HomeExcerptSummary?,
    ): HomeUiState {
        val todoCounts = HomeAggregator.todayTodoCounts(todos, today)
        val snapshot = HomeSnapshot(
            todos = HomeAggregator.todayTodos(todos, today, System.currentTimeMillis()),
            habits = habits,
            anniversary = HomeAggregator.nearestAnniversary(anniversaries, today),
            ledger = ledger,
            focus = focus,
            todoDone = todoCounts.done,
            todoTotal = todoCounts.total,
            recentExcerpt = recentExcerpt,
        )
        return HomeUiState(
            loading = false,
            today = today,
            lunarText = LunarCalendar.solarToLunar(today)?.text,
            greeting = HomeGreeting.forHour(LocalTime.now().hour),
            snapshot = snapshot,
        )
    }
}
