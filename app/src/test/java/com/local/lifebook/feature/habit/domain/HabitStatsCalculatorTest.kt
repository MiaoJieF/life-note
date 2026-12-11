package com.local.lifebook.feature.habit.domain

import com.local.lifebook.core.database.entity.HabitEntity
import com.local.lifebook.core.database.entity.HabitRecordEntity
import com.local.lifebook.core.model.HabitFrequency
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 连续天数验收：跨月、当天未完成、断卡、补卡、指定周几、多次目标与本月完成率。 */
class HabitStatsCalculatorTest {

    private fun habit(
        frequency: HabitFrequency = HabitFrequency.DAILY,
        targetCount: Int = 1,
        start: LocalDate = LocalDate.of(2026, 1, 1),
        weekdaysMask: Int = 0,
    ) = HabitEntity(
        id = 1L,
        name = "测试习惯",
        frequency = frequency,
        targetCount = targetCount,
        startDate = start.toEpochDay(),
        weekdaysMask = weekdaysMask,
    )

    private fun records(
        vararg days: Pair<LocalDate, Int>,
        makeup: Set<LocalDate> = emptySet(),
    ): List<HabitRecordEntity> = days.map { (date, count) ->
        HabitRecordEntity(
            habitId = 1L,
            date = date.toEpochDay(),
            count = count,
            isMakeup = date in makeup,
        )
    }

    private fun d(month: Int, day: Int): LocalDate = LocalDate.of(2026, month, day)

    @Test
    fun dailyStreak_crossesMonthBoundary() {
        val stats = HabitStatsCalculator.calculate(
            habit = habit(),
            records = records(
                d(1, 30) to 1,
                d(1, 31) to 1,
                d(2, 1) to 1,
                d(2, 2) to 1,
                d(2, 3) to 1,
            ),
            today = d(2, 3),
        )

        assertEquals(5, stats.currentStreak)
        assertEquals(5, stats.longestStreak)
        assertEquals(5, stats.perfectStreak)
        assertEquals(3, stats.monthCompletedDays)
        assertEquals(3, stats.monthScheduledDays)
        assertEquals(1f, stats.monthCompletionRate)
    }

    @Test
    fun todayIncomplete_countsFromYesterday() {
        val stats = HabitStatsCalculator.calculate(
            habit = habit(),
            records = records(d(1, 8) to 1, d(1, 9) to 1),
            today = d(1, 10),
        )

        assertEquals(2, stats.currentStreak)
        assertEquals(2, stats.longestStreak)
    }

    @Test
    fun gap_breaksStreakButKeepsLongest() {
        val stats = HabitStatsCalculator.calculate(
            habit = habit(),
            records = records(
                d(1, 5) to 1,
                d(1, 6) to 1,
                d(1, 7) to 1,
                d(1, 9) to 1,
                d(1, 10) to 1,
            ),
            today = d(1, 10),
        )

        assertEquals(2, stats.currentStreak)
        assertEquals(3, stats.longestStreak)
    }

    @Test
    fun makeup_restoresStreakButBreaksPerfectStreak() {
        val stats = HabitStatsCalculator.calculate(
            habit = habit(),
            records = records(
                d(1, 8) to 1,
                d(1, 9) to 1,
                d(1, 10) to 1,
                makeup = setOf(d(1, 9)),
            ),
            today = d(1, 10),
        )

        assertEquals(3, stats.currentStreak)
        assertEquals(1, stats.perfectStreak)
        assertEquals(3, stats.longestStreak)
    }

    @Test
    fun specificWeekdays_skipRestDaysWithoutBreaking() {
        // 周一、周三、周五
        val mask = (1 shl 0) or (1 shl 2) or (1 shl 4)
        val stats = HabitStatsCalculator.calculate(
            habit = habit(
                frequency = HabitFrequency.SPECIFIC_WEEKDAYS,
                weekdaysMask = mask,
            ),
            records = records(d(1, 5) to 1, d(1, 7) to 1, d(1, 9) to 1),
            today = d(1, 10),
        )

        assertEquals(3, stats.currentStreak)
        assertEquals(3, stats.longestStreak)
        assertEquals(3, stats.perfectStreak)
        // 1 月 1 日到 10 日之间的周/三/五共 4 天，完成 3 天
        assertEquals(3, stats.monthCompletedDays)
        assertEquals(4, stats.monthScheduledDays)
    }

    @Test
    fun specificWeekdays_missingScheduledDayBreaksStreak() {
        val mask = (1 shl 0) or (1 shl 2) or (1 shl 4)
        val stats = HabitStatsCalculator.calculate(
            habit = habit(
                frequency = HabitFrequency.SPECIFIC_WEEKDAYS,
                weekdaysMask = mask,
            ),
            records = records(d(1, 5) to 1, d(1, 9) to 1),
            today = d(1, 9),
        )

        assertEquals(1, stats.currentStreak)
        assertEquals(1, stats.longestStreak)
    }

    @Test
    fun multiCount_requiresFullTarget() {
        val stats = HabitStatsCalculator.calculate(
            habit = habit(targetCount = 3),
            records = records(d(1, 9) to 3, d(1, 10) to 2),
            today = d(1, 10),
        )

        assertEquals(1, stats.currentStreak)
        // 1 月 1 日到 10 日每天都应打卡，只有 9 日达到 3 次目标
        assertEquals(1, stats.monthCompletedDays)
        assertEquals(10, stats.monthScheduledDays)
    }

    @Test
    fun beforeStartDate_isNotScheduled() {
        val stats = HabitStatsCalculator.calculate(
            habit = habit(start = d(1, 5)),
            records = records(d(1, 4) to 1, d(1, 5) to 1, d(1, 6) to 1),
            today = d(1, 6),
        )

        assertEquals(2, stats.currentStreak)
        assertEquals(2, stats.longestStreak)
        assertEquals(2, stats.monthScheduledDays)
    }

    @Test
    fun weeklyTimes_usesWeeklyQuotaLabelAndDailyTargetOne() {
        val weekly = habit(frequency = HabitFrequency.WEEKLY_TIMES, targetCount = 3)
        assertEquals(1, HabitSchedule.dailyTarget(weekly))
        assertEquals("每周 3 次", HabitSchedule.frequencyLabel(weekly))
        assertTrue(HabitSchedule.isScheduled(weekly, d(1, 1)))
    }

    @Test
    fun heatmap_levelsDistinguishPartialMakeupAndComplete() {
        val target3 = habit(targetCount = 3)
        val date = d(1, 10)
        val weeks = HabitHeatmap.monthWeeks(
            habit = target3,
            records = records(d(1, 10) to 1),
            month = YearMonth.of(2026, 1),
            today = d(1, 10),
        )
        val cell = weeks.flatten().first { it?.date == date }!!
        assertEquals(1, cell.level)

        val makeupWeeks = HabitHeatmap.monthWeeks(
            habit = target3,
            records = records(d(1, 10) to 3, makeup = setOf(date)),
            month = YearMonth.of(2026, 1),
            today = d(1, 10),
        )
        val makeupCell = makeupWeeks.flatten().first { it?.date == date }!!
        assertEquals(2, makeupCell.level)

        val completeWeeks = HabitHeatmap.monthWeeks(
            habit = target3,
            records = records(d(1, 10) to 3),
            month = YearMonth.of(2026, 1),
            today = d(1, 10),
        )
        val completeCell = completeWeeks.flatten().first { it?.date == date }!!
        assertEquals(3, completeCell.level)
    }
}
