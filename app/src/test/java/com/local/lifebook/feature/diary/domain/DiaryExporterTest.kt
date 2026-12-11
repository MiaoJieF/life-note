package com.local.lifebook.feature.diary.domain

import com.local.lifebook.core.database.entity.DiaryEntity
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiaryExporterTest {

    private fun day(year: Int, month: Int, day: Int): Long =
        LocalDate.of(year, month, day).toEpochDay()

    @Test
    fun monthlyOnlyIncludesSelectedMonthSortedByDate() {
        val entries = listOf(
            DiaryEntity(
                id = 1,
                date = day(2025, 6, 12),
                title = "第二篇",
                content = "下午散步",
                mood = 4,
                weather = 1,
                tags = "生活,运动",
            ),
            DiaryEntity(
                id = 2,
                date = day(2025, 6, 10),
                title = "第一篇",
                content = "早上读书",
                tags = "阅读",
            ),
            DiaryEntity(
                id = 3,
                date = day(2025, 7, 1),
                title = "下个月",
                content = "不应出现",
            ),
        )

        val markdown = DiaryExporter.buildMonthly(YearMonth.of(2025, 6), entries)

        assertTrue(markdown.startsWith("# 日记 · 2025年6月"))
        assertFalse(markdown.contains("下个月"))
        assertTrue(markdown.indexOf("第一篇") < markdown.indexOf("第二篇"))
        assertTrue(markdown.contains("早上读书"))
        assertTrue(markdown.contains("心情：不错"))
        assertTrue(markdown.contains("天气：晴"))
        assertTrue(markdown.contains("#生活 #运动"))
        assertTrue(markdown.contains("---"))
    }

    @Test
    fun fileNameIsStableAndSafe() {
        assertEquals("日记_2025-06.md", DiaryExporter.fileName(YearMonth.of(2025, 6)))
        assertEquals("日记_2025-12.md", DiaryExporter.fileName(YearMonth.of(2025, 12)))
    }

    @Test
    fun tagsAreDeduplicatedAndTrimmed() {
        assertEquals(listOf("旅行", "家人"), DiaryMeta.parseTags(" 旅行, 家人，旅行 "))
    }
}
