package com.local.lifebook.feature.stats.domain

import com.local.lifebook.core.database.entity.AnniversaryEntity
import com.local.lifebook.core.database.entity.BookEntity
import com.local.lifebook.core.database.entity.CategoryEntity
import com.local.lifebook.core.database.entity.DiaryEntity
import com.local.lifebook.core.database.entity.ExcerptEntity
import com.local.lifebook.core.database.entity.FocusSessionEntity
import com.local.lifebook.core.database.entity.HabitEntity
import com.local.lifebook.core.database.entity.HabitRecordEntity
import com.local.lifebook.core.database.entity.ScheduleEntity
import com.local.lifebook.core.database.entity.TodoEntity
import com.local.lifebook.core.database.entity.TransactionEntity
import com.local.lifebook.core.model.BookStatus
import com.local.lifebook.core.model.TransactionKind
import com.local.lifebook.core.time.endExclusiveMillis
import com.local.lifebook.core.time.startOfDayMillis
import com.local.lifebook.feature.habit.domain.HabitSchedule
import com.local.lifebook.feature.home.domain.HomeAggregator
import java.time.LocalDate

data class CategoryShare(
    val name: String,
    val amount: Long,
)

/** 全局统计的一次性快照，所有字段均由本地数据实时计算。 */
data class OverviewStats(
    val monthExpense: Long = 0,
    val monthIncome: Long = 0,
    val topExpenseCategories: List<CategoryShare> = emptyList(),
    val habitActiveCount: Int = 0,
    val habitScheduledToday: Int = 0,
    val habitDoneToday: Int = 0,
    val habitWeekCheckIns: Int = 0,
    val focusTodayMinutes: Int = 0,
    val focusWeekMinutes: Int = 0,
    val focusWeekPomodoros: Int = 0,
    val todoOpen: Int = 0,
    val todoDueToday: Int = 0,
    val todoOverdue: Int = 0,
    val scheduleNextWeek: Int = 0,
    val bookCount: Int = 0,
    val bookFinishedCount: Int = 0,
    val excerptCount: Int = 0,
    val diaryCount: Int = 0,
    val diaryThisMonth: Int = 0,
    val anniversaryCount: Int = 0,
    val nearestAnniversaryTitle: String? = null,
    val nearestAnniversaryDays: Long? = null,
    val nearestAnniversaryCountUp: Boolean = false,
)

/** 统计计算所需的原始数据。时间范围由 ViewModel 在查询时限定。 */
data class StatsInput(
    val monthTransactions: List<TransactionEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val habits: List<HabitEntity> = emptyList(),
    /** 近 7 天打卡记录（含今天） */
    val habitRecords: List<HabitRecordEntity> = emptyList(),
    val todayFocusSessions: List<FocusSessionEntity> = emptyList(),
    val weekFocusSessions: List<FocusSessionEntity> = emptyList(),
    val todos: List<TodoEntity> = emptyList(),
    val schedules: List<ScheduleEntity> = emptyList(),
    val books: List<BookEntity> = emptyList(),
    val excerpts: List<ExcerptEntity> = emptyList(),
    val diaries: List<DiaryEntity> = emptyList(),
    val anniversaries: List<AnniversaryEntity> = emptyList(),
)

object OverviewStatsCalculator {

    fun build(input: StatsInput, today: LocalDate, now: Long): OverviewStats {
        val monthStart = today.withDayOfMonth(1).startOfDayMillis()
        val monthEnd = today.plusMonths(1).withDayOfMonth(1).startOfDayMillis()
        val todayStart = today.startOfDayMillis()
        val todayEnd = today.endExclusiveMillis()
        val nextWeekEnd = today.plusDays(7).endExclusiveMillis()

        val categoryNames = input.categories.associate { it.id to it.name }
        val expenses = input.monthTransactions.filter {
            it.kind == TransactionKind.EXPENSE && it.occurredAt in monthStart until monthEnd
        }
        val topCategories = expenses
            .groupBy { it.categoryId }
            .map { (categoryId, list) ->
                CategoryShare(
                    name = categoryId?.let { categoryNames[it] } ?: "未分类",
                    amount = list.sumOf { it.amount },
                )
            }
            .sortedByDescending { it.amount }
            .take(3)

        val scheduledHabits = input.habits.filter { HabitSchedule.isScheduled(it, today) }
        val todayEpoch = today.toEpochDay()
        val doneToday = scheduledHabits.count { habit ->
            val count = input.habitRecords
                .firstOrNull { it.habitId == habit.id && it.date == todayEpoch }
                ?.count ?: 0
            count >= HabitSchedule.dailyTarget(habit)
        }
        val weekCheckIns = input.habitRecords.count { it.count > 0 }

        val todayFocus = HomeAggregator.focusSummary(input.todayFocusSessions)
        val weekFocus = HomeAggregator.focusSummary(input.weekFocusSessions)

        val openTodos = input.todos.filter { it.parentId == null && it.completedAt == null }
        val dueToday = openTodos.count { (it.dueAt ?: Long.MIN_VALUE) in todayStart until todayEnd }
        val overdue = openTodos.count { (it.dueAt ?: Long.MAX_VALUE) < todayStart }

        val scheduleNextWeek = input.schedules.count { it.startAt in now until nextWeekEnd }

        val monthFirstEpoch = today.withDayOfMonth(1).toEpochDay()
        val nextMonthFirstEpoch = today.plusMonths(1).withDayOfMonth(1).toEpochDay()
        val nearest = HomeAggregator.nearestAnniversary(input.anniversaries, today)

        return OverviewStats(
            monthExpense = expenses.sumOf { it.amount },
            monthIncome = input.monthTransactions
                .filter { it.kind == TransactionKind.INCOME && it.occurredAt in monthStart until monthEnd }
                .sumOf { it.amount },
            topExpenseCategories = topCategories,
            habitActiveCount = input.habits.size,
            habitScheduledToday = scheduledHabits.size,
            habitDoneToday = doneToday,
            habitWeekCheckIns = weekCheckIns,
            focusTodayMinutes = todayFocus.minutes,
            focusWeekMinutes = weekFocus.minutes,
            focusWeekPomodoros = weekFocus.pomodoros,
            todoOpen = openTodos.size,
            todoDueToday = dueToday,
            todoOverdue = overdue,
            scheduleNextWeek = scheduleNextWeek,
            bookCount = input.books.size,
            bookFinishedCount = input.books.count { it.status == BookStatus.FINISHED },
            excerptCount = input.excerpts.size,
            diaryCount = input.diaries.size,
            diaryThisMonth = input.diaries.count { it.date in monthFirstEpoch until nextMonthFirstEpoch },
            anniversaryCount = input.anniversaries.size,
            nearestAnniversaryTitle = nearest?.entity?.title,
            nearestAnniversaryDays = nearest?.days,
            nearestAnniversaryCountUp = nearest?.countUp ?: false,
        )
    }
}
