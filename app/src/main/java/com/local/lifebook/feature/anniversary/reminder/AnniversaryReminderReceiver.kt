package com.local.lifebook.feature.anniversary.reminder

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.local.lifebook.MainActivity
import com.local.lifebook.core.database.entity.AnniversaryEntity
import com.local.lifebook.core.model.AnniversaryDirection
import com.local.lifebook.core.reminder.NotificationChannels
import com.local.lifebook.core.reminder.ReminderChannel
import com.local.lifebook.core.reminder.ReminderKind
import com.local.lifebook.core.reminder.ReminderTicketStore
import com.local.lifebook.core.reminder.hasNotificationPermission
import com.local.lifebook.core.settings.SettingsRepository
import com.local.lifebook.feature.anniversary.domain.AnniversaryDateCalculator
import dagger.hilt.android.AndroidEntryPoint
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 纪念日提醒接收器：弹出通知、核销本次票据，并立即安排该纪念日的下一次提醒。
 * 这样即使长期不打开应用，每年/每月的提醒也能继续滚动。
 */
@AndroidEntryPoint
class AnniversaryReminderReceiver : BroadcastReceiver() {

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var scheduler: AnniversaryReminderScheduler

    @Inject
    lateinit var ticketStore: ReminderTicketStore

    override fun onReceive(context: Context, intent: Intent) {
        val entity = AnniversaryReminderContract.entityOf(intent) ?: return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                // 通知总开关关闭时不再弹出，也不再滚动后续闹钟
                if (!settingsRepository.settings.first().notificationsEnabled) return@launch
                postNotification(context.applicationContext, entity)
                ticketStore.markDelivered(ReminderKind.ANNIVERSARY, entity.id)
                scheduler.schedule(entity)
            } finally {
                pendingResult.finish()
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun postNotification(context: Context, entity: AnniversaryEntity) {
        if (!context.hasNotificationPermission()) return

        NotificationChannels.ensureAll(context)
        val occurrence = AnniversaryDateCalculator.occurrenceOf(entity, LocalDate.now())
        val text = when {
            entity.direction == AnniversaryDirection.COUNT_UP -> "已经 ${occurrence.days} 天"
            occurrence.days == 0L -> "就是今天"
            occurrence.days > 0L -> "还有 ${occurrence.days} 天"
            else -> "已过去 ${-occurrence.days} 天"
        }

        val contentIntent = PendingIntent.getActivity(
            context,
            entity.id.toInt(),
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, ReminderChannel.ANNIVERSARY.id)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(entity.title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        NotificationManagerCompat.from(context).notify(entity.id.toInt(), notification)
    }
}