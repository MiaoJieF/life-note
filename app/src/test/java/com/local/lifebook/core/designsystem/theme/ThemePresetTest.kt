package com.local.lifebook.core.designsystem.theme

import org.junit.Assert.assertEquals
import org.junit.Test

/** 主题色序号容错：越界时回退到首尾预设，避免设置文件被外部修改后崩溃。 */
class ThemePresetTest {

    @Test
    fun clampsOutOfRangeIndex() {
        assertEquals(ThemePreset.TEAL, themePresetOf(-1))
        assertEquals(ThemePreset.TEAL, themePresetOf(0))
        assertEquals(ThemePreset.INDIGO, themePresetOf(1))
        assertEquals(ThemePreset.BLUE_WHITE, themePresetOf(5))
        assertEquals(ThemePreset.BLUE_WHITE, themePresetOf(99))
    }
}
