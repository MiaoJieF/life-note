package com.local.lifebook

import com.local.lifebook.feature.habit.HabitColors
import org.junit.Assert.assertEquals
import org.junit.Test

class HabitEditDesignTest {

    @Test
    fun habitPalette_hasSixDistinctTones() {
        assertEquals(6, HabitColors.palette.size)
        assertEquals(6, HabitColors.palette.distinct().size)
    }

    @Test
    fun habitFollowTheme_isZeroAndNeverRemapped() {
        assertEquals(0, HabitColors.FOLLOW_THEME)
        assertEquals(0, HabitColors.normalize(0))
        assertEquals(0, HabitColors.normalize(HabitColors.FOLLOW_THEME))
    }

    @Test
    fun habitPalette_mapsLegacySaturatedColorsToNewSwatches() {
        val legacy = listOf(
            0xFF2E6F63.toInt(),
            0xFFB4602D.toInt(),
            0xFFC62828.toInt(),
            0xFF1565C0.toInt(),
            0xFF6A1B9A.toInt(),
            0xFF00838F.toInt(),
        )
        legacy.forEachIndexed { index, old ->
            assertEquals(HabitColors.swatches[index].argb, HabitColors.normalize(old))
        }
        HabitColors.palette.forEach { assertEquals(it, HabitColors.normalize(it)) }
    }

    @Test
    fun habitPalette_mapsEarlyDemoMaterialColors() {
        // 早期演示数据里的 5 个 Material 高饱和色
        assertEquals(HabitColors.palette[3], HabitColors.normalize(0xFF29B6F6.toInt()))
        assertEquals(HabitColors.palette[3], HabitColors.normalize(0xFF5C6BC0.toInt()))
        assertEquals(HabitColors.palette[5], HabitColors.normalize(0xFF26A69A.toInt()))
        assertEquals(HabitColors.palette[2], HabitColors.normalize(0xFFEF5350.toInt()))
        assertEquals(HabitColors.palette[4], HabitColors.normalize(0xFFAB47BC.toInt()))
    }

    @Test
    fun habitPalette_convergesUnknownSaturatedColorsByHue() {
        assertEquals(HabitColors.palette[0], HabitColors.normalize(0xFF00C853.toInt()))
        assertEquals(HabitColors.palette[3], HabitColors.normalize(0xFF2962FF.toInt()))
        assertEquals(HabitColors.palette[4], HabitColors.normalize(0xFFE91E63.toInt()))
    }

    @Test
    fun habitPalette_keepsLowSaturationCustomColor() {
        val muted = 0xFF8A8F8C.toInt()
        assertEquals(muted, HabitColors.normalize(muted))
    }
}