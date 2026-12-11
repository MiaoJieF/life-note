package com.local.lifebook.core.time

import com.local.lifebook.core.model.RepeatRule
import com.local.lifebook.core.model.RepeatType
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 重复规则计算：覆盖日/周/月/年/间隔天与月末夹具。使用固定时区保证结果稳定。 */
class RepeatRuleCalculatorTest {

    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")

    private fun millisOf(year: Int, month: Int, day: Int, hour: Int = 8, minute: Int = 30): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun localOf(millis: Long): LocalDateTime =
        LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(millis), zone)

    @Test
    fun noneRule_returnsNull() {
        assertNull(
            RepeatRuleCalculator.nextOccurrence(
                millisOf(2026, 1, 1),
                RepeatRule(type = RepeatType.NONE),
                zone,
            ),
        )
    }

    @Test
    fun dailyRule_addsOneDay() {
        val next = RepeatRuleCalculator.nextOccurrence(
            millisOf(2026, 1, 1),
            RepeatRule(type = RepeatType.DAILY),
            zone,
        )
        assertEquals(LocalDateTime.of(2026, 1, 2, 8, 30), localOf(next!!))
    }

    @Test
    fun everyNDays_addsGivenDays() {
        val next = RepeatRuleCalculator.nextOccurrence(
            millisOf(2026, 1, 1),
            RepeatRule(type = RepeatType.EVERY_N_DAYS, everyNDays = 3),
            zone,
        )
        assertEquals(LocalDateTime.of(2026, 1, 4, 8, 30), localOf(next!!))
    }

    @Test
    fun weeklyRule_picksNextMatchingWeekday() {
        // 2026-01-05 为周一；掩码为周一/周三/周五
        val mask = (1 shl 0) or (1 shl 2) or (1 shl 4)
        val next = RepeatRuleCalculator.nextOccurrence(
            millisOf(2026, 1, 5),
            RepeatRule(type = RepeatType.WEEKLY, weekdaysMask = mask),
            zone,
        )
        assertEquals(LocalDateTime.of(2026, 1, 7, 8, 30), localOf(next!!))
    }

    @Test
    fun monthlyRule_clampsToLastDayOfShortMonth() {
        val next = RepeatRuleCalculator.nextOccurrence(
            millisOf(2026, 1, 31, 21, 15),
            RepeatRule(type = RepeatType.MONTHLY, dayOfMonth = 31),
            zone,
        )
        assertEquals(LocalDateTime.of(2026, 2, 28, 21, 15), localOf(next!!))
    }

    @Test
    fun yearlyRule_clampsLeapDay() {
        val next = RepeatRuleCalculator.nextOccurrence(
            millisOf(2024, 2, 29, 10, 0),
            RepeatRule(type = RepeatType.YEARLY, month = 2, day = 29),
            zone,
        )
        assertEquals(LocalDateTime.of(2025, 2, 28, 10, 0), localOf(next!!))
    }

    @Test
    fun invalidEveryNDays_returnsNull() {
        assertNull(
            RepeatRuleCalculator.nextOccurrence(
                millisOf(2026, 1, 1),
                RepeatRule(type = RepeatType.EVERY_N_DAYS, everyNDays = 0),
                zone,
            ),
        )
    }
}
