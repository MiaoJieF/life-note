package com.local.lifebook.core.reminder

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.local.lifebook.MainActivity
import com.local.lifebook.core.settings.SettingsRepository
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** 自检接收器：与真实提醒走同一套精确排程；成功发出通知后才记为“已送达”。 */
@AndroidEntryPoint
class ReminderSelfCheckReceiver : BroadcastReceiver() {

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var selfCheckManager: ReminderSelfCheckManager

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ReminderSelfCheckManager.ACTION_SELF_CHECK) return
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val settings = settingsRepository.settings.first()
                if (!settings.notificationsEnabled) return@launch
                if (!appContext.hasNotificationPermission()) return@launch
                NotificationChannels.ensureAll(appContext)
                postNotification(appContext)
                selfCheckManager.onDelivered(System.currentTimeMillis())
            } finally {
                pendingResult.finish()
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun postNotification(context: Context) {
        val contentIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, ReminderChannel.SELF_CHECK.id)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("自检提醒")
            .setContentText("收到这条通知，说明清后台后提醒仍能准时送达")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }

    private companion object {
        const val NOTIFICATION_ID = 9_900_001
    }
}