package com.local.lifebook.core.util

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

/**
 * 金额换算：内部一律使用 Long 存「分」，仅在展示与输入边界转换。
 * 不使用 DecimalFormat，避免设备区域设置导致千分位/小数点不一致。
 */
object MoneyFormatter {

    private const val SYMBOL = "¥"

    /** 1234567 → ¥12,345.67；负数 → -¥12,345.67 */
    fun format(cents: Long): String {
        val negative = cents < 0
        val absCents = abs(cents)
        val yuan = absCents / 100
        val fen = (absCents % 100).toInt()
        val grouped = groupThousands(yuan)
        val body = "$grouped.${fen.toString().padStart(2, '0')}"
        return (if (negative) "-" else "") + SYMBOL + body
    }

    /**
     * 概览用的紧凑格式：整元省略 .00（如 ¥9,493），有角分时保留两位（如 ¥9,493.50）。
     * 只用于卡片摘要，流水明细仍使用 [format]。
     */
    fun formatShort(cents: Long): String {
        val negative = cents < 0
        val absCents = abs(cents)
        val yuan = absCents / 100
        val fen = (absCents % 100).toInt()
        val grouped = groupThousands(yuan)
        val body = if (fen == 0) grouped else "$grouped.${fen.toString().padStart(2, '0')}"
        return (if (negative) "-" else "") + SYMBOL + body
    }

    /** 不带货币符号，用于输入框回填：1234567 → 12345.67 */
    fun plain(cents: Long): String {
        val negative = cents < 0
        val absCents = abs(cents)
        val yuan = absCents / 100
        val fen = (absCents % 100).toInt()
        val body = if (fen == 0) {
            yuan.toString()
        } else {
            "$yuan.${fen.toString().padStart(2, '0').trimEnd('0')}"
        }
        return (if (negative) "-" else "") + body
    }

    /**
     * 解析用户输入的元为分。空串、非数字、负数一律返回 null；
     * 超过两位小数按四舍五入处理。
     */
    fun parseToCents(input: String): Long? {
        val text = input.trim().replace(",", "")
        if (text.isEmpty()) return null
        val value = text.toBigDecimalOrNull() ?: return null
        if (value < BigDecimal.ZERO) return null
        return runCatching {
            value.setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact()
        }.getOrNull()
    }

    /**
     * 解析「加减算式」为分，供记账键盘的 + / - 使用。
     * 支持连续加减与最多两位小数；表达式不完整、含非法字符或结果为负时返回 null。
     * 例："12+5.5-2" → 1550
     */
    fun parseExpressionToCents(input: String): Long? {
        val text = input.trim().replace(",", "")
        if (text.isEmpty()) return null
        if (text.last() in "+-.") return null
        var total = BigDecimal.ZERO
        var sign = BigDecimal.ONE
        val number = StringBuilder()
        text.forEach { ch ->
            when (ch) {
                '+', '-' -> {
                    val value = number.toString().toBigDecimalOrNull() ?: return null
                    total = total.add(value.multiply(sign))
                    number.clear()
                    sign = if (ch == '-') BigDecimal.ONE.negate() else BigDecimal.ONE
                }

                '.', in '0'..'9' -> number.append(ch)
                else -> return null
            }
        }
        val last = number.toString().toBigDecimalOrNull() ?: return null
        total = total.add(last.multiply(sign))
        if (total < BigDecimal.ZERO) return null
        return runCatching {
            total.setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact()
        }.getOrNull()
    }

    private fun groupThousands(value: Long): String {
        val raw = value.toString()
        return raw.reversed().chunked(3).joinToString(",").reversed()
    }
}
