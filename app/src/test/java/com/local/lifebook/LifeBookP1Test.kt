package com.local.lifebook

import com.local.lifebook.core.database.entity.HabitEntity
import com.local.lifebook.core.database.entity.HabitRecordEntity
import com.local.lifebook.feature.habit.HabitDayState
import com.local.lifebook.feature.habit.domain.HabitRhythm
import com.local.lifebook.feature.reading.component.excerptRelativeTime
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class LifeBookP1Test {

    private val friday = LocalDate.of(2026, 12, 25)

    private fun habit(id: Long, target: Int = 1) = HabitEntity(
        id = id,
        name = "习惯$id",
        targetCount = target,
        startDate = friday.minusDays(30).toEpochDay(),
    )

    @Test
    fun habitRhythm_marksWeekStatesAndCountsCompletedHabits() {
        val habits = listOf(habit(1), habit(2, target = 2))
        val records = listOf(
            HabitRecordEntity(habitId = 1, date = LocalDate.of(2026, 12, 21).toEpochDay(), count = 1),
            HabitRecordEntity(habitId = 2, date = LocalDate.of(2026, 12, 21).toEpochDay(), count = 1),
            HabitRecordEntity(habitId = 1, date = LocalDate.of(2026, 12, 24).toEpochDay(), count = 1),
            HabitRecordEntity(habitId = 1, date = friday.toEpochDay(), count = 1),
            HabitRecordEntity(habitId = 2, date = friday.toEpochDay(), count = 1),
        )

        val summary = HabitRhythm.summarize(habits, records, friday)

        assertEquals(7, summary.days.size)
        assertEquals(LocalDate.of(2026, 12, 21), summary.days.first().date)
        assertEquals(
            listOf(
                HabitDayState.PARTIAL,
                HabitDayState.MISSED,
                HabitDayState.MISSED,
                HabitDayState.PARTIAL,
                HabitDayState.TODAY,
                HabitDayState.FUTURE,
                HabitDayState.FUTURE,
            ),
            summary.days.map { it.state },
        )
        assertEquals(3, summary.weekCheckins)
    }

    @Test
    fun habitRhythm_todayIsDoneWhenAllScheduledHabitsCompleted() {
        val habits = listOf(habit(1), habit(2))
        val records = listOf(
            HabitRecordEntity(habitId = 1, date = friday.toEpochDay(), count = 1),
            HabitRecordEntity(habitId = 2, date = friday.toEpochDay(), count = 1),
        )
        val summary = HabitRhythm.summarize(habits, records, friday)
        assertEquals(HabitDayState.DONE, summary.days[4].state)
        assertEquals(2, summary.weekCheckins)
    }

    @Test
    fun habitRhythm_dayWithoutScheduledHabitsIsRest() {
        val habits = listOf(habit(1))
        val summary = HabitRhythm.summarize(habits, emptyList(), friday)
        // 没有任何记录且今天未完成 -> TODAY；周内过去全是 MISSED
        assertEquals(HabitDayState.MISSED, summary.days[0].state)
        assertEquals(HabitDayState.TODAY, summary.days[4].state)
        assertEquals(0, summary.weekCheckins)
    }

    @Test
    fun excerptRelativeTime_formatsRecentAndOlderMoments() {
        val now = Instant.parse("2026-12-25T10:00:00Z").toEpochMilli()
        assertEquals("刚刚", excerptRelativeTime(now - 30_000, now))
        assertEquals("5 分钟前", excerptRelativeTime(now - 5 * 60_000, now))
        assertEquals("3 小时前", excerptRelativeTime(now - 3 * 3_600_000, now))
        assertEquals("2 天前", excerptRelativeTime(now - 2 * 86_400_000, now))

        val oldMillis = now - 10 * 86_400_000
        val oldDate = Instant.ofEpochMilli(oldMillis).atZone(ZoneId.systemDefault()).toLocalDate()
        assertEquals(
            "${oldDate.monthValue}月${oldDate.dayOfMonth}日",
            excerptRelativeTime(oldMillis, now),
        )
    }
}