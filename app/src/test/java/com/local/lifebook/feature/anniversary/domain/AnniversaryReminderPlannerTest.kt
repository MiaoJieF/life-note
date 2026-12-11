package com.local.lifebook.feature.anniversary.domain

import com.local.lifebook.core.database.entity.AnniversaryEntity
import com.local.lifebook.core.model.RepeatType
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 提醒时间计算：提前天数解析、最近提醒选择、跨年滚动与不重复终止。 */
class AnniversaryReminderPlannerTest {

    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")

    private fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun local(millis: Long): LocalDateTime =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDateTime()

    private fun entity(
        repeat: RepeatType = RepeatType.YEARLY,
        remindDays: String = "0,1,3,7",
        remindTime: Int? = 540,
    ) = AnniversaryEntity(
        title = "生日",
        targetDate = LocalDate.of(1990, 5, 20).toEpochDay(),
        repeatType = repeat,
        remindDaysBefore = remindDays,
        remindTime = remindTime,
    )

    @Test
    fun parseDaysBefore_deduplicatesAndSorts() {
        assertEquals(listOf(0, 1, 3, 7), AnniversaryReminderPlanner.parseDaysBefore("7,1,3,1,0"))
        assertEquals(emptyList<Int>(), AnniversaryReminderPlanner.parseDaysBefore(""))
        assertEquals(listOf(2), AnniversaryReminderPlanner.parseDaysBefore("abc,2,-3,999"))
    }

    @Test
    fun picksEarliestUpcomingTrigger() {
        val next = AnniversaryReminderPlanner.nextTriggerMillis(
            entity(),
            millis(2026, 1, 1, 10, 0),
            zone,
        )!!
        // 提前 7 天的提醒最早到期
        assertEquals(LocalDateTime.of(2026, 5, 13, 9, 0), local(next))
    }

    @Test
    fun usesSameDayReminderWhenEarlierOffsetsPassed() {
        val next = AnniversaryReminderPlanner.nextTriggerMillis(
            entity(),
            millis(2026, 5, 19, 10, 0),
            zone,
        )!!
        assertEquals(LocalDateTime.of(2026, 5, 20, 9, 0), local(next))
    }

    @Test
    fun rollsToNextYearAfterAllOffsetsPassed() {
        val next = AnniversaryReminderPlanner.nextTriggerMillis(
            entity(),
            millis(2026, 5, 20, 10, 0),
            zone,
        )!!
        assertEquals(LocalDateTime.of(2027, 5, 13, 9, 0), local(next))
    }

    @Test
    fun noRepeat_returnsNullAfterEventPassed() {
        val next = AnniversaryReminderPlanner.nextTriggerMillis(
            entity(repeat = RepeatType.NONE, remindDays = "0"),
            millis(2026, 6, 1, 10, 0),
            zone,
        )
        assertNull(next)
    }

    @Test
    fun noReminderConfigured_returnsNull() {
        assertNull(
            AnniversaryReminderPlanner.nextTriggerMillis(
                entity(remindDays = ""),
                millis(2026, 1, 1, 10, 0),
                zone,
            ),
        )
        assertNull(
            AnniversaryReminderPlanner.nextTriggerMillis(
                entity(remindTime = null),
                millis(2026, 1, 1, 10, 0),
                zone,
            ),
        )
    }
}
