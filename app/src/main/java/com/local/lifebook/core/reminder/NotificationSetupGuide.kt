package com.local.lifebook.core.reminder

import android.content.Context

/**
 * 首次授予通知权限后的「通知设置引导」只展示一次。
 * 用独立 SharedPreferences 保存，不进入备份数据模型。
 */
object NotificationSetupGuide {
    private const val PREFS_NAME = "reminder_setup_guide"
    private const val KEY_SHOWN = "notification_setup_guide_shown"

    fun shouldShow(context: Context): Boolean = !prefs(context).getBoolean(KEY_SHOWN, false)

    fun markShown(context: Context) {
        prefs(context).edit().putBoolean(KEY_SHOWN, true).apply()
    }

    private fun prefs(context: Context) = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}