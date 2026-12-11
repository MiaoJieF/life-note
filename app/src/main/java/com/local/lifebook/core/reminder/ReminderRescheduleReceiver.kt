package com.local.lifebook.core.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.local.lifebook.core.settings.SettingsRepository
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 系统事件恢复提醒：
 * - BOOT_COMPLETED / QUICKBOOT_POWERON：重启后闹钟全部丢失，需要重排；
 * - TIME_SET / TIMEZONE_CHANGED：系统时间变化后按新时刻重算。
 */
@AndroidEntryPoint
class ReminderRescheduleReceiver : BroadcastReceiver() {

    @Inject
    lateinit var coordinator: ReminderCoordinator

    @Inject
    lateinit var settingsRepository: SettingsRepository

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            ACTION_QUICKBOOT_POWERON,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> Unit

            else -> return
        }

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val settings = settingsRepository.settings.first()
                runCatching {
                    if (settings.notificationsEnabled) {
                        coordinator.rescheduleAll()
                    } else {
                        coordinator.cancelAll()
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        const val ACTION_QUICKBOOT_POWERON = "android.intent.action.QUICKBOOT_POWERON"
    }
}
