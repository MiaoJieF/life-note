package com.local.lifebook.feature.habit.domain

import com.local.lifebook.core.database.entity.HabitEntity
import com.local.lifebook.core.model.HabitFrequency
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

/**
 * 习惯排期约定：
 * - DAILY：每天都是目标日，targetCount 为当天目标次数；
 * - SPECIFIC_WEEKDAYS：weekdaysMask 选中的星期为目标日，targetCount 为当天目标次数；
 * - WEEKLY_TIMES / MONTHLY_TIMES：任意一天都可打卡，targetCount 为本周/本月目标次数。
 */
object HabitSchedule {

    private val weekdayNames = arrayOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

    fun startDateOf(habit: HabitEntity): LocalDate = LocalDate.ofEpochDay(habit.startDate)

    fun isScheduled(habit: HabitEntity, date: LocalDate): Boolean {
        if (date.isBefore(startDateOf(habit))) return false
        return when (habit.frequency) {
            HabitFrequency.DAILY -> true
            HabitFrequency.WEEKLY_TIMES -> true
            HabitFrequency.MONTHLY_TIMES -> true

            HabitFrequency.SPECIFIC_WEEKDAYS -> {
                val mask = if (habit.weekdaysMask == 0) 0x7F else habit.weekdaysMask
                mask and weekdayBit(date) != 0
            }
        }
    }

    /** 当天完成所需次数。每周/每月 N 次的习惯按天计 1 次即可。 */
    fun dailyTarget(habit: HabitEntity): Int = when (habit.frequency) {
        HabitFrequency.WEEKLY_TIMES, HabitFrequency.MONTHLY_TIMES -> 1
        else -> habit.targetCount.coerceAtLeast(1)
    }

    /** 每周/每月 N 次习惯的当前周期区间，其余类型返回 null。 */
    fun periodRange(habit: HabitEntity, today: LocalDate): ClosedRange<LocalDate>? =
        when (habit.frequency) {
            HabitFrequency.WEEKLY_TIMES -> weekRange(today)
            HabitFrequency.MONTHLY_TIMES -> monthRange(today)
            else -> null
        }

    fun weekRange(today: LocalDate): ClosedRange<LocalDate> {
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return monday..monday.plusDays(6)
    }

    fun monthRange(today: LocalDate): ClosedRange<LocalDate> {
        val month = YearMonth.from(today)
        return month.atDay(1)..month.atEndOfMonth()
    }

    fun periodLabel(habit: HabitEntity): String? = when (habit.frequency) {
        HabitFrequency.WEEKLY_TIMES -> "本周"
        HabitFrequency.MONTHLY_TIMES -> "本月"
        else -> null
    }

    fun frequencyLabel(habit: HabitEntity): String = when (habit.frequency) {
        HabitFrequency.DAILY -> "每天"
        HabitFrequency.WEEKLY_TIMES -> "每周 ${habit.targetCount.coerceAtLeast(1)} 次"
        HabitFrequency.MONTHLY_TIMES -> "每月 ${habit.targetCount.coerceAtLeast(1)} 次"
        HabitFrequency.SPECIFIC_WEEKDAYS -> weekdayLabels(habit.weekdaysMask)
    }

    fun weekdayLabels(mask: Int): String {
        val effective = if (mask == 0) 0x7F else mask
        val selected = weekdayNames.filterIndexed { index, _ -> effective and (1 shl index) != 0 }
        return if (selected.isEmpty()) "指定周几" else selected.joinToString("、")
    }

    fun weekdayBit(date: LocalDate): Int = 1 shl (date.dayOfWeek.value - 1)
}
