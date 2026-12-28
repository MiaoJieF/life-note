package com.local.lifebook.core.settings

import kotlinx.serialization.Serializable

/** 深色模式策略 */
@Serializable
enum class DarkModePreference { SYSTEM, LIGHT, DARK }

/** 冷启动后直接进入的一级页面，对应底部导航的 5 个 Tab；默认「今日」 */
@Serializable
enum class LaunchTab(val label: String) {
    TODAY("今日"),
    LEDGER("记账"),
    HABIT("习惯"),
    READING("摘录"),
    ME("我的"),
}

/** 今日页模块默认顺序，与 HomeModule 枚举 id 对应；新增模块时追加在末尾即可 */
val DefaultHomeModuleOrder: List<String> = listOf("todo", "habit", "ledger", "reading")

/**
 * 全局设置快照。所有字段都有明确默认值，首次启动即为可用状态。
 */
@Serializable
data class AppSettings(
    /** 主题色预设序号，对应 ThemePreset；默认「墨白」 */
    val themePreset: Int = DEFAULT_THEME_PRESET,
    val darkMode: DarkModePreference = DarkModePreference.SYSTEM,
    /** Android 12+ 动态取色 */
    val dynamicColor: Boolean = false,
    /** 旧书架首页网格展示开关（保留兼容，摘录页已改用双视图） */
    val readingGridMode: Boolean = true,
    /** 摘录页使用「按书籍」视图；默认按时间，记住上次选择 */
    val excerptByBook: Boolean = false,
    /** 首页模块展示顺序（模块 id 列表），默认：待办、习惯、纪念日与专注、收支、在读 */
    val homeModuleOrder: List<String> = DefaultHomeModuleOrder,
    /** 首页被隐藏的模块 id 列表 */
    val homeHiddenModules: List<String> = emptyList(),
    /** 点击按钮时播放系统点击音 */
    val buttonSoundEnabled: Boolean = true,
    /** 点击按钮时轻震反馈 */
    val buttonHapticEnabled: Boolean = true,
    val autoBackupEnabled: Boolean = true,
    /** SAF 备份目录的持久化 URI，未选择时为 null */
    val backupFolderUri: String? = null,
    /** 自动备份间隔（小时） */
    val backupIntervalHours: Int = 24,
    val notificationsEnabled: Boolean = true,
    /** 首次启动是否已经展示过通知授权说明，避免每次启动重复打扰 */
    val notificationPromptShown: Boolean = false,
    /** 允许补卡的天数窗口，默认 7 天 */
    val makeupWindowDays: Int = 7,
    /** 新建事项的默认提前提醒分钟数 */
    val defaultRemindMinutes: Int = 0,
    /** 是否已引导过精确闹钟授权，避免反复打扰 */
    val preciseAlarmPrompted: Boolean = false,
    /** 专注默认时长（分钟） */
    val focusDurationMinutes: Int = 25,
    /** 短休时长（分钟） */
    val shortBreakMinutes: Int = 5,
    /** 长休时长（分钟） */
    val longBreakMinutes: Int = 15,
    /** 每几个番茄进入长休 */
    val pomodorosBeforeLongBreak: Int = 4,
    /** 专注结束后是否自动开始休息 */
    val autoStartBreak: Boolean = false,
    /** 专注时是否保持屏幕常亮 */
    val focusKeepScreenOn: Boolean = true,
    /** 专注完成是否震动 */
    val focusVibrate: Boolean = true,
    /** 默认白噪音：SILENCE / WHITE / PINK / BROWN */
    val focusNoise: String = "SILENCE",
    /** 体重展示单位：kg / jin（1 斤 = 0.5kg），存储始终为千克 */
    val weightUnit: String = "kg",
    /** 身高（厘米），用于计算 BMI；未填写为 null */
    val heightCm: Int? = null,
    /** 目标体重，单位克；未设置为 null */
    val targetWeightGram: Int? = null,
    /** 冷启动进入的一级页面；旧备份缺少该字段时按「今日」处理 */
    val launchTab: LaunchTab = LaunchTab.TODAY,
) {
    companion object {
        /**
         * 默认主题「墨白」的序号，对应 ThemePreset.INK_WHITE。
         * 预设只能追加，序号与枚举顺序保持一致。
         */
        const val DEFAULT_THEME_PRESET = 0

        /** 当前可用的主题预设数量，用于读取设置时约束序号范围 */
        const val THEME_PRESET_COUNT = 7
    }
}
