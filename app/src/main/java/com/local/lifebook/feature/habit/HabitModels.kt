package com.local.lifebook.feature.habit

import com.local.lifebook.core.database.entity.HabitEntity
import java.time.LocalDate

/** 补卡窗口内的一天。 */
data class HabitRecentDay(
    val date: LocalDate,
    val count: Int,
    val scheduled: Boolean,
    val isMakeup: Boolean,
)

/** 今日列表条目：习惯定义 + 今日进度 + 连续天数。 */
data class HabitTodayItem(
    val habit: HabitEntity,
    val todayCount: Int,
    val dailyTarget: Int,
    val completedToday: Boolean,
    val scheduledToday: Boolean,
    val isMakeupToday: Boolean,
    val periodLabel: String?,
    val periodCount: Int,
    val periodTarget: Int,
    val frequencyText: String,
    val currentStreak: Int,
    val recentDays: List<HabitRecentDay>,
)

data class HabitUiState(
    val items: List<HabitTodayItem> = emptyList(),
    val archivedHabits: List<HabitEntity> = emptyList(),
    val makeupWindowDays: Int = 7,
    val today: LocalDate = LocalDate.now(),
)
