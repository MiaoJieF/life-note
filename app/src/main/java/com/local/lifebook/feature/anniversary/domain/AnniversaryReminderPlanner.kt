package com.local.lifebook.feature.anniversary.domain

import com.local.lifebook.core.database.entity.AnniversaryEntity
import com.local.lifebook.core.model.RepeatType
import java.time.Instant
import java.time.ZoneId

/**
 * 纪念日提醒时间计算。remindDaysBefore 为逗号分隔的提前天数（0 表示当天），
 * remindTime 为一天中的分钟数。全部为纯函数，便于单元测试与广播接收器复用。
 */
object AnniversaryReminderPlanner {

    /** 解析 "0,1,3,7" 形式的提前天数，去重排序并过滤非法值。 */
    fun parseDaysBefore(raw: String): List<Int> =
        raw.split(',')
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 0..365 }
            .distinct()
            .sorted()

    /** 提前天数的中文说明。 */
    fun dayOffsetLabel(offset: Int): String = when (offset) {
        0 -> "当天"
        else -> "提前${offset}天"
    }

    /**
     * 计算严格晚于 [afterMillis] 的下一次提醒时刻；没有配置提醒或不再重复时返回 null。
     * 会检查当前及后续最多 6 个周期，避免提醒时间已过却仍返回过去时刻。
     */
    fun nextTriggerMillis(
        entity: AnniversaryEntity,
        afterMillis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Long? {
        val minuteOfDay = entity.remindTime ?: return null
        val offsets = parseDaysBefore(entity.remindDaysBefore)
        if (offsets.isEmpty()) return null

        var referenceDate = Instant.ofEpochMilli(afterMillis).atZone(zone).toLocalDate()
        repeat(6) {
            val occurrence = AnniversaryDateCalculator.occurrenceOf(entity, referenceDate).date
            // 提前天数越大，提醒日期越早；倒序遍历才能返回「最近一次」未过的提醒
            offsets.asReversed().forEach { offset ->
                val triggerDate = occurrence.minusDays(offset.toLong())
                val trigger = triggerDate
                    .atTime(minuteOfDay / 60, minuteOfDay % 60)
                    .atZone(zone)
                    .toInstant()
                    .toEpochMilli()
                if (trigger > afterMillis) return trigger
            }
            if (entity.repeatType == RepeatType.NONE) return null
            referenceDate = occurrence.plusDays(1)
        }
        return null
    }
}
