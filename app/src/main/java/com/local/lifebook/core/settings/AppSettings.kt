package com.local.lifebook.core.settings

import kotlinx.serialization.Serializable

/** 深色模式策略 */
@Serializable
enum class DarkModePreference { SYSTEM, LIGHT, DARK }

/**
 * 全局设置快照。所有字段都有明确默认值，首次启动即为可用状态。
 */
@Serializable
data class AppSettings(
    /** 主题色预设序号，0..5；默认「经典蓝白」 */
    val themePreset: Int = DEFAULT_THEME_PRESET,
    val darkMode: DarkModePreference = DarkModePreference.SYSTEM,
    /** Android 12+ 动态取色 */
    val dynamicColor: Boolean = false,
    /** 书架首页使用网格展示（false 为列表） */
    val readingGridMode: Boolean = true,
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
) {
    companion object {
        /**
         * 默认主题「经典蓝白」的序号，对应 ThemePreset.BLUE_WHITE。
         * 预设只能追加，序号与枚举顺序保持一致。
         */
        const val DEFAULT_THEME_PRESET = 5
    }
}
