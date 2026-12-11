package com.local.lifebook.core.time

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 农历换算验收：覆盖基准日、2010–2026 年春节与中秋、闰月以及双向换算。
 * 期望值均为公开日历中的确定日期，共 40 余个抽样点。
 */
class LunarCalendarTest {

    private fun assertLunar(
        date: String,
        year: Int,
        month: Int,
        day: Int,
        leap: Boolean = false,
    ) {
        val result = LunarCalendar.solarToLunar(LocalDate.parse(date))
        assertEquals("$date 年份", year, result?.year)
        assertEquals("$date 月份", month, result?.month)
        assertEquals("$date 日期", day, result?.day)
        assertEquals("$date 闰月", leap, result?.isLeapMonth)
    }

    private fun assertSolar(
        year: Int,
        month: Int,
        day: Int,
        leap: Boolean,
        expected: String,
    ) {
        assertEquals(expected, LunarCalendar.lunarToSolar(year, month, day, leap)?.toString())
    }

    @Test
    fun baseDate_isLunarNewYear1900() {
        assertLunar("1900-01-31", 1900, 1, 1)
    }

    @Test
    fun springFestivals_2010to2026() {
        assertLunar("2010-02-14", 2010, 1, 1)
        assertLunar("2011-02-03", 2011, 1, 1)
        assertLunar("2012-01-23", 2012, 1, 1)
        assertLunar("2013-02-10", 2013, 1, 1)
        assertLunar("2014-01-31", 2014, 1, 1)
        assertLunar("2015-02-19", 2015, 1, 1)
        assertLunar("2016-02-08", 2016, 1, 1)
        assertLunar("2017-01-28", 2017, 1, 1)
        assertLunar("2018-02-16", 2018, 1, 1)
        assertLunar("2019-02-05", 2019, 1, 1)
        assertLunar("2020-01-25", 2020, 1, 1)
        assertLunar("2021-02-12", 2021, 1, 1)
        assertLunar("2022-02-01", 2022, 1, 1)
        assertLunar("2023-01-22", 2023, 1, 1)
        assertLunar("2024-02-10", 2024, 1, 1)
        assertLunar("2025-01-29", 2025, 1, 1)
        assertLunar("2026-02-17", 2026, 1, 1)
    }

    @Test
    fun midAutumns_2010to2026() {
        assertLunar("2010-09-22", 2010, 8, 15)
        assertLunar("2011-09-12", 2011, 8, 15)
        assertLunar("2012-09-30", 2012, 8, 15)
        assertLunar("2013-09-19", 2013, 8, 15)
        assertLunar("2014-09-08", 2014, 8, 15)
        assertLunar("2015-09-27", 2015, 8, 15)
        assertLunar("2016-09-15", 2016, 8, 15)
        assertLunar("2017-10-04", 2017, 8, 15)
        assertLunar("2018-09-24", 2018, 8, 15)
        assertLunar("2019-09-13", 2019, 8, 15)
        assertLunar("2020-10-01", 2020, 8, 15)
        assertLunar("2021-09-21", 2021, 8, 15)
        assertLunar("2022-09-10", 2022, 8, 15)
        assertLunar("2023-09-29", 2023, 8, 15)
        assertLunar("2024-09-17", 2024, 8, 15)
        assertLunar("2025-10-06", 2025, 8, 15)
        assertLunar("2026-09-25", 2026, 8, 15)
    }

    @Test
    fun leapMonths_areRecognized() {
        assertLunar("2012-05-21", 2012, 4, 1, leap = true)
        assertLunar("2014-10-24", 2014, 9, 1, leap = true)
        assertLunar("2017-07-23", 2017, 6, 1, leap = true)
        assertLunar("2020-05-23", 2020, 4, 1, leap = true)
        assertLunar("2023-03-22", 2023, 2, 1, leap = true)
    }

    @Test
    fun lunarToSolar_matchesKnownDates() {
        assertSolar(1900, 1, 1, false, "1900-01-31")
        assertSolar(2020, 4, 1, true, "2020-05-23")
        assertSolar(2023, 2, 1, true, "2023-03-22")
        assertSolar(2025, 8, 15, false, "2025-10-06")
        assertSolar(2026, 8, 15, false, "2026-09-25")
    }

    @Test
    fun roundTrip_isStable() {
        val samples = listOf(
            "1900-01-31",
            "2010-02-14",
            "2012-05-21",
            "2017-07-23",
            "2020-05-23",
            "2020-10-01",
            "2021-09-21",
            "2023-03-22",
            "2024-02-10",
            "2025-10-06",
            "2026-09-25",
        )
        samples.forEach { date ->
            val lunar = LunarCalendar.solarToLunar(LocalDate.parse(date))!!
            val solar = LunarCalendar.lunarToSolar(
                lunar.year,
                lunar.month,
                lunar.day,
                lunar.isLeapMonth,
            )
            assertEquals(date, solar.toString())
        }
    }

    @Test
    fun leapMonth_absentReturnsNull() {
        // 2021 年没有闰四月
        assertNull(LunarCalendar.lunarToSolar(2021, 4, 1, true))
        assertNull(LunarCalendar.lunarToSolar(2021, 13, 1, false))
        assertNull(LunarCalendar.lunarToSolar(1899, 1, 1, false))
    }
}
