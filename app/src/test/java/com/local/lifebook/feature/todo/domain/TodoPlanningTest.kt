package com.local.lifebook.feature.todo.domain

import com.local.lifebook.core.database.entity.TodoEntity
import com.local.lifebook.core.model.RepeatRule
import com.local.lifebook.core.model.RepeatType
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TodoPlanningTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Long =
        LocalDateTime.of(year, month, day, hour, minute)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()

    @Test
    fun bounds_todayAndWeek() {
        val today = LocalDateTime.of(2025, 6, 10, 12, 0).atZone(zone).toLocalDate()
        val todayBounds = TodoTimeRules.bounds(TodoRange.TODAY, today)!!
        assertEquals(at(2025, 6, 10, 0), todayBounds.first)
        assertEquals(at(2025, 6, 11, 0), todayBounds.second)

        val weekBounds = TodoTimeRules.bounds(TodoRange.WEEK, today)!!
        assertEquals(at(2025, 6, 10, 0), weekBounds.first)
        assertEquals(at(2025, 6, 17, 0), weekBounds.second)

        assertNull(TodoTimeRules.bounds(TodoRange.ALL, today))
        assertNull(TodoTimeRules.bounds(TodoRange.LIST, today))
    }

    @Test
    fun overdue_onlyWhenUncompletedAndPast() {
        val now = at(2025, 6, 10, 12)
        assertTrue(TodoTimeRules.isOverdue(at(2025, 6, 10, 11), null, now))
        assertFalse(TodoTimeRules.isOverdue(at(2025, 6, 10, 11), 123L, now))
        assertFalse(TodoTimeRules.isOverdue(at(2025, 6, 10, 13), null, now))
        assertFalse(TodoTimeRules.isOverdue(null, null, now))
    }

    @Test
    fun planner_singleReminderOnlyOnce() {
        val todo = TodoEntity(
            listId = 1L,
            title = "交费",
            dueAt = at(2025, 6, 10, 9),
            remindAt = at(2025, 6, 10, 8, 45),
        )
        assertEquals(
            at(2025, 6, 10, 8, 45),
            TodoReminderPlanner.nextTriggerMillis(todo, at(2025, 6, 10, 8), zone),
        )
        assertNull(TodoReminderPlanner.nextTriggerMillis(todo, at(2025, 6, 10, 8, 50), zone))
        assertNull(
            TodoReminderPlanner.nextTriggerMillis(
                todo.copy(completedAt = 1L),
                at(2025, 6, 10, 8),
                zone,
            ),
        )
    }

    @Test
    fun planner_dailyRollsForward() {
        val todo = TodoEntity(
            listId = 1L,
            title = "吃药",
            dueAt = at(2025, 6, 9, 9),
            remindAt = at(2025, 6, 9, 9),
            repeatRule = RepeatRule(type = RepeatType.DAILY),
        )
        assertEquals(
            at(2025, 6, 10, 9),
            TodoReminderPlanner.nextTriggerMillis(todo, at(2025, 6, 10, 8), zone),
        )
        assertEquals(
            at(2025, 6, 11, 9),
            TodoReminderPlanner.nextTriggerMillis(todo, at(2025, 6, 10, 10), zone),
        )
    }

    @Test
    fun planner_weeklyUsesMask() {
        // 2025-06-09 是周一
        val todo = TodoEntity(
            listId = 1L,
            title = "周会",
            dueAt = at(2025, 6, 9, 9),
            remindAt = at(2025, 6, 9, 9),
            repeatRule = RepeatRule.weekly(weekdaysMask = 1),
        )
        assertEquals(
            at(2025, 6, 16, 9),
            TodoReminderPlanner.nextTriggerMillis(todo, at(2025, 6, 10, 0), zone),
        )
    }

    @Test
    fun planner_monthlyClampsToMonthEnd() {
        val todo = TodoEntity(
            listId = 1L,
            title = "月末结算",
            dueAt = at(2025, 1, 31, 9),
            remindAt = at(2025, 1, 31, 9),
            repeatRule = RepeatRule.monthly(31),
        )
        assertEquals(
            at(2025, 2, 28, 9),
            TodoReminderPlanner.nextTriggerMillis(todo, at(2025, 2, 1, 0), zone),
        )
    }

    @Test
    fun planner_everyNDays() {
        val todo = TodoEntity(
            listId = 1L,
            title = "浇花",
            dueAt = at(2025, 1, 1, 9),
            remindAt = at(2025, 1, 1, 9),
            repeatRule = RepeatRule.everyNDays(3),
        )
        assertEquals(
            at(2025, 1, 7, 9),
            TodoReminderPlanner.nextTriggerMillis(todo, at(2025, 1, 4, 10), zone),
        )
    }
}
