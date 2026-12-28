package com.local.lifebook.core.reminder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build

/** 提醒通知渠道：高重要度、系统默认通知铃声、振动、锁屏公开显示。 */
enum class ReminderChannel(
    val id: String,
    val title: String,
    val description: String,
) {
    TODO("todo_reminders_v2", "待办提醒", "任务截止前的本地提醒"),
    SCHEDULE("schedule_reminders_v2", "日程提醒", "日程开始前的本地提醒"),
    ANNIVERSARY("anniversary_reminders_v2", "纪念日提醒", "纪念日与倒数提醒"),
    SELF_CHECK("reminder_self_check", "提醒自检", "测试提醒是否准时送达"),
}

object NotificationChannels {

    private const val MIGRATION_PREFS = "lifebook_reminder_channels"
    private const val KEY_V2_MIGRATED = "v2_migrated"
    private val oldChannelIds = listOf(
        "todo_reminders",
        "schedule_reminders",
        "anniversary_reminders",
    )

    /**
     * 创建全部提醒渠道；重复调用不会覆盖用户已修改的重要度、声音等设置。
     * 显式使用系统默认通知铃声，不内置自定义音频，跟随系统铃声/音量/勿扰。
     */
    fun ensureAll(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val defaultSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        ReminderChannel.entries.forEach { channelSpec ->
            val channel = NotificationChannel(
                channelSpec.id,
                channelSpec.title,
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = channelSpec.description
                setSound(defaultSound, audioAttributes)
                enableVibration(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(channel)
        }
    }

    /**
     * 升级后一次性清理旧版渠道，避免系统通知管理里同时出现两套提醒渠道。
     * Android 13+ 首次安装且尚未授予通知权限时不预先创建新渠道，
     * 等授权成功后再创建，尽量让系统按高重要度初始化通知类别；已有渠道不会被重置。
     */
    fun migrateFromV1IfNeeded(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val prefs = context.applicationContext
            .getSharedPreferences(MIGRATION_PREFS, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_V2_MIGRATED, false)) {
            oldChannelIds.forEach { id -> manager?.deleteNotificationChannel(id) }
            prefs.edit().putBoolean(KEY_V2_MIGRATED, true).apply()
        }
        val needsRuntimePermission =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !context.hasNotificationPermission()
        if (!needsRuntimePermission) {
            ensureAll(context)
        }
    }
}