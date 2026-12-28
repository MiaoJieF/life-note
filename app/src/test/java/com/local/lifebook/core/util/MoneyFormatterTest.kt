package com.local.lifebook.core.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyFormatterTest {

    @Test
    fun format_groupsThousandsAndKeepsTwoDecimals() {
        assertEquals("¥12,345.67", MoneyFormatter.format(1_234_567L))
    }

    @Test
    fun format_zeroAndNegative() {
        assertEquals("¥0.00", MoneyFormatter.format(0L))
        assertEquals("-¥0.50", MoneyFormatter.format(-50L))
    }

    @Test
    fun formatShort_dropsTrailingZeroDecimals() {
        assertEquals("¥9,493", MoneyFormatter.formatShort(949_300L))
        assertEquals("¥9,493.50", MoneyFormatter.formatShort(949_350L))
        assertEquals("-¥12", MoneyFormatter.formatShort(-1_200L))
    }

    @Test
    fun plain_trimsTrailingZeros() {
        assertEquals("123", MoneyFormatter.plain(12_300L))
        assertEquals("123.45", MoneyFormatter.plain(12_345L))
    }

    @Test
    fun parseToCents_roundsToTwoDecimals() {
        assertEquals(1_235L, MoneyFormatter.parseToCents("12.345"))
        assertEquals(1_234L, MoneyFormatter.parseToCents("12.344"))
        assertEquals(100L, MoneyFormatter.parseToCents("1"))
    }

    @Test
    fun parseToCents_rejectsInvalidInput() {
        assertNull(MoneyFormatter.parseToCents(""))
        assertNull(MoneyFormatter.parseToCents("-3"))
        assertNull(MoneyFormatter.parseToCents("abc"))
    }

    @Test
    fun parseExpressionToCents_supportsPlusAndMinus() {
        assertEquals(1_700L, MoneyFormatter.parseExpressionToCents("12+5"))
        assertEquals(1_000L, MoneyFormatter.parseExpressionToCents("12-2"))
        assertEquals(1_550L, MoneyFormatter.parseExpressionToCents("12+5.5-2"))
        assertEquals(1_200L, MoneyFormatter.parseExpressionToCents("12"))
    }

    @Test
    fun parseExpressionToCents_rejectsIncompleteOrNegative() {
        assertNull(MoneyFormatter.parseExpressionToCents("12+"))
        assertNull(MoneyFormatter.parseExpressionToCents("2-5"))
        assertNull(MoneyFormatter.parseExpressionToCents("abc+1"))
        assertNull(MoneyFormatter.parseExpressionToCents(""))
    }
}
