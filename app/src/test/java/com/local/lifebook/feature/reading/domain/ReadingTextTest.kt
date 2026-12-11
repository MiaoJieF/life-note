package com.local.lifebook.feature.reading.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 原文清洗、检索词与高亮区间。 */
class ReadingTextTest {

    @Test
    fun clean_removesEdgeBlankLinesAndTrailingSpaces() {
        val raw = "\r\n\r\n第一段  \r\n第二段\r\n   \r\n第三段\t\r\n\r\n"
        assertEquals("第一段\n第二段\n\n第三段", ExcerptTextSanitizer.clean(raw))
    }

    @Test
    fun clean_keepsInnerContentAndIndent() {
        val raw = "\n  缩进行\n正文\n\n"
        assertEquals("  缩进行\n正文", ExcerptTextSanitizer.clean(raw))
    }

    @Test
    fun clean_blankInput_returnsEmpty() {
        assertEquals("", ExcerptTextSanitizer.clean(" \n\r\n  \n"))
    }

    @Test
    fun maxLengthBoundary() {
        assertTrue(!ExcerptTextSanitizer.isTooLong("字".repeat(20_000)))
        assertTrue(ExcerptTextSanitizer.isTooLong("字".repeat(20_001)))
    }

    @Test
    fun ftsQuery_englishUsesQuotedPrefixTokens() {
        assertEquals("\"deep\"* AND \"work\"*", ExcerptSearch.toFtsQuery("  deep   work "))
    }

    @Test
    fun ftsQuery_chineseReturnsNullForLikeFallback() {
        assertNull(ExcerptSearch.toFtsQuery("专注"))
        assertNull(ExcerptSearch.toFtsQuery("deep 工作"))
        assertNull(ExcerptSearch.toFtsQuery("   "))
    }

    @Test
    fun likePattern_escapesWildcards() {
        assertEquals("50\\%\\_off\\\\", ExcerptSearch.likePattern(" 50%_off\\ "))
    }

    @Test
    fun highlight_findsAllCaseInsensitiveOccurrences() {
        assertEquals(
            listOf(0..4, 6..10, 12..16),
            HighlightRanges.find("Focus focus FOCUS", "focus"),
        )
    }

    @Test
    fun highlight_emptyQuery_returnsNoRanges() {
        assertEquals(emptyList<IntRange>(), HighlightRanges.find("正文", "  "))
    }

    @Test
    fun tags_parseAndJoinNormalize() {
        assertEquals(
            listOf("读书", "方法"),
            ReadingTags.parse(" 读书，方法; 读书 ；"),
        )
        assertEquals("读书,方法", ReadingTags.join(listOf(" 读书 ", "方法", "读书", "")))
    }
}
