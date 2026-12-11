package com.local.lifebook.feature.anniversary.domain

import com.local.lifebook.core.database.entity.AnniversaryEntity
import com.local.lifebook.core.model.AnniversaryDirection
import com.local.lifebook.core.model.RepeatType
import com.local.lifebook.core.time.LunarCalendar
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** 纪念日的一次解析结果：用于列表展示和提醒计算。 */
data class AnniversaryOccurrence(
    /** 倒数取下一次发生日（可含今天），正数取起始日 */
    val date: LocalDate,
    /** 倒数：距今天数（今天为 0，已过为负）；正数：起始日至今天数 */
    val days: Long,
    /** 农历闰月在本轮查找中缺失，已顺延到有闰月的年份 */
    val leapSkipped: Boolean,
    /** 农历展示文本，公历事件为 null */
    val lunarText: String?,
    val isToday: Boolean,
)

/**
 * 纪念日日期计算。
 *
 * 公历：
 * - 不重复：直接比较目标日期；
 * - 每周/每月/每年：从目标日期提取星期/日/月日，滚动到今天及以后。
 *
 * 农历：
 * - 按农历月日逐年查找对应的公历日期；
 * - 闰月事件在无闰月的年份跳过，并标记 leapSkipped；
 * - 正数类型直接以保存的起始日为准。
 */
object AnniversaryDateCalculator {

    fun occurrenceOf(entity: AnniversaryEntity, today: LocalDate): AnniversaryOccurrence {
        val anchor = LocalDate.ofEpochDay(entity.targetDate)
        val lunarMonth = entity.lunarMonth
        val lunarDay = entity.lunarDay
        val isLunar = entity.isLunar && lunarMonth != null && lunarDay != null &&
            lunarMonth in 1..12 && lunarDay in 1..30

        if (!isLunar) return solarOccurrence(entity, anchor, today)
        return lunarOccurrence(entity, anchor, lunarMonth!!, lunarDay!!, today)
    }

    private fun solarOccurrence(
        entity: AnniversaryEntity,
        anchor: LocalDate,
        today: LocalDate,
    ): AnniversaryOccurrence {
        if (entity.direction == AnniversaryDirection.COUNT_UP) {
            val days = ChronoUnit.DAYS.between(anchor, today).coerceAtLeast(0)
            return AnniversaryOccurrence(
                date = anchor,
                days = days,
                leapSkipped = false,
                lunarText = null,
                isToday = anchor == today,
            )
        }
        val next = when (entity.repeatType) {
            RepeatType.WEEKLY -> nextWeekly(anchor, today)
            RepeatType.MONTHLY -> nextMonthly(anchor, today)
            RepeatType.YEARLY -> nextYearly(anchor, today)
            else -> anchor
        }
        return AnniversaryOccurrence(
            date = next,
            days = ChronoUnit.DAYS.between(today, next),
            leapSkipped = false,
            lunarText = null,
            isToday = next == today,
        )
    }

    private fun lunarOccurrence(
        entity: AnniversaryEntity,
        anchor: LocalDate,
        month: Int,
        day: Int,
        today: LocalDate,
    ): AnniversaryOccurrence {
        val anchorLunarText = LunarCalendar.solarToLunar(anchor)?.text
        if (entity.direction == AnniversaryDirection.COUNT_UP || entity.repeatType == RepeatType.NONE) {
            val days = if (entity.direction == AnniversaryDirection.COUNT_UP) {
                ChronoUnit.DAYS.between(anchor, today).coerceAtLeast(0)
            } else {
                ChronoUnit.DAYS.between(today, anchor)
            }
            return AnniversaryOccurrence(
                date = anchor,
                days = days,
                leapSkipped = false,
                lunarText = anchorLunarText,
                isToday = anchor == today,
            )
        }

        val todayLunarYear = LunarCalendar.solarToLunar(today)?.year ?: today.year
        var skipped = false
        // 闰月可能几十年才轮到一次（例如闰四月 2020 之后是 2058），因此一直查到数据表上限
        for (year in todayLunarYear..LunarCalendar.MAX_YEAR) {
            val solar = LunarCalendar.lunarToSolar(year, month, day, entity.isLeapMonth)
            if (solar == null) {
                if (entity.isLeapMonth) skipped = true
                continue
            }
            if (!solar.isBefore(today)) {
                return AnniversaryOccurrence(
                    date = solar,
                    days = ChronoUnit.DAYS.between(today, solar),
                    leapSkipped = skipped,
                    lunarText = LunarCalendar.solarToLunar(solar)?.text,
                    isToday = solar == today,
                )
            }
        }
        return AnniversaryOccurrence(
            date = anchor,
            days = ChronoUnit.DAYS.between(today, anchor),
            leapSkipped = skipped,
            lunarText = anchorLunarText,
            isToday = anchor == today,
        )
    }

    private fun nextWeekly(anchor: LocalDate, today: LocalDate): LocalDate {
        val diff = (anchor.dayOfWeek.value - today.dayOfWeek.value + 7) % 7
        return today.plusDays(diff.toLong())
    }

    private fun nextMonthly(anchor: LocalDate, today: LocalDate): LocalDate {
        var month = YearMonth.from(today)
        var candidate = clampedDate(month, anchor.dayOfMonth)
        if (candidate.isBefore(today)) {
            month = month.plusMonths(1)
            candidate = clampedDate(month, anchor.dayOfMonth)
        }
        return candidate
    }

    private fun nextYearly(anchor: LocalDate, today: LocalDate): LocalDate {
        var candidate = clampedDate(today.year, anchor.monthValue, anchor.dayOfMonth)
        if (candidate.isBefore(today)) {
            candidate = clampedDate(today.year + 1, anchor.monthValue, anchor.dayOfMonth)
        }
        return candidate
    }

    /** 2 月 29 日在平年按 2 月 28 日处理。 */
    private fun clampedDate(year: Int, month: Int, day: Int): LocalDate {
        val yearMonth = YearMonth.of(year, month)
        return yearMonth.atDay(day.coerceAtMost(yearMonth.lengthOfMonth()))
    }

    private fun clampedDate(yearMonth: YearMonth, day: Int): LocalDate =
        yearMonth.atDay(day.coerceAtMost(yearMonth.lengthOfMonth()))
}
