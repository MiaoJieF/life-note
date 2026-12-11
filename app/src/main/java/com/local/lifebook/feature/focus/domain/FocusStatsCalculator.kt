package com.local.lifebook.feature.focus.domain

import com.local.lifebook.core.database.entity.FocusSessionEntity
import com.local.lifebook.core.model.FocusMode
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

data class FocusStats(
    val todayMinutes: Int = 0,
    val todayPomodoros: Int = 0,
    val weekMinutes: Int = 0,
    val weekPomodoros: Int = 0,
    val totalMinutes: Int = 0,
    val totalPomodoros: Int = 0,
    val streakDays: Int = 0,
    val hourlyMinutes: List<Int> = List(24) { 0 },
)

/** 专注统计：只统计已完成、时长大于 0 的专注会话，休息不计入专注数据。 */
object FocusStatsCalculator {

    fun calculate(
        sessions: List<FocusSessionEntity>,
        today: LocalDate,
        zone: ZoneId = ZoneId.systemDefault(),
    ): FocusStats {
        val focusSessions = sessions
            .filter { it.mode == FocusMode.FOCUS && it.completed && it.actualSeconds > 0 }
            .map { it to Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() }

        val todaySessions = focusSessions.filter { it.second == today }
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val weekEnd = weekStart.plusDays(6)
        val weekSessions = focusSessions.filter {
            !it.second.isBefore(weekStart) && !it.second.isAfter(weekEnd)
        }
        val daysWithFocus = focusSessions.map { it.second }.toSet()

        val hourly = IntArray(24)
        todaySessions.forEach { (session, _) ->
            val hour = Instant.ofEpochMilli(session.startedAt).atZone(zone).hour
            hourly[hour] += session.actualSeconds / 60
        }

        var streak = 0
        var cursor = if (today in daysWithFocus) today else today.minusDays(1)
        while (cursor in daysWithFocus) {
            streak++
            cursor = cursor.minusDays(1)
        }

        return FocusStats(
            todayMinutes = todaySessions.sumOf { it.first.actualSeconds } / 60,
            todayPomodoros = todaySessions.size,
            weekMinutes = weekSessions.sumOf { it.first.actualSeconds } / 60,
            weekPomodoros = weekSessions.size,
            totalMinutes = focusSessions.sumOf { it.first.actualSeconds } / 60,
            totalPomodoros = focusSessions.size,
            streakDays = streak,
            hourlyMinutes = hourly.toList(),
        )
    }
}
