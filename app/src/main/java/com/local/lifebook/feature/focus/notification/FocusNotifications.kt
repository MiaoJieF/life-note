package com.local.lifebook.feature.focus.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import androidx.core.app.NotificationCompat
import com.local.lifebook.MainActivity
import com.local.lifebook.core.model.FocusMode
import com.local.lifebook.feature.focus.domain.FocusStatus
import com.local.lifebook.feature.focus.domain.FocusTimerMath
import com.local.lifebook.feature.focus.domain.FocusTimerState
import com.local.lifebook.feature.focus.domain.label
import com.local.lifebook.feature.focus.service.FocusTimerService

/** 专注前台通知与完成提醒。通知渠道统一在此创建，文案全中文。 */
object FocusNotifications {

    const val ONGOING_ID = 4101
    const val FINISHED_ID = 4102

    const val ACTION_TOGGLE = "com.local.lifebook.focus.action.TOGGLE"
    const val ACTION_ABANDON = "com.local.lifebook.focus.action.ABANDON"

    private const val TIMER_CHANNEL = "focus_timer"
    private const val FINISHED_CHANNEL = "focus_finished"

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val timerChannel = NotificationChannel(
            TIMER_CHANNEL,
            "专注计时",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "专注/休息进行中的常驻通知"
            setShowBadge(false)
        }
        val finishedChannel = NotificationChannel(
            FINISHED_CHANNEL,
            "专注完成提醒",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "专注或休息结束时提醒"
            enableVibration(true)
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .build(),
            )
        }
        manager.createNotificationChannels(listOf(timerChannel, finishedChannel))
    }

    fun buildOngoing(context: Context, state: FocusTimerState): Notification {
        val actionLabel = if (state.status == FocusStatus.RUNNING) "暂停" else "继续"
        val subtitle = state.habitName?.let { "关联习惯：$it" } ?: "第 ${state.completedPomodoros + 1} 个番茄"
        return NotificationCompat.Builder(context, TIMER_CHANNEL)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("${state.mode.label()} · ${FocusTimerMath.formatTime(state.remainingSeconds)}")
            .setContentText(subtitle)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(contentIntent(context))
            .addAction(0, actionLabel, serviceIntent(context, ACTION_TOGGLE, 1))
            .addAction(0, "放弃", serviceIntent(context, ACTION_ABANDON, 2))
            .build()
    }

    fun buildFinished(context: Context, completedMode: FocusMode): Notification {
        val title = if (completedMode == FocusMode.FOCUS) "专注完成" else "休息结束"
        val text = if (completedMode == FocusMode.FOCUS) {
            "休息一下，准备进入下一轮"
        } else {
            "准备好了就开始下一轮专注吧"
        }
        return NotificationCompat.Builder(context, FINISHED_CHANNEL)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent(context))
            .build()
    }

    private fun contentIntent(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun serviceIntent(context: Context, action: String, requestCode: Int): PendingIntent =
        PendingIntent.getService(
            context,
            requestCode,
            Intent(context, FocusTimerService::class.java).apply { setAction(action) },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}
