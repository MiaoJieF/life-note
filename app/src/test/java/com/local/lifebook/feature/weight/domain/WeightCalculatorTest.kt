package com.local.lifebook.feature.weight.domain

import com.local.lifebook.core.database.entity.WeightRecordEntity
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WeightCalculatorTest {

    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")

    @Test
    fun unitConversion_roundTripsBothUnits() {
        assertEquals(62.5, WeightCalculator.toDisplay(62_500, WeightUnit.KG), 0.0001)
        assertEquals(125.0, WeightCalculator.toDisplay(62_500, WeightUnit.JIN), 0.0001)
        assertEquals(62_500, WeightCalculator.toGram(62.5, WeightUnit.KG))
        assertEquals(62_500, WeightCalculator.toGram(125.0, WeightUnit.JIN))
    }

    @Test
    fun jinKeepsHalfUnitPrecision() {
        // 147.5 斤 = 73.75kg，按克存储可以精确保留
        val gram = WeightCalculator.toGram(147.5, WeightUnit.JIN)
        assertEquals(73_750, gram)
        assertEquals("147.5", WeightCalculator.format(gram, WeightUnit.JIN))
    }

    @Test
    fun format_keepsOneDecimal() {
        assertEquals("62.5", WeightCalculator.format(62_500, WeightUnit.KG))
        assertEquals("62.5 kg", WeightCalculator.formatWithUnit(62_500, WeightUnit.KG))
        assertEquals("+0.6 kg", WeightCalculator.formatDelta(600, WeightUnit.KG))
        assertEquals("-1.5 kg", WeightCalculator.formatDelta(-1_500, WeightUnit.KG))
    }

    @Test
    fun formatDelta_showsTieInsteadOfNegativeZero() {
        // 差值为 0 或经四舍五入后为 0.0 时显示「持平」，不出现「-0.0 kg」
        assertEquals("持平", WeightCalculator.formatDelta(0, WeightUnit.KG))
        assertEquals("持平", WeightCalculator.formatDelta(-20, WeightUnit.KG))
        assertEquals("持平", WeightCalculator.formatDelta(40, WeightUnit.KG))
        assertEquals("持平", WeightCalculator.formatDelta(-10, WeightUnit.JIN))
        assertEquals("+0.1 kg", WeightCalculator.formatDelta(60, WeightUnit.KG))
        assertEquals("-0.1 kg", WeightCalculator.formatDelta(-60, WeightUnit.KG))
        assertEquals("+0.2 斤", WeightCalculator.formatDelta(100, WeightUnit.JIN))
    }

    @Test
    fun bmi_usesHeightInMetersAndReturnsNullWithoutHeight() {
        // 62.5kg / 1.7m^2 ≈ 21.6
        assertEquals(21.6, WeightCalculator.bmi(62_500, 170)!!, 0.05)
        assertNull(WeightCalculator.bmi(62_500, null))
        assertNull(WeightCalculator.bmi(62_500, 300))
    }

    @Test
    fun bmiLabel_followsChineseAdultThresholds() {
        assertEquals("偏瘦", WeightCalculator.bmiLabel(18.4))
        assertEquals("正常", WeightCalculator.bmiLabel(21.0))
        assertEquals("偏胖", WeightCalculator.bmiLabel(26.0))
        assertEquals("肥胖", WeightCalculator.bmiLabel(28.0))
    }

    @Test
    fun dailyLatest_keepsLastRecordOfEachDayAndSortsByDate() {
        val firstDayMorning = at(2026, 1, 1, 8)
        val firstDayEvening = at(2026, 1, 1, 21)
        val secondDay = at(2026, 1, 2, 9)

        val records = listOf(
            WeightRecordEntity(id = 1, recordedAt = secondDay, weightGram = 62_000),
            WeightRecordEntity(id = 2, recordedAt = firstDayMorning, weightGram = 63_000),
            WeightRecordEntity(id = 3, recordedAt = firstDayEvening, weightGram = 62_500),
        )

        val daily = WeightCalculator.dailyLatest(records, zone)

        assertEquals(2, daily.size)
        assertEquals(LocalDate.of(2026, 1, 1), daily[0].date)
        assertEquals(62_500, daily[0].weightGram)
        assertEquals(LocalDate.of(2026, 1, 2), daily[1].date)
        assertEquals(62_000, daily[1].weightGram)
    }

    @Test
    fun goalProgress_clampsBetweenZeroAndOne() {
        // 70kg 起步，目标 65kg，当前 67.5kg => 50%
        assertEquals(0.5f, WeightCalculator.goalProgress(70_000, 67_500, 65_000), 0.0001f)
        assertEquals(0f, WeightCalculator.goalProgress(70_000, 70_000, 65_000), 0.0001f)
        assertEquals(1f, WeightCalculator.goalProgress(70_000, 65_000, 65_000), 0.0001f)
        // 反向增长不会得到负进度
        assertEquals(0f, WeightCalculator.goalProgress(70_000, 72_000, 65_000), 0.0001f)
        // 起点即目标时视为已达成
        assertEquals(1f, WeightCalculator.goalProgress(70_000, 70_000, 70_000), 0.0001f)
    }

    private fun at(year: Int, month: Int, day: Int, hour: Int): Long =
        LocalDate.of(year, month, day)
            .atTime(hour, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
}
