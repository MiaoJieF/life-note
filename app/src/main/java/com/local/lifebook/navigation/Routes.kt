package com.local.lifebook.navigation

import kotlinx.serialization.Serializable

/**
 * 类型安全路由：每个页面一个 @Serializable 路由对象，
 * 由 Navigation Compose 的序列化路由机制负责参数传递。
 */

@Serializable
data object HomeRoute

@Serializable
data object LedgerRoute

@Serializable
data object HabitRoute

@Serializable
data object FocusRoute

@Serializable
data object ReadingRoute

/** 我的：待办、日程、纪念日、日记、体重、专注与数据入口 */
@Serializable
data object MeRoute

/** 纪念日列表，从我的页进入 */
@Serializable
data object AnniversaryRoute

/** 新建/编辑纪念日，anniversaryId 为 0 表示新建 */
@Serializable
data class AnniversaryEditRoute(val anniversaryId: Long = 0L)

/** 新建/编辑习惯，habitId 为 0 表示新建 */
@Serializable
data class HabitEditRoute(val habitId: Long = 0L)

/** 习惯统计与热力图 */
@Serializable
data class HabitStatsRoute(val habitId: Long)

/** 书籍详情（摘录流） */
@Serializable
data class ReadingBookRoute(val bookId: Long)

/** 新建/编辑书籍，bookId 为 0 表示新建 */
@Serializable
data class ReadingBookEditRoute(val bookId: Long = 0L)

/** 新建/编辑摘录，excerptId 为 0 表示新建；bookId 为 0 表示稍后在编辑页选择或新建来源 */
@Serializable
data class ReadingExcerptEditRoute(
    val bookId: Long = 0L,
    val excerptId: Long = 0L,
)

/** 来源管理：改名、删除来源（书籍） */
@Serializable
data object ReadingSourcesRoute

/** 待办清单列表 */
@Serializable
data object TodoRoute

/** 新建/编辑任务，todoId 为 0 表示新建；listId 为新建时的默认清单 */
@Serializable
data class TodoEditRoute(
    val todoId: Long = 0L,
    val listId: Long = 0L,
)

/** 日程列表（月视图 + 日视图） */
@Serializable
data object ScheduleRoute

/** 新建/编辑日程，scheduleId 为 0 表示新建；dateEpochDay 为新建时的默认日期 */
@Serializable
data class ScheduleEditRoute(
    val scheduleId: Long = 0L,
    val dateEpochDay: Long = 0L,
)

/** 日记列表 */
@Serializable
data object DiaryRoute

/** 新建/编辑日记，diaryId 为 0 表示新建；dateEpochDay 为新建时的默认日期 */
@Serializable
data class DiaryEditRoute(
    val diaryId: Long = 0L,
    val dateEpochDay: Long = 0L,
)

/** 全局搜索：跨待办、日程、日记、纪念日与读书检索 */
@Serializable
data object SearchRoute

/** 设置：外观、提醒、专注默认参数与数据入口 */
@Serializable
data object SettingsRoute

/** 备份与恢复 */
@Serializable
data object BackupRoute

/** 全局统计 */
@Serializable
data object StatsRoute

/** 体重记录：趋势、BMI 与目标进度 */
@Serializable
data object WeightRoute
