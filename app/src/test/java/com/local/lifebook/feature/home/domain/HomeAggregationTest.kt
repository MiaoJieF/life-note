package com.local.lifebook.feature.home.domain

import com.local.lifebook.core.database.entity.AnniversaryEntity
import com.local.lifebook.core.database.entity.BookEntity
import com.local.lifebook.core.database.entity.ExcerptEntity
import com.local.lifebook.core.database.entity.FocusSessionEntity
import com.local.lifebook.core.database.entity.HabitEntity
import com.local.lifebook.core.database.entity.HabitRecordEntity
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 首页聚合：待办筛选、纪念日选择、收支/专注/读书汇总与问候语边界。 */
class HomeAggregationTest {

    private val today = LocalDate.of(2026, 6, 10)

    private fun at(day: LocalDate, hour: Int): Long =
        day.atTime(hour, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun todo(
        id: Long,
        title: String,
        dueAt: Long? = null,
        completedAt: Long? = null,
        parentId: Long? = null,
    ) = TodoEntity(
        id = id,
        listId = 1L,
        title = title,
        dueAt = dueAt,
        completedAt = completedAt,
        parentId = parentId,
    )

    private fun anniversary(
        id: Long,
        target: LocalDate,
        direction: AnniversaryDirection = AnniversaryDirection.COUNTDOWN,
        repeat: RepeatType = RepeatType.YEARLY,
        pinned: Boolean = false,
    ) = AnniversaryEntity(
        id = id,
        title = "纪念日$id",
        targetDate = target.toEpochDay(),
        repeatType = repeat,
        direction = direction,
        pinned = pinned,
    )

    private fun transaction(kind: TransactionKind, amount: Long, occurredAt: Long) =
        TransactionEntity(
            ledgerId = 1L,
            accountId = 1L,
            kind = kind,
            amount = amount,
            occurredAt = occurredAt,
        )

    @Test
    fun greeting_switchesByHour() {
        assertEquals("夜深了", HomeGreeting.forHour(4))
        assertEquals("早上好", HomeGreeting.forHour(5))
        assertEquals("上午好", HomeGreeting.forHour(9))
        assertEquals("中午好", HomeGreeting.forHour(12))
        assertEquals("下午好", HomeGreeting.forHour(14))
        assertEquals("晚上好", HomeGreeting.forHour(18))
        assertEquals("夜深了", HomeGreeting.forHour(23))
    }

    @Test
    fun todayTodos_keepsUnfinishedDueTodayOrOverdueAndLimits() {
        val now = at(today, 12)
        val todos = listOf(
            todo(1, "明天", dueAt = at(today.plusDays(1), 9)),
            todo(2, "已完成", dueAt = at(today, 9), completedAt = now),
            todo(3, "子任务", dueAt = at(today, 9), parentId = 9),
            todo(4, "无截止"),
            todo(5, "今天下午", dueAt = at(today, 18)),
            todo(6, "逾期", dueAt = at(today.minusDays(1), 9)),
            todo(7, "今天早上", dueAt = at(today, 8)),
        )

        val result = HomeAggregator.todayTodos(todos, today, now, limit = 3)

        assertEquals(listOf(6L, 7L, 5L), result.map { it.entity.id })
        assertTrue(result.first().overdue)
        assertFalse(result.last().overdue)
    }

    @Test
    fun todayHabits_marksCompletionAndStreak() {
        val habit = HabitEntity(
            id = 1L,
            name = "喝水",
            targetCount = 2,
            startDate = today.minusDays(3).toEpochDay(),
        )
        val records = listOf(
            HabitRecordEntity(habitId = 1L, date = today.minusDays(1).toEpochDay(), count = 2),
            HabitRecordEntity(habitId = 1L, date = today.toEpochDay(), count = 2),
        )

        val item = HomeAggregator.todayHabits(listOf(habit), records, today).single()

        assertEquals(2, item.todayCount)
        assertEquals(2, item.dailyTarget)
        assertTrue(item.completedToday)
        assertEquals(2, item.currentStreak)
    }

    @Test
    fun nearestAnniversary_prefersUpcomingCountdown() {
        val list = listOf(
            anniversary(1, LocalDate.of(2026, 6, 20)),
            anniversary(2, LocalDate.of(2026, 6, 12)),
            anniversary(3, LocalDate.of(2000, 1, 1), direction = AnniversaryDirection.COUNT_UP),
        )

        val item = HomeAggregator.nearestAnniversary(list, today)!!

        assertEquals(2L, item.entity.id)
        assertEquals(2L, item.days)
        assertFalse(item.countUp)
    }

    @Test
    fun nearestAnniversary_pinnedWinsWhenDaysEqual() {
        val list = listOf(
            anniversary(1, today.plusDays(3), pinned = true),
            anniversary(2, today.plusDays(3)),
        )

        assertEquals(1L, HomeAggregator.nearestAnniversary(list, today)!!.entity.id)
    }

    @Test
    fun nearestAnniversary_emptyOrOnlyCountUp() {
        assertNull(HomeAggregator.nearestAnniversary(emptyList(), today))

        val countUp = HomeAggregator.nearestAnniversary(
            listOf(
                anniversary(1, today.minusDays(100), direction = AnniversaryDirection.COUNT_UP),
                anniversary(2, today.minusDays(10), direction = AnniversaryDirection.COUNT_UP),
            ),
            today,
        )!!
        assertEquals(2L, countUp.entity.id)
        assertTrue(countUp.countUp)
        assertEquals(10L, countUp.days)
    }

    @Test
    fun ledgerSummary_sumsTodayAndBuildsSevenDaySeries() {
        val transactions = listOf(
            transaction(TransactionKind.EXPENSE, 1200, at(today, 9)),
            transaction(TransactionKind.EXPENSE, 800, at(today.minusDays(1), 9)),
            transaction(TransactionKind.INCOME, 5000, at(today, 10)),
            transaction(TransactionKind.EXPENSE, 999, at(today.minusDays(10), 9)),
        )

        val summary = HomeAggregator.ledgerSummary(transactions, today)

        assertEquals(1200L, summary.expenseToday)
        assertEquals(5000L, summary.incomeToday)
        assertEquals(7, summary.days.size)
        assertEquals(today.minusDays(6), summary.days.first().date)
        assertEquals(today, summary.days.last().date)
        assertEquals(1200L, summary.days.last().expense)
        assertEquals(800L, summary.days.first { it.date == today.minusDays(1) }.expense)
        assertTrue(summary.hasTodayRecord)
    }

    @Test
    fun ledgerSummary_alsoSumsCurrentMonthAndSkipsOtherMonths() {
        val transactions = listOf(
            transaction(TransactionKind.EXPENSE, 1200, at(today, 9)),
            transaction(TransactionKind.INCOME, 5000, at(today, 10)),
            transaction(TransactionKind.EXPENSE, 800, at(today.minusDays(9), 9)),
            transaction(TransactionKind.EXPENSE, 999, at(today.minusDays(10), 9)), // 5 月 31 日
        )

        val summary = HomeAggregator.ledgerSummary(transactions, today)

        assertEquals(2000L, summary.monthExpense)
        assertEquals(5000L, summary.monthIncome)
        assertEquals(3000L, summary.monthBalance)
        assertTrue(summary.hasMonthRecord)
    }

    @Test
    fun todayTodoCounts_countsDoneTodayAndRemaining() {
        val now = at(today, 12)
        val todos = listOf(
            todo(1, "今天已完成", dueAt = at(today, 9), completedAt = now),
            todo(2, "今天未完成", dueAt = at(today, 18)),
            todo(3, "已逾期", dueAt = at(today.minusDays(1), 9)),
            todo(4, "昨天已完成", dueAt = at(today, 8), completedAt = at(today.minusDays(1), 20)),
            todo(5, "明天到期", dueAt = at(today.plusDays(1), 9)),
            todo(6, "子任务", dueAt = at(today, 9), parentId = 1),
        )

        val counts = HomeAggregator.todayTodoCounts(todos, today)

        assertEquals(1, counts.done)
        assertEquals(3, counts.total)
        assertEquals(2, counts.remaining)
    }

    @Test
    fun recentExcerpt_picksNewestAcrossAnyBookStatus() {
        val books = listOf(
            BookEntity(id = 1L, title = "想读的书", status = BookStatus.WANT_TO_READ),
            BookEntity(id = 2L, title = "在读的书", status = BookStatus.READING),
        )
        val excerpts = listOf(
            ExcerptEntity(id = 1L, bookId = 2L, content = "旧", createdAt = 100L, updatedAt = 100L),
            ExcerptEntity(id = 2L, bookId = 1L, content = "新", createdAt = 300L, updatedAt = 300L),
        )

        val recent = HomeAggregator.recentExcerpt(books, excerpts)!!

        assertEquals("新", recent.excerpt.content)
        assertEquals("想读的书", recent.bookTitle)
    }

    @Test
    fun recentExcerpt_nullWhenNoExcerptAndFallsBackToUncategorized() {
        assertNull(HomeAggregator.recentExcerpt(emptyList(), emptyList()))

        val recent = HomeAggregator.recentExcerpt(
            emptyList(),
            listOf(ExcerptEntity(id = 1L, bookId = 99L, content = "一句", createdAt = 1L, updatedAt = 1L)),
        )!!
        assertEquals("未分类", recent.bookTitle)
    }

    @Test
    fun focusSummary_countsOnlyCompletedFocusSessions() {
        val sessions = listOf(
            FocusSessionEntity(
                startedAt = at(today, 9),
                plannedMinutes = 25,
                actualSeconds = 1500,
                mode = FocusMode.FOCUS,
                completed = true,
            ),
            FocusSessionEntity(
                startedAt = at(today, 10),
                plannedMinutes = 25,
                actualSeconds = 600,
                mode = FocusMode.FOCUS,
                completed = false,
            ),
            FocusSessionEntity(
                startedAt = at(today, 11),
                plannedMinutes = 5,
                actualSeconds = 300,
                mode = FocusMode.SHORT_BREAK,
                completed = true,
            ),
        )

        val summary = HomeAggregator.focusSummary(sessions)

        assertEquals(25, summary.minutes)
        assertEquals(1, summary.pomodoros)
    }

    @Test
    fun readingSummary_picksLatestReadingBookAndExcerpt() {
        val books = listOf(
            BookEntity(id = 1L, title = "已读完", status = BookStatus.FINISHED),
            BookEntity(id = 2L, title = "在读一", status = BookStatus.READING),
            BookEntity(id = 3L, title = "在读二", status = BookStatus.READING),
        )
        val excerpts = listOf(
            ExcerptEntity(id = 1L, bookId = 2L, content = "旧摘录", createdAt = 100L, updatedAt = 100L),
            ExcerptEntity(id = 2L, bookId = 2L, content = "新摘录", createdAt = 300L, updatedAt = 300L),
            ExcerptEntity(id = 3L, bookId = 3L, content = "其他书", createdAt = 500L, updatedAt = 500L),
        )

        val summary = HomeAggregator.readingSummary(books, excerpts)!!

        assertEquals(3L, summary.book.id)
        assertEquals("其他书", summary.latestExcerpt?.content)
    }

    @Test
    fun readingSummary_nullWhenNoReadingBook() {
        val books = listOf(BookEntity(id = 1L, title = "想读", status = BookStatus.WANT_TO_READ))
        assertNull(HomeAggregator.readingSummary(books, emptyList()))
    }

    @Test
    fun emptySnapshot_onlyWhenEveryCardHasNoData() {
        assertTrue(HomeSnapshot().isEmpty)

        val withTodo = HomeSnapshot(
            todos = listOf(HomeTodoItem(todo(1, "任务", dueAt = at(today, 9)), overdue = false)),
        )
        assertFalse(withTodo.isEmpty)

        val withFocus = HomeSnapshot(focus = HomeFocusSummary(minutes = 25, pomodoros = 1))
        assertFalse(withFocus.isEmpty)
    }
}
