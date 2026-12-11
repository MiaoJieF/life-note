package com.local.lifebook.core.model

import kotlinx.serialization.Serializable

/**
 * 重复规则：不放完整 RRULE，只保留枚举 + 必要参数。
 *
 * - NONE / DAILY：无参数
 * - WEEKLY：使用 [weekdaysMask]，位 0 表示周一，位 6 表示周日
 * - MONTHLY：使用 [dayOfMonth]（1..31，遇到不存在的日期按当月最后一天处理）
 * - YEARLY：使用 [month]（1..12）与 [day]
 * - EVERY_N_DAYS：使用 [everyNDays]
 */
@Serializable
data class RepeatRule(
    val type: RepeatType = RepeatType.NONE,
    val weekdaysMask: Int = 0,
    val dayOfMonth: Int = 0,
    val month: Int = 0,
    val day: Int = 0,
    val everyNDays: Int = 0,
) {
    companion object {
        val NONE = RepeatRule(type = RepeatType.NONE)

        fun weekly(weekdaysMask: Int) = RepeatRule(type = RepeatType.WEEKLY, weekdaysMask = weekdaysMask)

        fun monthly(dayOfMonth: Int) = RepeatRule(type = RepeatType.MONTHLY, dayOfMonth = dayOfMonth)

        fun yearly(month: Int, day: Int) = RepeatRule(type = RepeatType.YEARLY, month = month, day = day)

        fun everyNDays(n: Int) = RepeatRule(type = RepeatType.EVERY_N_DAYS, everyNDays = n)
    }
}
