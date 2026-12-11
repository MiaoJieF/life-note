package com.local.lifebook.feature.habit.domain

import com.local.lifebook.core.database.entity.HabitEntity
import com.local.lifebook.core.database.entity.HabitRecordEntity
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

/** 习惯统计结果。补卡计入连续天数，但不计入完美连续。 */
data class HabitStats(
    val currentStreak: Int,
    val longestStreak: Int,
    val perfectStreak: Int,
    val monthCompletedDays: Int,
    val monthScheduledDays: Int,
) {
    val monthCompletionRate: Float
        get() = if (monthScheduledDays == 0) 0f
        else monthCompletedDays.toFloat() / monthScheduledDays
}

/**
 * 连续天数算法。
 *
 * 规则：
 * - 只有「目标日」参与连续计算，特定周几的休息日自动跳过且不断连；
 * - 当天尚未完成时从昨天开始算，避免早上打开应用就看到连续清零；
 * - 补卡视为完成，因此可以救回连续；但完美连续要求当天不是补卡；
 * - 最长连续通过已完成日期序列计算，不对空白历史逐日扫描。
 */
object HabitStatsCalculator {

    fun calculate(
        habit: HabitEntity,
        records: List<HabitRecordEntity>,
        today: LocalDate,
    ): HabitStats {
        val target = HabitSchedule.dailyTarget(habit)
        val byDate = records.associateBy { it.date }
        val start = HabitSchedule.startDateOf(habit)

        fun recordOn(date: LocalDate): HabitRecordEntity? = byDate[date.toEpochDay()]
        fun completedOn(date: LocalDate): Boolean =
            (recordOn(date)?.count ?: 0) >= target

        fun perfectOn(date: LocalDate): Boolean {
            val record = recordOn(date) ?: return false
            return record.count >= target && !record.isMakeup
        }

        // 当前连续：今天完成则从今天起算，否则从昨天起算
        var cursor = if (HabitSchedule.isScheduled(habit, today) && completedOn(today)) {
            today
        } else {
            today.minusDays(1)
        }
        var currentStreak = 0
        while (!cursor.isBefore(start)) {
            if (HabitSchedule.isScheduled(habit, cursor)) {
                if (completedOn(cursor)) currentStreak++ else break
            }
            cursor = cursor.minusDays(1)
        }

        // 完美连续：补卡当天不计入也不断连，仅跳过
        var perfectCursor = if (perfectOn(today)) today else today.minusDays(1)
        var perfectStreak = 0
        while (!perfectCursor.isBefore(start)) {
            if (HabitSchedule.isScheduled(habit, perfectCursor)) {
                if (perfectOn(perfectCursor)) perfectStreak++ else break
            }
            perfectCursor = perfectCursor.minusDays(1)
        }

        val longestStreak = calculateLongest(habit, records, target)
        val (monthCompleted, monthScheduled) = monthStats(habit, today, ::completedOn)

        return HabitStats(
            currentStreak = currentStreak,
            longestStreak = longestStreak,
            perfectStreak = perfectStreak,
            monthCompletedDays = monthCompleted,
            monthScheduledDays = monthScheduled,
        )
    }

    private fun calculateLongest(
        habit: HabitEntity,
        records: List<HabitRecordEntity>,
        target: Int,
    ): Int {
        val completedDates = records.asSequence()
            .filter { it.count >= target }
            .map { LocalDate.ofEpochDay(it.date) }
            .filter { HabitSchedule.isScheduled(habit, it) }
            .sorted()
            .toList()

        var longest = 0
        var run = 0
        var previous: LocalDate? = null
        for (date in completedDates) {
            if (date == previous) continue
            if (previous == null) {
                run = 1
            } else {
                var cursor = previous.plusDays(1)
                var bridged = true
                while (cursor.isBefore(date)) {
                    if (HabitSchedule.isScheduled(habit, cursor)) {
                        bridged = false
                        break
                    }
                    cursor = cursor.plusDays(1)
                }
                run = if (bridged) run + 1 else 1
            }
            if (run > longest) longest = run
            previous = date
        }
        return longest
    }

    private fun monthStats(
        habit: HabitEntity,
        today: LocalDate,
        completedOn: (LocalDate) -> Boolean,
    ): Pair<Int, Int> {
        val month = YearMonth.from(today)
        val start = maxOf(month.atDay(1), HabitSchedule.startDateOf(habit))
        var completed = 0
        var scheduled = 0
        var cursor = start
        while (!cursor.isAfter(today)) {
            if (HabitSchedule.isScheduled(habit, cursor)) {
                scheduled++
                if (completedOn(cursor)) completed++
            }
            cursor = cursor.plusDays(1)
        }
        return completed to scheduled
    }
}

/** 热力图单元格；level 0 未打卡、1 部分完成、2 补卡完成、3 正常完成。 */
data class HabitHeatCell(
    val date: LocalDate,
    val level: Int,
    val scheduled: Boolean,
    val count: Int,
    val target: Int,
)

/** 月/年热力图网格，每个列表是一周（周一至周日），null 表示不在区间内。 */
object HabitHeatmap {

    fun monthWeeks(
        habit: HabitEntity,
        records: List<HabitRecordEntity>,
        month: YearMonth,
        today: LocalDate,
    ): List<List<HabitHeatCell?>> {
        val first = month.atDay(1)
        val last = month.atEndOfMonth()
        val gridStart = first.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val gridEnd = last.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
        return weeksOf(habit, records, gridStart, gridEnd, today) { date ->
            date.year == month.year && date.monthValue == month.monthValue
        }
    }

    fun yearWeeks(
        habit: HabitEntity,
        records: List<HabitRecordEntity>,
        year: Int,
        today: LocalDate,
    ): List<List<HabitHeatCell?>> {
        val first = LocalDate.of(year, 1, 1)
        val last = LocalDate.of(year, 12, 31)
        val gridStart = first.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val gridEnd = last.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
        return weeksOf(habit, records, gridStart, gridEnd, today) { date ->
            date.year == year
        }
    }

    private fun weeksOf(
        habit: HabitEntity,
        records: List<HabitRecordEntity>,
        gridStart: LocalDate,
        gridEnd: LocalDate,
        today: LocalDate,
        inRange: (LocalDate) -> Boolean,
    ): List<List<HabitHeatCell?>> {
        val byDate = records.associateBy { it.date }
        val start = HabitSchedule.startDateOf(habit)
        val target = HabitSchedule.dailyTarget(habit)
        val result = mutableListOf<List<HabitHeatCell?>>()
        var weekStart = gridStart
        while (!weekStart.isAfter(gridEnd)) {
            val week = (0..6).map { offset ->
                val date = weekStart.plusDays(offset.toLong())
                when {
                    !inRange(date) -> null
                    date.isAfter(today) -> null
                    date.isBefore(start) -> null
                    else -> {
                        val record = byDate[date.toEpochDay()]
                        val count = record?.count ?: 0
                        val level = when {
                            count <= 0 -> 0
                            count < target -> 1
                            record?.isMakeup == true -> 2
                            else -> 3
                        }
                        HabitHeatCell(
                            date = date,
                            level = level,
                            scheduled = HabitSchedule.isScheduled(habit, date),
                            count = count,
                            target = target,
                        )
                    }
                }
            }
            result += week
            weekStart = weekStart.plusWeeks(1)
        }
        return result
    }
}
