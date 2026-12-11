package com.local.lifebook.feature.schedule.domain

import com.local.lifebook.core.database.entity.ScheduleEntity
import com.local.lifebook.core.model.RepeatRule
import com.local.lifebook.core.model.RepeatType
import java.time.Instant
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** 某条日程在时间轴上的某一次出现（重复日程会展开成多次） */
data class ScheduleOccurrence(
    val entity: ScheduleEntity,
    val startAt: Long,
    val endAt: Long,
) {
    val allDay: Boolean get() = entity.allDay
    val durationMillis: Long get() = (endAt - startAt).coerceAtLeast(0L)
}

/**
 * 重复日程展开。月视图与提醒都复用同一套规则，
 * 保证「日历上看到的」与「真正提醒的」完全一致。
 */
object ScheduleRecurrence {

    fun occurrencesInRange(
        schedule: ScheduleEntity,
        fromMillis: Long,
        toMillis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<ScheduleOccurrence> {
        if (toMillis <= fromMillis) return emptyList()

        val duration = durationOf(schedule, zone)
        val base = Instant.ofEpochMilli(schedule.startAt).atZone(zone)
        val baseStart = schedule.startAt
        val baseDate = base.toLocalDate()
        val baseTime = base.toLocalTime()
        val fromDate = Instant.ofEpochMilli(fromMillis).atZone(zone).toLocalDate()
        val toDate = Instant.ofEpochMilli(toMillis).atZone(zone).toLocalDate()
        val rule = schedule.repeatRule ?: RepeatRule.NONE

        val starts = mutableListOf<Long>()

        fun add(dateTime: LocalDateTime) {
            if (starts.size >= MAX_OCCURRENCES) return
            val start = dateTime.atZone(zone).toInstant().toEpochMilli()
            if (start < baseStart) return
            if (start >= toMillis) return
            if (start + duration < fromMillis) return
            starts.add(start)
        }

        when (rule.type) {
            RepeatType.NONE -> add(base.toLocalDateTime())

            RepeatType.DAILY, RepeatType.WEEKLY, RepeatType.EVERY_N_DAYS -> {
                // 从窗口前一天开始，兼容跨零点的事件
                var date = fromDate.minusDays(1)
                while (!date.isAfter(toDate) && starts.size < MAX_OCCURRENCES) {
                    val eligible = when (rule.type) {
                        RepeatType.DAILY -> true
                        RepeatType.WEEKLY -> {
                            val mask = if (rule.weekdaysMask == 0) 1 else rule.weekdaysMask
                            (mask and (1 shl (date.dayOfWeek.value - 1))) != 0
                        }
                        else -> {
                            val n = rule.everyNDays
                            n > 0 && ChronoUnit.DAYS.between(baseDate, date) % n == 0L
                        }
                    }
                    if (eligible) add(date.atTime(baseTime))
                    date = date.plusDays(1)
                }
            }

            RepeatType.MONTHLY -> {
                var month = YearMonth.from(fromDate).minusMonths(1)
                val lastMonth = YearMonth.from(toDate)
                while (!month.isAfter(lastMonth) && starts.size < MAX_OCCURRENCES) {
                    val day = (rule.dayOfMonth.takeIf { it in 1..31 } ?: baseDate.dayOfMonth)
                        .coerceAtMost(month.lengthOfMonth())
                    add(month.atDay(day).atTime(baseTime))
                    month = month.plusMonths(1)
                }
            }

            RepeatType.YEARLY -> {
                var year = fromDate.year - 1
                while (year <= toDate.year && starts.size < MAX_OCCURRENCES) {
                    val monthValue = rule.month.takeIf { it in 1..12 } ?: baseDate.monthValue
                    val month = YearMonth.of(year, monthValue)
                    val day = (rule.day.takeIf { it in 1..31 } ?: baseDate.dayOfMonth)
                        .coerceAtMost(month.lengthOfMonth())
                    add(month.atDay(day).atTime(baseTime))
                    year++
                }
            }
        }

        return starts.distinct().sorted().map { start ->
            ScheduleOccurrence(entity = schedule, startAt = start, endAt = start + duration)
        }
    }

    /** 日程持续时长；全天且未填结束时间时按一天计算 */
    fun durationOf(schedule: ScheduleEntity, zone: ZoneId = ZoneId.systemDefault()): Long {
        val end = schedule.endAt ?: if (schedule.allDay) {
            val date = Instant.ofEpochMilli(schedule.startAt).atZone(zone).toLocalDate()
            date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        } else {
            schedule.startAt
        }
        return (end - schedule.startAt).coerceAtLeast(0L)
    }

    private const val MAX_OCCURRENCES = 1000
}

/**
 * 日程提醒：提前 N 分钟提醒，重复日程自动滚动到下一次。
 * 提醒时间已过的不再补发，保证「只提醒一次不骚扰」。
 */
object ScheduleReminderPlanner {

    fun nextTriggerMillis(
        schedule: ScheduleEntity,
        afterMillis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Long? {
        if (schedule.remindMinutes < 0) return null
        val offset = schedule.remindMinutes.toLong() * 60_000L
        val rule = schedule.repeatRule

        if (rule == null || rule.type == RepeatType.NONE) {
            return (schedule.startAt - offset).takeIf { it > afterMillis }
        }

        val windowEnd = afterMillis + SEARCH_WINDOW_DAYS * 24L * 60L * 60L * 1000L
        return ScheduleRecurrence.occurrencesInRange(schedule, afterMillis, windowEnd, zone)
            .asSequence()
            .map { it.startAt - offset }
            .firstOrNull { it > afterMillis }
    }

    /** 一年多的搜索窗口足以覆盖所有受支持的重复规则 */
    private const val SEARCH_WINDOW_DAYS = 400L
}
