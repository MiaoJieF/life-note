package com.local.lifebook.feature.me.domain

import com.local.lifebook.core.database.entity.AnniversaryEntity
import com.local.lifebook.core.database.entity.DiaryEntity
import com.local.lifebook.core.database.entity.FocusSessionEntity
import com.local.lifebook.core.database.entity.ScheduleEntity
import com.local.lifebook.core.database.entity.TodoEntity
import com.local.lifebook.core.database.entity.WeightRecordEntity
import com.local.lifebook.core.model.AnniversaryDirection
import com.local.lifebook.core.model.FocusMode
import com.local.lifebook.core.model.RepeatType
import com.local.lifebook.feature.weight.domain.WeightUnit
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 我的页状态摘要：待办、日程、纪念日、日记连续天数、体重、专注与本月记录数。 */
class MeAggregationTest {

    private val today = LocalDate.of(2026, 6, 10)

    private fun at(day: LocalDate, hour: Int): Long =
        day.atTime(hour, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Test
    fun todoPending_countsOnlyTopLevelUnfinished() {
        val todos = listOf(
            TodoEntity(id = 1, listId = 1, title = "待办一"),
            TodoEntity(id = 2, listId = 1, title = "待办二"),
            TodoEntity(id = 3, listId = 1, title = "已完成", completedAt = 100L),
            TodoEntity(id = 4, listId = 1, title = "子任务", parentId = 1),
        )

        assertEquals(2, MeAggregator.todoPending(todos))
        assertEquals("2 项待处理", MeAggregator.todoText(2))
        assertEquals("待办已清空", MeAggregator.todoText(0))
    }

    @Test
    fun scheduleToday_countsOccurrencesOverlappingToday() {
        val schedules = listOf(
            ScheduleEntity(id = 1, title = "今天上午", startAt = at(today, 9)),
            ScheduleEntity(id = 2, title = "今天全天", startAt = at(today, 0), allDay = true),
            ScheduleEntity(id = 3, title = "明天", startAt = at(today.plusDays(1), 9)),
            ScheduleEntity(id = 4, title = "昨天", startAt = at(today.minusDays(1), 9)),
        )

        assertEquals(2, MeAggregator.scheduleToday(schedules, today))
        assertEquals("今天 2 个安排", MeAggregator.scheduleText(2))
        assertEquals("今天没有安排", MeAggregator.scheduleText(0))
    }

    @Test
    fun anniversaryText_formatsCountdownAndToday() {
        val future = AnniversaryEntity(
            id = 1,
            title = "妈妈生日",
            targetDate = today.plusDays(3).toEpochDay(),
            repeatType = RepeatType.YEARLY,
            direction = AnniversaryDirection.COUNTDOWN,
        )
        val todayItem = AnniversaryEntity(
            id = 2,
            title = "今天纪念",
            targetDate = today.toEpochDay(),
            repeatType = RepeatType.YEARLY,
            direction = AnniversaryDirection.COUNTDOWN,
        )

        assertEquals("3 天后 · 妈妈生日", MeAggregator.anniversaryText(listOf(future), today))
        assertEquals("就是今天 · 今天纪念", MeAggregator.anniversaryText(listOf(todayItem), today))
        assertEquals("还没有纪念日", MeAggregator.anniversaryText(emptyList(), today))
    }

    @Test
    fun diaryStreak_countsFromTodayOrYesterday() {
        val diaries = listOf(
            DiaryEntity(id = 1, date = today.toEpochDay()),
            DiaryEntity(id = 2, date = today.minusDays(1).toEpochDay()),
            DiaryEntity(id = 3, date = today.minusDays(2).toEpochDay()),
        )

        assertEquals(3, MeAggregator.diaryStreak(diaries, today))
        assertEquals("已连续记录 3 天", MeAggregator.diaryText(diaries, today))

        val withoutToday = diaries.filter { it.date != today.toEpochDay() }
        assertEquals(2, MeAggregator.diaryStreak(withoutToday, today))
        assertEquals("已连续记录 2 天", MeAggregator.diaryText(withoutToday, today))
    }

    @Test
    fun diaryText_handlesEmptyAndBrokenStreak() {
        assertEquals("还没有日记", MeAggregator.diaryText(emptyList(), today))

        val old = listOf(DiaryEntity(id = 1, date = today.minusDays(5).toEpochDay()))
        assertEquals(0, MeAggregator.diaryStreak(old, today))
        assertEquals("今天还没有记录", MeAggregator.diaryText(old, today))
    }

    @Test
    fun weightText_showsLatestAndDelta() {
        val records = listOf(
            WeightRecordEntity(id = 1, recordedAt = 100L, weightGram = 66_600),
            WeightRecordEntity(id = 2, recordedAt = 200L, weightGram = 66_400),
        )

        val text = MeAggregator.weightText(records, WeightUnit.KG)

        assertTrue(text.startsWith("66.4 kg"))
        assertTrue(text.contains("较上次"))
        assertEquals("还没有记录", MeAggregator.weightText(emptyList(), WeightUnit.KG))
    }

    @Test
    fun focusMinutesToday_countsOnlyCompletedFocus() {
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

        assertEquals(25, MeAggregator.focusMinutesToday(sessions))
        assertEquals("今日 25 分钟", MeAggregator.focusText(25))
        assertEquals("今日还没专注", MeAggregator.focusText(0))
    }

    @Test
    fun monthlyHelpers_boundariesAndCount() {
        val start = MeAggregator.monthStartMillis(today)
        val end = MeAggregator.monthEndExclusiveMillis(today)
        assertEquals(at(LocalDate.of(2026, 6, 1), 0), start)
        assertEquals(at(LocalDate.of(2026, 7, 1), 0), end)
        assertTrue(MeAggregator.isInMonth(at(LocalDate.of(2026, 6, 30), 23), today))
        assertTrue(!MeAggregator.isInMonth(at(LocalDate.of(2026, 5, 31), 23), today))

        assertEquals(15, MeAggregator.monthlyRecordCount(3, 4, 2, 5, 1))
    }
}