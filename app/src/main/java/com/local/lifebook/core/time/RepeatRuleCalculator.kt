package com.local.lifebook.core.time

import com.local.lifebook.core.model.RepeatRule
import com.local.lifebook.core.model.RepeatType
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/**
 * 根据重复规则计算「下一次」发生时刻，严格晚于传入时刻。
 * 供周期账单与纪念日共用；规则无有效参数时返回 null，由调用方停止推进。
 */
object RepeatRuleCalculator {

    fun nextOccurrence(
        fromMillis: Long,
        rule: RepeatRule,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Long? {
        val from = Instant.ofEpochMilli(fromMillis).atZone(zone)
        val next = when (rule.type) {
            RepeatType.NONE -> return null

            RepeatType.DAILY -> from.plusDays(1)

            RepeatType.EVERY_N_DAYS -> {
                val n = rule.everyNDays
                if (n <= 0) return null
                from.plusDays(n.toLong())
            }

            RepeatType.WEEKLY -> {
                val mask = if (rule.weekdaysMask == 0) 1 else rule.weekdaysMask
                var candidate = from.plusDays(1)
                var guard = 0
                while (guard < 7 && (mask and (1 shl (candidate.dayOfWeek.value - 1))) == 0) {
                    candidate = candidate.plusDays(1)
                    guard++
                }
                if ((mask and (1 shl (candidate.dayOfWeek.value - 1))) == 0) return null
                candidate
            }

            RepeatType.MONTHLY -> {
                val day = rule.dayOfMonth.takeIf { it in 1..31 } ?: from.dayOfMonth
                val target = YearMonth.from(from).plusMonths(1)
                target.atDay(day.coerceAtMost(target.lengthOfMonth()))
                    .atTime(from.toLocalTime())
                    .atZone(zone)
            }

            RepeatType.YEARLY -> {
                val month = rule.month.takeIf { it in 1..12 } ?: from.monthValue
                val day = rule.day.takeIf { it in 1..31 } ?: from.dayOfMonth
                val target = YearMonth.of(from.year + 1, month)
                target.atDay(day.coerceAtMost(target.lengthOfMonth()))
                    .atTime(from.toLocalTime())
                    .atZone(zone)
            }
        }
        return next.toInstant().toEpochMilli()
    }
}
