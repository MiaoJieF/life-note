package com.local.lifebook.feature.schedule.domain

import com.local.lifebook.core.database.entity.ScheduleEntity
import com.local.lifebook.core.model.RepeatRule
import com.local.lifebook.core.model.RepeatType
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleRecurrenceTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    private fun at(year: Int, month: Int, day: Int, hour: Int = 0, minute: Int = 0): Long =
        LocalDateTime.of(year, month, day, hour, minute)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()

    @Test
    fun singleSchedule_appearsOnlyInsideRange() {
        val schedule = ScheduleEntity(
            title = "体检",
            startAt = at(2025, 6, 10, 9),
            endAt = at(2025, 6, 10, 10),
        )
        val inRange = ScheduleRecurrence.occurrencesInRange(
            schedule,
            at(2025, 6, 1),
            at(2025, 7, 1),
            zone,
        )
        assertEquals(1, inRange.size)
        assertEquals(at(2025, 6, 10, 9), inRange.first().startAt)

        assertTrue(
            ScheduleRecurrence.occurrencesInRange(
                schedule,
                at(2025, 6, 11),
                at(2025, 7, 1),
                zone,
            ).isEmpty(),
        )
    }

    @Test
    fun dailyExpandsEveryDay() {
        val schedule = ScheduleEntity(
            title = "晨跑",
            startAt = at(2025, 6, 1, 7),
            repeatRule = RepeatRule(type = RepeatType.DAILY),
        )
        val occurrences = ScheduleRecurrence.occurrencesInRange(
            schedule,
            at(2025, 6, 1),
            at(2025, 6, 4),
            zone,
        )
        assertEquals(3, occurrences.size)
        assertEquals(
            listOf(at(2025, 6, 1, 7), at(2025, 6, 2, 7), at(2025, 6, 3, 7)),
            occurrences.map { it.startAt },
        )
    }

    @Test
    fun weeklyUsesMask() {
        // 2025-06-02 是周一，只选周三（bit 2）
        val schedule = ScheduleEntity(
            title = "例会",
            startAt = at(2025, 6, 2, 10),
            repeatRule = RepeatRule.weekly(1 shl 2),
        )
        val occurrences = ScheduleRecurrence.occurrencesInRange(
            schedule,
            at(2025, 6, 3),
            at(2025, 6, 10),
            zone,
        )
        assertEquals(1, occurrences.size)
        assertEquals(at(2025, 6, 4, 10), occurrences.first().startAt)
    }

    @Test
    fun monthlyClampsToLastDay() {
        val schedule = ScheduleEntity(
            title = "还款",
            startAt = at(2025, 1, 31, 8),
            repeatRule = RepeatRule.monthly(31),
        )
        val occurrences = ScheduleRecurrence.occurrencesInRange(
            schedule,
            at(2025, 2, 1),
            at(2025, 3, 1),
            zone,
        )
        assertEquals(1, occurrences.size)
        assertEquals(at(2025, 2, 28, 8), occurrences.first().startAt)
    }

    @Test
    fun yearlyHandlesLeapDay() {
        val schedule = ScheduleEntity(
            title = "生日",
            startAt = at(2024, 2, 29, 9),
            repeatRule = RepeatRule.yearly(2, 29),
        )
        val occurrences = ScheduleRecurrence.occurrencesInRange(
            schedule,
            at(2025, 1, 1),
            at(2026, 1, 1),
            zone,
        )
        assertEquals(1, occurrences.size)
        assertEquals(at(2025, 2, 28, 9), occurrences.first().startAt)
    }

    @Test
    fun allDayWithoutEndCoversOneDay() {
        val schedule = ScheduleEntity(
            title = "出差",
            startAt = at(2025, 6, 10),
            allDay = true,
        )
        val occurrence = ScheduleRecurrence.occurrencesInRange(
            schedule,
            at(2025, 6, 10),
            at(2025, 6, 11),
            zone,
        ).single()
        assertEquals(24L * 60L * 60L * 1000L, occurrence.durationMillis)
    }

    @Test
    fun reminderUsesLeadMinutes() {
        val schedule = ScheduleEntity(
            title = "开会",
            startAt = at(2025, 6, 10, 9),
            remindMinutes = 15,
        )
        assertEquals(
            at(2025, 6, 10, 8, 45),
            ScheduleReminderPlanner.nextTriggerMillis(schedule, at(2025, 6, 10, 8), zone),
        )
        assertNull(
            ScheduleReminderPlanner.nextTriggerMillis(schedule, at(2025, 6, 10, 8, 50), zone),
        )
    }

    @Test
    fun reminderDisabledAndRepeatsRoll() {
        val disabled = ScheduleEntity(
            title = "不提醒",
            startAt = at(2025, 6, 10, 9),
            remindMinutes = -1,
        )
        assertNull(
            ScheduleReminderPlanner.nextTriggerMillis(disabled, at(2025, 6, 10, 8), zone),
        )

        val daily = ScheduleEntity(
            title = "晨会",
            startAt = at(2025, 6, 10, 9),
            remindMinutes = 0,
            repeatRule = RepeatRule(type = RepeatType.DAILY),
        )
        assertEquals(
            at(2025, 6, 11, 9),
            ScheduleReminderPlanner.nextTriggerMillis(daily, at(2025, 6, 10, 9, 30), zone),
        )
    }
}
