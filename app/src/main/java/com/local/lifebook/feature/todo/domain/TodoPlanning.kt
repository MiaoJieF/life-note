package com.local.lifebook.feature.todo.domain

import com.local.lifebook.core.database.entity.TodoEntity
import com.local.lifebook.core.model.RepeatType
import com.local.lifebook.core.time.RepeatRuleCalculator
import com.local.lifebook.core.time.endExclusiveMillis
import com.local.lifebook.core.time.startOfDayMillis
import com.local.lifebook.core.time.toLocalDate
import com.local.lifebook.core.time.toLocalTimeText
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** 待办列表视图 */
enum class TodoRange(val label: String) {
    TODAY("今天"),
    WEEK("最近 7 天"),
    ALL("全部"),
    LIST("按清单"),
}

/**
 * 待办的时间判断全部收敛在这里，页面与 ViewModel 不直接做毫秒比较，
 * 便于单元测试覆盖「今天 / 最近 7 天 / 过期」这些边界。
 */
object TodoTimeRules {

    /** 今天或最近 7 天的时间窗口，[ALL] 与 [LIST] 不限制时间 */
    fun bounds(range: TodoRange, today: LocalDate): Pair<Long, Long>? = when (range) {
        TodoRange.TODAY -> today.startOfDayMillis() to today.endExclusiveMillis()
        TodoRange.WEEK -> today.startOfDayMillis() to today.plusDays(7).startOfDayMillis()
        TodoRange.ALL, TodoRange.LIST -> null
    }

    fun isOverdue(dueAt: Long?, completedAt: Long?, now: Long): Boolean =
        dueAt != null && completedAt == null && dueAt < now

    /** 截止时间的简短中文描述 */
    fun dueText(dueAt: Long?, zone: ZoneId = ZoneId.systemDefault()): String {
        if (dueAt == null) return "无截止时间"
        val date = dueAt.toLocalDate()
        val today = LocalDate.now(zone)
        val time = dueAt.toLocalTimeText()
        return when (date) {
            today -> "今天 $time"
            today.plusDays(1) -> "明天 $time"
            today.minusDays(1) -> "昨天 $time"
            else -> if (date.year == today.year) {
                "${date.monthValue}月${date.dayOfMonth}日 $time"
            } else {
                "${date.year}年${date.monthValue}月${date.dayOfMonth}日 $time"
            }
        }
    }
}

/**
 * 待办提醒时间计算。单次任务只提醒一次；重复任务在提醒触发后
 * 按重复规则滚动到下一次，避免同一天反复打扰。
 */
object TodoReminderPlanner {

    fun nextTriggerMillis(
        todo: TodoEntity,
        afterMillis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Long? {
        if (todo.completedAt != null) return null
        val remindAt = todo.remindAt ?: return null
        val rule = todo.repeatRule
        if (rule == null || rule.type == RepeatType.NONE) {
            return remindAt.takeIf { it > afterMillis }
        }
        if (remindAt > afterMillis) return remindAt

        // 每天 / 每 N 天可以按天数直接跳跃，避免历史任务循环几千次
        if (rule.type == RepeatType.DAILY || rule.type == RepeatType.EVERY_N_DAYS) {
            val step = when (rule.type) {
                RepeatType.DAILY -> 1L
                else -> rule.everyNDays.toLong()
            }
            if (step <= 0L) return null
            val base = Instant.ofEpochMilli(remindAt).atZone(zone)
            val target = Instant.ofEpochMilli(afterMillis).atZone(zone)
            val diffDays = ChronoUnit.DAYS.between(base.toLocalDate(), target.toLocalDate())
            var periods = (diffDays / step).coerceAtLeast(0L)
            var candidate = base.plusDays(periods * step)
            while (candidate.toInstant().toEpochMilli() <= afterMillis) {
                periods++
                candidate = base.plusDays(periods * step)
            }
            return candidate.toInstant().toEpochMilli()
        }

        var cursor = remindAt
        repeat(MAX_ROLLING) {
            val next = RepeatRuleCalculator.nextOccurrence(cursor, rule, zone) ?: return null
            if (next > afterMillis) return next
            cursor = next
        }
        return null
    }

    private const val MAX_ROLLING = 400
}
