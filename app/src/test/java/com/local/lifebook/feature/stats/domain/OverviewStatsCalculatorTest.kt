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
import com.local.lifebook.core.model.AnniversaryDirection
import com.local.lifebook.core.model.BookStatus
import com.local.lifebook.core.model.FocusMode
import com.local.lifebook.core.model.RepeatType
import com.local.lifebook.core.model.TransactionKind
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 全局统计：各模块指标口径与空数据兜底。 */
class OverviewStatsCalculatorTest {

    private val today = LocalDate.of(2026, 6, 10)

    private fun at(day: LocalDate, hour: Int): Long =
        day.atTime(hour, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun transaction(
        id: Long,
        kind: TransactionKind,
        amount: Long,
        categoryId: Long?,
    ) = TransactionEntity(
        id = id,
        ledgerId = 1L,
        accountId = 1L,
        categoryId = categoryId,
        kind = kind,
        amount = amount,
        occurredAt = at(today, 9),
    )

    private fun focus(seconds: Int) = FocusSessionEntity(
        startedAt = at(today, 9),
        plannedMinutes = 25,
        actualSeconds = seconds,
        mode = FocusMode.FOCUS,
        completed = true,
    )

    @Test
    fun aggregatesEveryModule() {
        val input = StatsInput(
            monthTransactions = listOf(
                transaction(1L, TransactionKind.EXPENSE, 1200L, 1L),
                transaction(2L, TransactionKind.EXPENSE, 800L, 1L),
                transaction(3L, TransactionKind.INCOME, 5000L, null),
            ),
            categories = listOf(CategoryEntity(id = 1L, name = "餐饮", kind = TransactionKind.EXPENSE)),
            habits = listOf(
                HabitEntity(
                    id = 1L,
                    name = "喝水",
                    targetCount = 1,
                    startDate = today.minusDays(10).toEpochDay(),
                ),
            ),
            habitRecords = listOf(
                HabitRecordEntity(habitId = 1L, date = today.toEpochDay(), count = 1),
                HabitRecordEntity(habitId = 1L, date = today.minusDays(1).toEpochDay(), count = 1),
            ),
            todayFocusSessions = listOf(focus(1500)),
            weekFocusSessions = listOf(focus(1500), focus(600)),
            todos = listOf(
                TodoEntity(id = 1L, listId = 1L, title = "今天", dueAt = at(today, 10)),
                TodoEntity(id = 2L, listId = 1L, title = "逾期", dueAt = at(today.minusDays(1), 9)),
                TodoEntity(id = 3L, listId = 1L, title = "无期限"),
                TodoEntity(id = 4L, listId = 1L, title = "已完成", completedAt = at(today, 8)),
                TodoEntity(id = 5L, listId = 1L, title = "子任务", dueAt = at(today, 10), parentId = 1L),
            ),
            schedules = listOf(
                ScheduleEntity(id = 1L, title = "近期", startAt = at(today, 10)),
                ScheduleEntity(id = 2L, title = "远处", startAt = at(today.plusDays(10), 10)),
            ),
            books = listOf(
                BookEntity(id = 1L, title = "在读", status = BookStatus.READING),
                BookEntity(id = 2L, title = "读完", status = BookStatus.FINISHED),
            ),
            excerpts = listOf(
                ExcerptEntity(id = 1L, bookId = 1L, content = "一", createdAt = 1, updatedAt = 1),
                ExcerptEntity(id = 2L, bookId = 1L, content = "二", createdAt = 2, updatedAt = 2),
                ExcerptEntity(id = 3L, bookId = 1L, content = "三", createdAt = 3, updatedAt = 3),
            ),
            diaries = listOf(
                DiaryEntity(id = 1L, date = today.toEpochDay(), title = "本月"),
                DiaryEntity(
                    id = 2L,
                    date = today.minusMonths(1).withDayOfMonth(15).toEpochDay(),
                    title = "上月",
                ),
            ),
            anniversaries = listOf(
                AnniversaryEntity(
                    id = 1L,
                    title = "生日",
                    targetDate = today.plusDays(5).toEpochDay(),
                    repeatType = RepeatType.YEARLY,
                    direction = AnniversaryDirection.COUNTDOWN,
                ),
            ),
        )

        val stats = OverviewStatsCalculator.build(input, today, at(today, 8))

        assertEquals(2000L, stats.monthExpense)
        assertEquals(5000L, stats.monthIncome)
        assertEquals("餐饮", stats.topExpenseCategories.single().name)
        assertEquals(2000L, stats.topExpenseCategories.single().amount)

        assertEquals(1, stats.habitActiveCount)
        assertEquals(1, stats.habitScheduledToday)
        assertEquals(1, stats.habitDoneToday)
        assertEquals(2, stats.habitWeekCheckIns)

        assertEquals(25, stats.focusTodayMinutes)
        assertEquals(35, stats.focusWeekMinutes)
        assertEquals(2, stats.focusWeekPomodoros)

        assertEquals(3, stats.todoOpen)
        assertEquals(1, stats.todoDueToday)
        assertEquals(1, stats.todoOverdue)
        assertEquals(1, stats.scheduleNextWeek)

        assertEquals(2, stats.bookCount)
        assertEquals(1, stats.bookFinishedCount)
        assertEquals(3, stats.excerptCount)

        assertEquals(2, stats.diaryCount)
        assertEquals(1, stats.diaryThisMonth)

        assertEquals(1, stats.anniversaryCount)
        assertEquals("生日", stats.nearestAnniversaryTitle)
        assertEquals(5L, stats.nearestAnniversaryDays)
    }

    @Test
    fun emptyInputProducesZeroedStats() {
        val stats = OverviewStatsCalculator.build(StatsInput(), today, at(today, 8))

        assertEquals(0L, stats.monthExpense)
        assertEquals(0L, stats.monthIncome)
        assertEquals(0, stats.todoOpen)
        assertEquals(0, stats.diaryCount)
        assertNull(stats.nearestAnniversaryTitle)
    }
}
