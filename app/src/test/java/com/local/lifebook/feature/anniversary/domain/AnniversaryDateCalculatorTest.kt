package com.local.lifebook.feature.anniversary.domain

import com.local.lifebook.core.database.entity.AnniversaryEntity
import com.local.lifebook.core.model.AnniversaryDirection
import com.local.lifebook.core.model.RepeatType
import com.local.lifebook.core.time.LunarCalendar
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 纪念日日期计算：公历滚动、2 月 29 日、月末、农历与闰月。 */
class AnniversaryDateCalculatorTest {

    private fun entity(
        target: LocalDate,
        repeat: RepeatType = RepeatType.NONE,
        direction: AnniversaryDirection = AnniversaryDirection.COUNTDOWN,
        isLunar: Boolean = false,
        lunarMonth: Int? = null,
        lunarDay: Int? = null,
        isLeapMonth: Boolean = false,
    ) = AnniversaryEntity(
        title = "测试",
        targetDate = target.toEpochDay(),
        isLunar = isLunar,
        lunarMonth = lunarMonth,
        lunarDay = lunarDay,
        isLeapMonth = isLeapMonth,
        repeatType = repeat,
        direction = direction,
    )

    @Test
    fun yearly_rollsToNextYear() {
        val target = LocalDate.of(1990, 5, 20)
        val occurrence = AnniversaryDateCalculator.occurrenceOf(
            entity(target, RepeatType.YEARLY),
            LocalDate.of(2026, 5, 21),
        )
        assertEquals(LocalDate.of(2027, 5, 20), occurrence.date)
        assertEquals(364L, occurrence.days)
        assertFalse(occurrence.isToday)
    }

    @Test
    fun yearly_todayIsZero() {
        val occurrence = AnniversaryDateCalculator.occurrenceOf(
            entity(LocalDate.of(1990, 5, 20), RepeatType.YEARLY),
            LocalDate.of(2026, 5, 20),
        )
        assertEquals(0L, occurrence.days)
        assertTrue(occurrence.isToday)
    }

    @Test
    fun yearly_keepsUpcomingDateThisYear() {
        val occurrence = AnniversaryDateCalculator.occurrenceOf(
            entity(LocalDate.of(1990, 5, 20), RepeatType.YEARLY),
            LocalDate.of(2026, 5, 19),
        )
        assertEquals(LocalDate.of(2026, 5, 20), occurrence.date)
        assertEquals(1L, occurrence.days)
    }

    @Test
    fun yearly_leapDayClampsToFeb28() {
        val occurrence = AnniversaryDateCalculator.occurrenceOf(
            entity(LocalDate.of(2024, 2, 29), RepeatType.YEARLY),
            LocalDate.of(2025, 1, 1),
        )
        assertEquals(LocalDate.of(2025, 2, 28), occurrence.date)
    }

    @Test
    fun monthly_clampsToLastDay() {
        val occurrence = AnniversaryDateCalculator.occurrenceOf(
            entity(LocalDate.of(2026, 1, 31), RepeatType.MONTHLY),
            LocalDate.of(2026, 2, 1),
        )
        assertEquals(LocalDate.of(2026, 2, 28), occurrence.date)
    }

    @Test
    fun weekly_picksNextMatchingWeekday() {
        val occurrence = AnniversaryDateCalculator.occurrenceOf(
            entity(LocalDate.of(2026, 1, 5), RepeatType.WEEKLY),
            LocalDate.of(2026, 1, 7),
        )
        assertEquals(LocalDate.of(2026, 1, 12), occurrence.date)
        assertEquals(5L, occurrence.days)
    }

    @Test
    fun noRepeat_pastDateIsNegative() {
        val occurrence = AnniversaryDateCalculator.occurrenceOf(
            entity(LocalDate.of(2026, 1, 1)),
            LocalDate.of(2026, 1, 10),
        )
        assertEquals(-9L, occurrence.days)
    }

    @Test
    fun countUp_countsFromTarget() {
        val target = LocalDate.of(2000, 1, 1)
        val today = LocalDate.of(2026, 1, 1)
        val occurrence = AnniversaryDateCalculator.occurrenceOf(
            entity(target, direction = AnniversaryDirection.COUNT_UP),
            today,
        )
        assertEquals(target, occurrence.date)
        assertEquals(ChronoUnit.DAYS.between(target, today), occurrence.days)
    }

    @Test
    fun lunarYearly_usesLunarMonthAndDay() {
        val target = LunarCalendar.lunarToSolar(2025, 8, 15)!!
        val occurrence = AnniversaryDateCalculator.occurrenceOf(
            entity(
                target = target,
                repeat = RepeatType.YEARLY,
                isLunar = true,
                lunarMonth = 8,
                lunarDay = 15,
            ),
            LocalDate.of(2026, 1, 1),
        )
        assertEquals(LunarCalendar.lunarToSolar(2026, 8, 15), occurrence.date)
        assertEquals("农历八月十五", occurrence.lunarText)
        assertFalse(occurrence.leapSkipped)
    }

    @Test
    fun lunarLeapMonth_skipsYearsWithoutLeapMonth() {
        val target = LunarCalendar.lunarToSolar(2020, 4, 1, isLeapMonth = true)!!
        val occurrence = AnniversaryDateCalculator.occurrenceOf(
            entity(
                target = target,
                repeat = RepeatType.YEARLY,
                isLunar = true,
                lunarMonth = 4,
                lunarDay = 1,
                isLeapMonth = true,
            ),
            LocalDate.of(2021, 1, 1),
        )
        assertTrue(occurrence.leapSkipped)
        // 2021 年没有闰四月，下一个闰四月在 2058 年
        assertEquals(LunarCalendar.lunarToSolar(2058, 4, 1, isLeapMonth = true), occurrence.date)
    }
}
