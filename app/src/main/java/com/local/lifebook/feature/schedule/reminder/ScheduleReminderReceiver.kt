package com.local.lifebook.feature.schedule.reminder

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.local.lifebook.MainActivity
import com.local.lifebook.core.database.entity.ScheduleEntity
import com.local.lifebook.core.reminder.NotificationChannels
import com.local.lifebook.core.reminder.ReminderChannel
import com.local.lifebook.core.reminder.ReminderKind
import com.local.lifebook.core.reminder.ReminderTicketStore
import com.local.lifebook.core.reminder.hasNotificationPermission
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

/** 日程提醒接收器：通知一次、核销票据，并滚动安排重复日程的下一次提醒。 */
@AndroidEntryPoint
class ScheduleReminderReceiver : BroadcastReceiver() {

    @Inject
    lateinit var repository: ScheduleRepository

    @Inject
    lateinit var scheduler: ScheduleReminderScheduler

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var ticketStore: ReminderTicketStore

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
                    ticketStore.markDelivered(ReminderKind.SCHEDULE, id)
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
        if (!context.hasNotificationPermission()) return

        NotificationChannels.ensureAll(context)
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
        val notification = NotificationCompat.Builder(context, ReminderChannel.SCHEDULE.id)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("日程提醒")
            .setContentText("${schedule.title} · $timeText")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()
        NotificationManagerCompat.from(context)
            .notify(NOTIFICATION_ID_BASE + schedule.id.toInt(), notification)
    }

    private companion object {
        const val NOTIFICATION_ID_BASE = 3_000_000
    }
}