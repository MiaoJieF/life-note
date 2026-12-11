package com.local.lifebook.feature.schedule.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.local.lifebook.core.database.entity.ScheduleEntity
import com.local.lifebook.feature.schedule.domain.ScheduleReminderPlanner
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** 日程提醒调度，规则与待办一致：优先精确闹钟，未授权时降级。 */
@Singleton
class ScheduleReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    fun scheduleAll(schedules: List<ScheduleEntity>) {
        schedules.forEach(::schedule)
    }

    fun schedule(schedule: ScheduleEntity, afterMillis: Long = System.currentTimeMillis()) {
        val triggerAt = ScheduleReminderPlanner.nextTriggerMillis(schedule, afterMillis)
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        if (triggerAt == null || alarmManager == null) {
            cancel(schedule.id)
            return
        }
        val pendingIntent = pendingIntentOf(
            schedule.id,
            triggerAt,
            PendingIntent.FLAG_UPDATE_CURRENT,
        ) ?: return
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            alarmManager.canScheduleExactAlarms()
        if (canExact) {
            runCatching {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pendingIntent,
                )
            }.onFailure {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            }
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        }
    }

    fun cancel(id: Long) {
        val pendingIntent = pendingIntentOf(id, 0L, PendingIntent.FLAG_NO_CREATE) ?: return
        context.getSystemService(AlarmManager::class.java)?.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    internal fun intentOf(id: Long, triggerAt: Long): Intent =
        Intent(context, ScheduleReminderReceiver::class.java).apply {
            action = ACTION
            putExtra(EXTRA_SCHEDULE_ID, id)
            putExtra(EXTRA_TRIGGER_AT, triggerAt)
        }

    private fun pendingIntentOf(id: Long, triggerAt: Long, flags: Int): PendingIntent? =
        PendingIntent.getBroadcast(
            context,
            id.toInt(),
            intentOf(id, triggerAt),
            flags or PendingIntent.FLAG_IMMUTABLE,
        )

    internal companion object {
        const val ACTION = "com.local.lifebook.action.SCHEDULE_REMINDER"
        const val EXTRA_SCHEDULE_ID = "schedule_id"
        const val EXTRA_TRIGGER_AT = "schedule_trigger_at"
    }
}
