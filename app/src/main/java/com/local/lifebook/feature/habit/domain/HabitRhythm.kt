package com.local.lifebook.feature.habit.domain

import com.local.lifebook.core.database.entity.HabitEntity
import com.local.lifebook.core.database.entity.HabitRecordEntity
import com.local.lifebook.feature.habit.HabitDayState
import com.local.lifebook.feature.habit.HabitWeekDay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

data class HabitWeekSummary(
    val weekCheckins: Int,
    val days: List<HabitWeekDay>,
)

/** 习惯页「今日节奏卡」的一周节奏聚合：纯函数，便于单测。 */
object HabitRhythm {

    fun summarize(
        habits: List<HabitEntity>,
        records: List<HabitRecordEntity>,
        today: LocalDate,
    ): HabitWeekSummary {
        val byHabit = records.groupBy { it.habitId }
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        var weekCheckins = 0
        val days = (0L..6L).map { offset ->
            val date = weekStart.plusDays(offset)
            val epoch = date.toEpochDay()
            val scheduled = habits.filter { HabitSchedule.isScheduled(it, date) }
            val doneCount = scheduled.count { habit ->
                val record = byHabit[habit.id]?.firstOrNull { it.date == epoch }
                (record?.count ?: 0) >= HabitSchedule.dailyTarget(habit)
            }
            weekCheckins += doneCount
            val state = when {
                date.isAfter(today) -> HabitDayState.FUTURE
                scheduled.isEmpty() -> HabitDayState.REST
                doneCount == scheduled.size -> HabitDayState.DONE
                date == today -> HabitDayState.TODAY
                doneCount > 0 -> HabitDayState.PARTIAL
                else -> HabitDayState.MISSED
            }
            HabitWeekDay(date = date, state = state)
        }
        return HabitWeekSummary(weekCheckins = weekCheckins, days = days)
    }
}