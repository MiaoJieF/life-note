package com.local.lifebook.feature.schedule.reminder

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.local.lifebook.MainActivity
import com.local.lifebook.core.database.entity.ScheduleEntity
import com.local.lifebook.core.settings.SettingsRepository
import com.local.lifebook.feature.schedule.data.ScheduleRepository
import dagger.hilt.android.AndroidEntryPoint
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** 日程提醒接收器：通知一次，并滚动安排重复日程的下一次提醒。 */
@AndroidEntryPoint
class ScheduleReminderReceiver : BroadcastReceiver() {

    @Inject
    lateinit var repository: ScheduleRepository

    @Inject
    lateinit var scheduler: ScheduleReminderScheduler

    @Inject
    lateinit var settingsRepository: SettingsRepository

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(ScheduleReminderScheduler.EXTRA_SCHEDULE_ID, 0L)
        if (id <= 0L) return
        val triggerAt = intent.getLongExtra(ScheduleReminderScheduler.EXTRA_TRIGGER_AT, 0L)
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                if (!settingsRepository.settings.first().notificationsEnabled) return@launch
                val schedule = repository.schedule(id)
                if (schedule != null) {
                    postNotification(context.applicationContext, schedule)
                    scheduler.schedule(
                        schedule,
                        triggerAt.takeIf { it > 0L } ?: System.currentTimeMillis(),
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun postNotification(context: Context, schedule: ScheduleEntity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        ensureChannel(context)
        val contentIntent = PendingIntent.getActivity(
            context,
            schedule.id.toInt(),
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val timeText = if (schedule.allDay) {
            "全天"
        } else {
            Instant.ofEpochMilli(schedule.startAt)
                .atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("HH:mm"))
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("日程提醒")
            .setContentText("${schedule.title} · $timeText")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()
        NotificationManagerCompat.from(context)
            .notify(NOTIFICATION_ID_BASE + schedule.id.toInt(), notification)
    }

    private fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "日程提醒",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "日程开始前的本地提醒"
        }
        manager.createNotificationChannel(channel)
    }

    private companion object {
        const val CHANNEL_ID = "schedule_reminders"
        const val NOTIFICATION_ID_BASE = 3_000_000
    }
}
