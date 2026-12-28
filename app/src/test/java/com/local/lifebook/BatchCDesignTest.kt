package com.local.lifebook

import com.local.lifebook.core.designsystem.icon.LifeBookIcons
import com.local.lifebook.feature.home.domain.HomeLayout
import com.local.lifebook.feature.home.domain.HomeModule
import com.local.lifebook.feature.ledger.component.CategoryPalette
import com.local.lifebook.feature.ledger.component.normalizeCategoryColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BatchCDesignTest {

    @Test
    fun homeLayout_keepsSavedOrderAndAppendsMissingModules() {
        val layout = HomeLayout.from(
            orderedIds = listOf("ledger", "unknown-id", "todo"),
            hiddenIds = listOf("habit", "ghost"),
        )
        assertEquals(
            listOf(HomeModule.LEDGER, HomeModule.TODO, HomeModule.HABIT, HomeModule.READING),
            layout.order,
        )
        assertEquals(setOf(HomeModule.HABIT), layout.hidden)
        assertEquals(
            listOf(HomeModule.LEDGER, HomeModule.TODO, HomeModule.READING),
            layout.visibleOrder,
        )
    }

    @Test
    fun homeLayout_ignoresLegacyMomentsModuleFromOldSettings() {
        val layout = HomeLayout.from(
            orderedIds = listOf("todo", "habit", "moments", "ledger", "reading"),
            hiddenIds = listOf("moments"),
        )
        assertEquals(
            listOf(HomeModule.TODO, HomeModule.HABIT, HomeModule.LEDGER, HomeModule.READING),
            layout.order,
        )
        assertEquals(emptySet<HomeModule>(), layout.hidden)
    }

    @Test
    fun homeLayout_defaultsToAllModulesVisible() {
        val layout = HomeLayout.from(emptyList(), emptyList())
        assertEquals(HomeModule.entries.toList(), layout.order)
        assertEquals(HomeModule.entries.toList(), layout.visibleOrder)
    }

    @Test
    fun categoryPalette_hasEightDistinctTones() {
        assertEquals(8, CategoryPalette.size)
        assertEquals(8, CategoryPalette.distinct().size)
        // 已是色板内的颜色保持不变
        CategoryPalette.forEach { assertEquals(it, normalizeCategoryColor(it)) }
    }

    @Test
    fun categoryPalette_mapsLegacyAndDemoColorsToNearestTone() {
        assertEquals(CategoryPalette[0], normalizeCategoryColor(0xFFEF6C00.toInt()))
        assertEquals(CategoryPalette[1], normalizeCategoryColor(0xFFD84315.toInt()))
        assertEquals(CategoryPalette[2], normalizeCategoryColor(0xFF2E7D32.toInt()))
        assertEquals(CategoryPalette[3], normalizeCategoryColor(0xFF00838F.toInt()))
        assertEquals(CategoryPalette[4], normalizeCategoryColor(0xFF1565C0.toInt()))
        assertEquals(CategoryPalette[5], normalizeCategoryColor(0xFF6A1B9A.toInt()))
        assertEquals(CategoryPalette[6], normalizeCategoryColor(0xFFAD1457.toInt()))
        assertEquals(CategoryPalette[7], normalizeCategoryColor(0xFF546E7A.toInt()))
        // 旧种子中的二级分类/演示分类色
        assertEquals(CategoryPalette[6], normalizeCategoryColor(0xFFEC407A.toInt()))
        assertEquals(CategoryPalette[4], normalizeCategoryColor(0xFF1E88E5.toInt()))
        assertEquals(CategoryPalette[1], normalizeCategoryColor(0xFFFB8C00.toInt()))
    }

    @Test
    fun categoryPalette_convergesUnknownSaturatedColorsByHue() {
        // 鲜绿 -> 苔绿；纯蓝 -> 雾蓝；纯品红 -> 豆沙
        assertEquals(CategoryPalette[2], normalizeCategoryColor(0xFF00C853.toInt()))
        assertEquals(CategoryPalette[4], normalizeCategoryColor(0xFF2962FF.toInt()))
        assertEquals(CategoryPalette[6], normalizeCategoryColor(0xFFE91E63.toInt()))
    }

    @Test
    fun categoryPalette_keepsLowSaturationCustomColor() {
        val muted = 0xFF8A8F8C.toInt()
        assertEquals(muted, normalizeCategoryColor(muted))
    }

    @Test
    fun icons_resolveNewKeysAndLegacyEmoji() {
        assertNotNull(LifeBookIcons.habitIcon("run"))
        assertNotNull(LifeBookIcons.habitIcon("🏃"))
        assertNotNull(LifeBookIcons.habitIcon("❓"))
        assertNull(LifeBookIcons.habitIcon(""))

        assertNotNull(LifeBookIcons.anniversaryIcon("travel"))
        assertNotNull(LifeBookIcons.anniversaryIcon("✈️"))
        assertNotNull(LifeBookIcons.anniversaryIcon("🎓"))
        assertNull(LifeBookIcons.anniversaryIcon(""))
    }
}