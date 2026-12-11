package com.local.lifebook.core.time

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 农历日期。闰月以 [isLeapMonth] 标记，例如 2020 年闰四月表示为 month=4、isLeapMonth=true。
 */
data class LunarDate(
    val year: Int,
    val month: Int,
    val day: Int,
    val isLeapMonth: Boolean,
) {
    val text: String
        get() = "农历" + (if (isLeapMonth) "闰" else "") + monthNameOf(month) + dayNameOf(day)
}

/** 农历月份中文名，1..12 对应正月到腊月。 */
fun monthNameOf(month: Int): String = when (month) {
    1 -> "正月"
    2 -> "二月"
    3 -> "三月"
    4 -> "四月"
    5 -> "五月"
    6 -> "六月"
    7 -> "七月"
    8 -> "八月"
    9 -> "九月"
    10 -> "十月"
    11 -> "冬月"
    12 -> "腊月"
    else -> "${month}月"
}

/** 农历日期中文名，1..30 对应初一到三十。 */
fun dayNameOf(day: Int): String = when (day) {
    in 1..10 -> "初" + chineseNumber(day)
    11 -> "十一"
    12 -> "十二"
    13 -> "十三"
    14 -> "十四"
    15 -> "十五"
    16 -> "十六"
    17 -> "十七"
    18 -> "十八"
    19 -> "十九"
    20 -> "二十"
    in 21..29 -> "廿" + chineseNumber(day - 20)
    30 -> "三十"
    else -> "${day}日"
}

private fun chineseNumber(value: Int): String = when (value) {
    1 -> "一"
    2 -> "二"
    3 -> "三"
    4 -> "四"
    5 -> "五"
    6 -> "六"
    7 -> "七"
    8 -> "八"
    9 -> "九"
    10 -> "十"
    else -> value.toString()
}

/**
 * 1900–2100 年农历换算。
 *
 * 数据表每一位的含义：
 * - bit 16：该年是否闰月，为 1 表示有闰月；
 * - bit 15..4：正月到十二月的大小月，1 为 30 天、0 为 29 天；
 * - bit 3..0：闰月月份，0 表示无闰月。
 *
 * 换算以 1900-01-31（农历庚子年正月初一）为基准日，纯本地计算，不依赖网络。
 */
object LunarCalendar {

    const val MIN_YEAR = 1900
    const val MAX_YEAR = 2100

    private val baseDate: LocalDate = LocalDate.of(1900, 1, 31)

    private val info: IntArray = intArrayOf(
        0x04bd8, 0x04ae0, 0x0a570, 0x054d5, 0x0d260, 0x0d950, 0x16554, 0x056a0, 0x09ad0, 0x055d2, // 1900-1909
        0x04ae0, 0x0a5b6, 0x0a4d0, 0x0d250, 0x1d255, 0x0b540, 0x0d6a0, 0x0ada2, 0x095b0, 0x14977, // 1910-1919
        0x04970, 0x0a4b0, 0x0b4b5, 0x06a50, 0x06d40, 0x1ab54, 0x02b60, 0x09570, 0x052f2, 0x04970, // 1920-1929
        0x06566, 0x0d4a0, 0x0ea50, 0x06e95, 0x05ad0, 0x02b60, 0x186e3, 0x092e0, 0x1c8d7, 0x0c950, // 1930-1939
        0x0d4a0, 0x1d8a6, 0x0b550, 0x056a0, 0x1a5b4, 0x025d0, 0x092d0, 0x0d2b2, 0x0a950, 0x0b557, // 1940-1949
        0x06ca0, 0x0b550, 0x15355, 0x04da0, 0x0a5b0, 0x14573, 0x052b0, 0x0a9a8, 0x0e950, 0x06aa0, // 1950-1959
        0x0aea6, 0x0ab50, 0x04b60, 0x0aae4, 0x0a570, 0x05260, 0x0f263, 0x0d950, 0x05b57, 0x056a0, // 1960-1969
        0x096d0, 0x04dd5, 0x04ad0, 0x0a4d0, 0x0d4d4, 0x0d250, 0x0d558, 0x0b540, 0x0b6a0, 0x195a6, // 1970-1979
        0x095b0, 0x049b0, 0x0a974, 0x0a4b0, 0x0b27a, 0x06a50, 0x06d40, 0x0af46, 0x0ab60, 0x09570, // 1980-1989
        0x04af5, 0x04970, 0x064b0, 0x074a3, 0x0ea50, 0x06b58, 0x055c0, 0x0ab60, 0x096d5, 0x092e0, // 1990-1999
        0x0c960, 0x0d954, 0x0d4a0, 0x0da50, 0x07552, 0x056a0, 0x0abb7, 0x025d0, 0x092d0, 0x0cab5, // 2000-2009
        0x0a950, 0x0b4a0, 0x0baa4, 0x0ad50, 0x055d9, 0x04ba0, 0x0a5b0, 0x15176, 0x052b0, 0x0a930, // 2010-2019
        0x07954, 0x06aa0, 0x0ad50, 0x05b52, 0x04b60, 0x0a6e6, 0x0a4e0, 0x0d260, 0x0ea65, 0x0d530, // 2020-2029
        0x05aa0, 0x076a3, 0x096d0, 0x04afb, 0x04ad0, 0x0a4d0, 0x1d0b6, 0x0d250, 0x0d520, 0x0dd45, // 2030-2039
        0x0b5a0, 0x056d0, 0x055b2, 0x049b0, 0x0a577, 0x0a4b0, 0x0aa50, 0x1b255, 0x06d20, 0x0ada0, // 2040-2049
        0x14b63, 0x09370, 0x049f8, 0x04970, 0x064b0, 0x168a6, 0x0ea50, 0x06b20, 0x1a6c4, 0x0aae0, // 2050-2059
        0x0a2e0, 0x0d2e3, 0x0c960, 0x0d557, 0x0d4a0, 0x0da50, 0x05d55, 0x056a0, 0x0a6d0, 0x055d4, // 2060-2069
        0x052d0, 0x0a9b8, 0x0a950, 0x0b4a0, 0x0b6a6, 0x0ad50, 0x055a0, 0x0aba4, 0x0a5b0, 0x052b0, // 2070-2079
        0x0b273, 0x06930, 0x07337, 0x06aa0, 0x0ad50, 0x14b55, 0x04b60, 0x0a570, 0x054e4, 0x0d160, // 2080-2089
        0x0e968, 0x0d520, 0x0daa0, 0x16aa6, 0x056d0, 0x04ae0, 0x0a9d4, 0x0a2d0, 0x0d150, 0x0f252, // 2090-2099
        0x0d520, // 2100
    )

    /** 某年的闰月月份，0 表示无闰月。 */
    fun leapMonth(year: Int): Int =
        if (year in MIN_YEAR..MAX_YEAR) info[year - MIN_YEAR] and 0xf else 0

    /** 公历转农历；超出 1900-01-31 至 2100 农历年范围时返回 null。 */
    fun solarToLunar(date: LocalDate): LunarDate? {
        val totalDays = ChronoUnit.DAYS.between(baseDate, date).toInt()
        if (totalDays < 0) return null

        var offset = totalDays
        var year = MIN_YEAR
        while (year <= MAX_YEAR) {
            val days = yearDays(year)
            if (offset < days) break
            offset -= days
            year++
        }
        if (year > MAX_YEAR) return null

        var isLeap = false
        var month = 1
        while (month <= 12) {
            val days = if (isLeap) leapDays(year) else monthDays(year, month)
            if (offset < days) break
            offset -= days
            val leap = leapMonth(year)
            if (!isLeap && leap != 0 && month == leap) {
                isLeap = true
            } else {
                if (isLeap) isLeap = false
                month++
            }
        }
        return LunarDate(year = year, month = month, day = offset + 1, isLeapMonth = isLeap)
    }

    /**
     * 农历转公历。闰月在指定年份不存在、或日期超出该月天数时返回 null，
     * 由调用方决定跳过还是提示。
     */
    fun lunarToSolar(
        year: Int,
        month: Int,
        day: Int,
        isLeapMonth: Boolean = false,
    ): LocalDate? {
        if (year !in MIN_YEAR..MAX_YEAR || month !in 1..12) return null
        val leap = leapMonth(year)
        if (isLeapMonth && leap != month) return null
        val maxDay = if (isLeapMonth) leapDays(year) else monthDays(year, month)
        if (day !in 1..maxDay) return null

        var offset = 0L
        for (y in MIN_YEAR until year) offset += yearDays(y)
        for (m in 1 until month) {
            offset += monthDays(year, m)
            if (leap == m) offset += leapDays(year)
        }
        if (isLeapMonth) offset += monthDays(year, month)
        offset += day - 1
        return baseDate.plusDays(offset)
    }

    private fun yearInfo(year: Int): Int = info[year - MIN_YEAR]

    /** 全年天数：12 个农历月 + 可能的闰月。 */
    private fun yearDays(year: Int): Int {
        var sum = 348
        var bit = 0x8000
        while (bit > 0x8) {
            if (yearInfo(year) and bit != 0) sum++
            bit = bit shr 1
        }
        return sum + leapDays(year)
    }

    /** 闰月天数，无闰月为 0。 */
    private fun leapDays(year: Int): Int {
        if (leapMonth(year) == 0) return 0
        return if (yearInfo(year) and 0x10000 != 0) 30 else 29
    }

    /** 指定农历月天数：大月 30、小月 29。 */
    private fun monthDays(year: Int, month: Int): Int =
        if (yearInfo(year) and (0x10000 shr month) != 0) 30 else 29
}
