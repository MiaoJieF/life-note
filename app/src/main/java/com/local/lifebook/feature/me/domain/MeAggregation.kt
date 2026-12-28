package com.local.lifebook.feature.me.domain

import com.local.lifebook.core.database.entity.AnniversaryEntity
import com.local.lifebook.core.database.entity.DiaryEntity
import com.local.lifebook.core.database.entity.FocusSessionEntity
import com.local.lifebook.core.database.entity.ScheduleEntity
import com.local.lifebook.core.database.entity.TodoEntity
import com.local.lifebook.core.database.entity.WeightRecordEntity
import com.local.lifebook.core.model.FocusMode
import com.local.lifebook.core.time.endExclusiveMillis
import com.local.lifebook.core.time.startOfDayMillis
import com.local.lifebook.feature.anniversary.domain.AnniversaryDateCalculator
import com.local.lifebook.feature.home.domain.HomeAggregator
import com.local.lifebook.feature.schedule.domain.ScheduleRecurrence
import com.local.lifebook.feature.weight.domain.WeightCalculator
import com.local.lifebook.feature.weight.domain.WeightUnit
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** 我的页各工具卡的状态摘要，全部由本地数据实时推导，不展示假数据。 */
data class MeToolSummary(
    val todoPending: Int = 0,
    val scheduleToday: Int = 0,
    val anniversaryText: String = "还没有纪念日",
    val diaryText: String = "还没有日记",
    val weightText: String = "还没有记录",
    val focusMinutesToday: Int = 0,
    val monthlyRecords: Int = 0,
)

object MeAggregator {

    fun todoPending(todos: List<TodoEntity>): Int =
        todos.count { it.parentId == null && it.completedAt == null }

    fun todoText(pending: Int): String =
        if (pending > 0) "$pending 项待处理" else "待办已清空"

    fun scheduleToday(
        schedules: List<ScheduleEntity>,
        today: LocalDate,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Int {
        val start = today.startOfDayMillis()
        val end = today.endExclusiveMillis()
        return schedules.sumOf { schedule ->
            ScheduleRecurrence.occurrencesInRange(schedule, start, end, zone).count { occurrence ->
                if (occurrence.durationMillis > 0L) {
                    occurrence.startAt < end && occurrence.endAt > start
                } else {
                    occurrence.startAt >= start && occurrence.startAt < end
                }
            }
        }
    }

    fun scheduleText(count: Int): String =
        if (count > 0) "今天 $count 个安排" else "今天没有安排"

    fun anniversaryText(
        anniversaries: List<AnniversaryEntity>,
        today: LocalDate,
    ): String {
        val item = HomeAggregator.nearestAnniversary(anniversaries, today) ?: return "还没有纪念日"
        return when {
            item.isToday -> "就是今天 · ${item.entity.title}"
            item.countUp -> "已经 ${item.days} 天 · ${item.entity.title}"
            else -> "${item.days} 天后 · ${item.entity.title}"
        }
    }

    /** 连续写日记天数：今天已写从今天往前数；今天还没写则从昨天往前数，不打断连续记录。 */
    fun diaryStreak(diaries: List<DiaryEntity>, today: LocalDate): Int {
        if (diaries.isEmpty()) return 0
        val dates = diaries.map { LocalDate.ofEpochDay(it.date) }.toSet()
        var cursor = if (today in dates) today else today.minusDays(1)
        var streak = 0
        while (cursor in dates) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    fun diaryText(diaries: List<DiaryEntity>, today: LocalDate): String {
        if (diaries.isEmpty()) return "还没有日记"
        val streak = diaryStreak(diaries, today)
        return if (streak > 0) "已连续记录 $streak 天" else "今天还没有记录"
    }

    fun weightText(
        records: List<WeightRecordEntity>,
        unit: WeightUnit,
    ): String {
        if (records.isEmpty()) return "还没有记录"
        val ordered = records.sortedWith(
            compareByDescending<WeightRecordEntity> { it.recordedAt }.thenByDescending { it.id },
        )
        val latest = ordered.first()
        val previous = ordered.getOrNull(1) ?: return WeightCalculator.formatWithUnit(latest.weightGram, unit)
        val delta = latest.weightGram - previous.weightGram
        return "${WeightCalculator.formatWithUnit(latest.weightGram, unit)} · 较上次 ${
            WeightCalculator.formatDelta(delta, unit)
        }"
    }

    fun focusMinutesToday(sessions: List<FocusSessionEntity>): Int =
        sessions.filter { it.mode == FocusMode.FOCUS && it.completed && it.actualSeconds > 0 }
            .sumOf { it.actualSeconds } / 60

    fun focusText(minutes: Int): String =
        if (minutes > 0) "今日 $minutes 分钟" else "今日还没专注"

    /** 本月记录数：记账 + 习惯打卡 + 专注 + 摘录 + 日记，均由调用方先按本月范围过滤。 */
    fun monthlyRecordCount(
        transactions: Int,
        habitRecords: Int,
        focusSessions: Int,
        excerpts: Int,
        diaries: Int,
    ): Int = transactions + habitRecords + focusSessions + excerpts + diaries

    fun monthStartMillis(today: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Long =
        today.withDayOfMonth(1).atStartOfDay(zone).toInstant().toEpochMilli()

    fun monthEndExclusiveMillis(today: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Long =
        today.withDayOfMonth(1).plusMonths(1).atStartOfDay(zone).toInstant().toEpochMilli()

    fun isInMonth(epochMillis: Long, today: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Boolean {
        val date = Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()
        return date.year == today.year && date.monthValue == today.monthValue
    }
}