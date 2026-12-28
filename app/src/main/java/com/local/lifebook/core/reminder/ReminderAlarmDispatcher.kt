package com.local.lifebook.core.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.local.lifebook.MainActivity
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** 实际使用的排程方式：用于自检/诊断，不让降级悄悄发生而无人知晓。 */
enum class ReminderScheduleMode { EXACT_ALARM_CLOCK, INEXACT_FALLBACK }

/**
 * 所有本地提醒共用的闹钟排程入口。
 *
 * 有精确闹钟权限时使用 setAlarmClock（系统级闹钟，Doze 下也准点）；
 * 没有权限时退回 setAndAllowWhileIdle，并由「提醒守护」把降级状态明确展示给用户。
 */
@Singleton
class ReminderAlarmDispatcher @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    fun canScheduleExact(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return false
        return alarmManager.canScheduleExactAlarms()
    }

    fun schedule(
        triggerAt: Long,
        operation: PendingIntent,
        showRequestCode: Int,
    ): ReminderScheduleMode {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
            ?: return ReminderScheduleMode.INEXACT_FALLBACK
        if (canScheduleExact()) {
            val scheduled = runCatching {
                val showIntent = PendingIntent.getActivity(
                    context,
                    SHOW_REQUEST_BASE + showRequestCode,
                    Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                alarmManager.setAlarmClock(
                    AlarmManager.AlarmClockInfo(triggerAt, showIntent),
                    operation,
                )
            }
            if (scheduled.isSuccess) return ReminderScheduleMode.EXACT_ALARM_CLOCK
        }
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, operation)
        return ReminderScheduleMode.INEXACT_FALLBACK
    }

    fun cancel(operation: PendingIntent) {
        context.getSystemService(AlarmManager::class.java)?.cancel(operation)
        operation.cancel()
    }

    private companion object {
        const val SHOW_REQUEST_BASE = 7_000_000
    }
}