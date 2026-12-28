package com.local.lifebook.feature.schedule.reminder

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.local.lifebook.core.database.entity.ScheduleEntity
import com.local.lifebook.core.reminder.ReminderAlarmDispatcher
import com.local.lifebook.core.reminder.ReminderKind
import com.local.lifebook.core.reminder.ReminderTicketStore
import com.local.lifebook.feature.schedule.domain.ScheduleReminderPlanner
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** 日程提醒调度，统一走 [ReminderAlarmDispatcher] 并写入提醒票据。 */
@Singleton
class ScheduleReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatcher: ReminderAlarmDispatcher,
    private val ticketStore: ReminderTicketStore,
) {

    fun scheduleAll(schedules: List<ScheduleEntity>) {
        schedules.forEach(::schedule)
    }

    fun schedule(schedule: ScheduleEntity, afterMillis: Long = System.currentTimeMillis()) {
        val triggerAt = ScheduleReminderPlanner.nextTriggerMillis(schedule, afterMillis)
        if (triggerAt == null) {
            cancel(schedule.id)
            return
        }
        val pendingIntent = pendingIntentOf(
            schedule.id,
            triggerAt,
            PendingIntent.FLAG_UPDATE_CURRENT,
        ) ?: return
        dispatcher.schedule(triggerAt, pendingIntent, schedule.id.toInt())
        ticketStore.record(ReminderKind.SCHEDULE, schedule.id, schedule.title, triggerAt)
    }

    fun cancel(id: Long) {
        pendingIntentOf(id, 0L, PendingIntent.FLAG_NO_CREATE)?.let(dispatcher::cancel)
        ticketStore.remove(ReminderKind.SCHEDULE, id)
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