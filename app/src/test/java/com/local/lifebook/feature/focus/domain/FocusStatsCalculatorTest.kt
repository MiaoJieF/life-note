package com.local.lifebook.feature.focus.domain

import com.local.lifebook.core.database.entity.FocusSessionEntity
import com.local.lifebook.core.model.FocusMode
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

/** 专注统计验收：今日/本周/累计分钟、番茄数、连续天数与小时分布。 */
class FocusStatsCalculatorTest {

    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")
    private val today = LocalDate.of(2026, 1, 13) // 周二

    private fun session(
        dateTime: LocalDateTime,
        minutes: Int,
        mode: FocusMode = FocusMode.FOCUS,
        completed: Boolean = true,
    ) = FocusSessionEntity(
        startedAt = dateTime.atZone(zone).toInstant().toEpochMilli(),
        plannedMinutes = minutes,
        actualSeconds = minutes * 60,
        mode = mode,
        completed = completed,
    )

    @Test
    fun aggregatesTodayWeekAndTotal() {
        val stats = FocusStatsCalculator.calculate(
            sessions = listOf(
                session(LocalDateTime.of(2026, 1, 13, 9, 0), 25),
                session(LocalDateTime.of(2026, 1, 13, 9, 40), 25),
                session(LocalDateTime.of(2026, 1, 12, 10, 0), 45),
                session(LocalDateTime.of(2026, 1, 6, 10, 0), 30),
                session(LocalDateTime.of(2026, 1, 13, 12, 0), 5, mode = FocusMode.SHORT_BREAK),
                session(LocalDateTime.of(2026, 1, 13, 14, 0), 10, completed = false),
            ),
            today = today,
            zone = zone,
        )

        assertEquals(50, stats.todayMinutes)
        assertEquals(2, stats.todayPomodoros)
        assertEquals(95, stats.weekMinutes)
        assertEquals(3, stats.weekPomodoros)
        assertEquals(125, stats.totalMinutes)
        assertEquals(4, stats.totalPomodoros)
        assertEquals(2, stats.streakDays)
    }

    @Test
    fun hourlyDistribution_bucketsByStartHour() {
        val stats = FocusStatsCalculator.calculate(
            sessions = listOf(
                session(LocalDateTime.of(2026, 1, 13, 9, 0), 25),
                session(LocalDateTime.of(2026, 1, 13, 9, 40), 25),
                session(LocalDateTime.of(2026, 1, 13, 15, 0), 30),
            ),
            today = today,
            zone = zone,
        )

        assertEquals(50, stats.hourlyMinutes[9])
        assertEquals(30, stats.hourlyMinutes[15])
        assertEquals(0, stats.hourlyMinutes[10])
        assertEquals(24, stats.hourlyMinutes.size)
    }

    @Test
    fun streak_countsFromYesterdayWhenTodayHasNoFocus() {
        val stats = FocusStatsCalculator.calculate(
            sessions = listOf(
                session(LocalDateTime.of(2026, 1, 12, 9, 0), 25),
                session(LocalDateTime.of(2026, 1, 11, 9, 0), 25),
                session(LocalDateTime.of(2026, 1, 10, 9, 0), 25),
                session(LocalDateTime.of(2026, 1, 8, 9, 0), 25),
            ),
            today = today,
            zone = zone,
        )

        assertEquals(3, stats.streakDays)
    }

    @Test
    fun incompleteSessions_areExcluded() {
        val stats = FocusStatsCalculator.calculate(
            sessions = listOf(
                session(LocalDateTime.of(2026, 1, 13, 9, 0), 25, completed = false),
                session(LocalDateTime.of(2026, 1, 13, 10, 0), 5, mode = FocusMode.LONG_BREAK),
            ),
            today = today,
            zone = zone,
        )

        assertEquals(0, stats.todayMinutes)
        assertEquals(0, stats.todayPomodoros)
        assertEquals(0, stats.streakDays)
    }

    @Test
    fun emptySessions_produceZeros() {
        val stats = FocusStatsCalculator.calculate(emptyList(), today, zone)

        assertEquals(0, stats.todayMinutes)
        assertEquals(0, stats.weekMinutes)
        assertEquals(0, stats.totalMinutes)
        assertEquals(0, stats.streakDays)
        assertEquals(List(24) { 0 }, stats.hourlyMinutes)
    }
}
