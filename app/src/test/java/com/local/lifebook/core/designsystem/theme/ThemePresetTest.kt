package com.local.lifebook.core.designsystem.theme

import com.local.lifebook.core.settings.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Test

/** 主题色序号容错与新方案顺序：越界时回退默认「墨白」，避免设置文件异常时崩溃。 */
class ThemePresetTest {

    @Test
    fun clampsOutOfRangeIndexToDefault() {
        assertEquals(ThemePreset.INK_WHITE, themePresetOf(-1))
        assertEquals(ThemePreset.INK_WHITE, themePresetOf(0))
        assertEquals(ThemePreset.SEA_SALT, themePresetOf(1))
        assertEquals(ThemePreset.ORANGE_SODA, themePresetOf(5))
        assertEquals(ThemePreset.LIME_SODA, themePresetOf(6))
        assertEquals(ThemePreset.INK_WHITE, themePresetOf(99))
    }

    @Test
    fun defaultThemeIsInkWhiteAndOldPresetsAreRemoved() {
        assertEquals(0, AppSettings.DEFAULT_THEME_PRESET)
        assertEquals(ThemePreset.INK_WHITE, themePresetOf(AppSettings.DEFAULT_THEME_PRESET))
        assertEquals(AppSettings.THEME_PRESET_COUNT, ThemePreset.entries.size)
        assertEquals(
            listOf("墨白", "海盐蓝", "松烟绿", "陶砂", "奶白", "蜜橘汽水", "青柠苏打"),
            ThemePreset.entries.map { it.label },
        )
    }
}
