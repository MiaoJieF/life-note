package com.local.lifebook.feature.anniversary.reminder

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.local.lifebook.core.database.entity.AnniversaryEntity
import com.local.lifebook.core.model.AnniversaryDirection
import com.local.lifebook.core.model.RepeatType
import com.local.lifebook.core.reminder.ReminderAlarmDispatcher
import com.local.lifebook.core.reminder.ReminderKind
import com.local.lifebook.core.reminder.ReminderTicketStore
import com.local.lifebook.feature.anniversary.domain.AnniversaryReminderPlanner
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 纪念日提醒调度：为每个纪念日安排最近一次提醒。
 * 与待办/日程一致走 [ReminderAlarmDispatcher]（精确闹钟），并写入提醒票据。
 */
@Singleton
class AnniversaryReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatcher: ReminderAlarmDispatcher,
    private val ticketStore: ReminderTicketStore,
) {

    fun scheduleAll(anniversaries: List<AnniversaryEntity>) {
        anniversaries.forEach(::schedule)
    }

    fun schedule(entity: AnniversaryEntity) {
        val triggerAt = AnniversaryReminderPlanner.nextTriggerMillis(entity, System.currentTimeMillis())
        if (triggerAt == null) {
            cancel(entity.id)
            return
        }
        val pendingIntent = pendingIntentOf(entity, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        dispatcher.schedule(triggerAt, pendingIntent, entity.id.toInt())
        ticketStore.record(ReminderKind.ANNIVERSARY, entity.id, entity.title, triggerAt)
    }

    fun cancel(id: Long) {
        pendingIntentOfEntityId(id, PendingIntent.FLAG_NO_CREATE)?.let(dispatcher::cancel)
        ticketStore.remove(ReminderKind.ANNIVERSARY, id)
    }

    private fun pendingIntentOf(entity: AnniversaryEntity, flags: Int): PendingIntent? =
        PendingIntent.getBroadcast(
            context,
            entity.id.toInt(),
            AnniversaryReminderContract.intentOf(context, entity),
            flags or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun pendingIntentOfEntityId(id: Long, flags: Int): PendingIntent? =
        PendingIntent.getBroadcast(
            context,
            id.toInt(),
            Intent(context, AnniversaryReminderReceiver::class.java).apply {
                action = AnniversaryReminderContract.ACTION
            },
            flags or PendingIntent.FLAG_IMMUTABLE,
        )
}

/**
 * 提醒广播的字段契约。BroadcastReceiver 与调度器通过它共享 Intent 结构，
 * 避免两处手写字符串键导致不一致。
 */
internal object AnniversaryReminderContract {

    const val ACTION = "com.local.lifebook.action.ANNIVERSARY_REMINDER"

    private const val EXTRA_ID = "anniversary_id"
    private const val EXTRA_TITLE = "anniversary_title"
    private const val EXTRA_TARGET_DATE = "anniversary_target_date"
    private const val EXTRA_IS_LUNAR = "anniversary_is_lunar"
    private const val EXTRA_LUNAR_MONTH = "anniversary_lunar_month"
    private const val EXTRA_LUNAR_DAY = "anniversary_lunar_day"
    private const val EXTRA_IS_LEAP_MONTH = "anniversary_is_leap_month"
    private const val EXTRA_REPEAT_TYPE = "anniversary_repeat_type"
    private const val EXTRA_DIRECTION = "anniversary_direction"
    private const val EXTRA_REMIND_DAYS = "anniversary_remind_days"
    private const val EXTRA_REMIND_TIME = "anniversary_remind_time"

    fun intentOf(context: Context, entity: AnniversaryEntity): Intent =
        Intent(context, AnniversaryReminderReceiver::class.java).apply {
            action = ACTION
            putExtra(EXTRA_ID, entity.id)
            putExtra(EXTRA_TITLE, entity.title)
            putExtra(EXTRA_TARGET_DATE, entity.targetDate)
            putExtra(EXTRA_IS_LUNAR, entity.isLunar)
            putExtra(EXTRA_LUNAR_MONTH, entity.lunarMonth ?: -1)
            putExtra(EXTRA_LUNAR_DAY, entity.lunarDay ?: -1)
            putExtra(EXTRA_IS_LEAP_MONTH, entity.isLeapMonth)
            putExtra(EXTRA_REPEAT_TYPE, entity.repeatType.name)
            putExtra(EXTRA_DIRECTION, entity.direction.name)
            putExtra(EXTRA_REMIND_DAYS, entity.remindDaysBefore)
            putExtra(EXTRA_REMIND_TIME, entity.remindTime ?: -1)
        }

    fun entityOf(intent: Intent): AnniversaryEntity? {
        val id = intent.getLongExtra(EXTRA_ID, 0L).takeIf { it > 0L } ?: return null
        val title = intent.getStringExtra(EXTRA_TITLE) ?: return null
        return AnniversaryEntity(
            id = id,
            title = title,
            targetDate = intent.getLongExtra(EXTRA_TARGET_DATE, 0L),
            isLunar = intent.getBooleanExtra(EXTRA_IS_LUNAR, false),
            lunarMonth = intent.getIntExtra(EXTRA_LUNAR_MONTH, -1).takeIf { it > 0 },
            lunarDay = intent.getIntExtra(EXTRA_LUNAR_DAY, -1).takeIf { it > 0 },
            isLeapMonth = intent.getBooleanExtra(EXTRA_IS_LEAP_MONTH, false),
            repeatType = runCatching {
                RepeatType.valueOf(intent.getStringExtra(EXTRA_REPEAT_TYPE).orEmpty())
            }.getOrDefault(RepeatType.NONE),
            direction = runCatching {
                AnniversaryDirection.valueOf(intent.getStringExtra(EXTRA_DIRECTION).orEmpty())
            }.getOrDefault(AnniversaryDirection.COUNTDOWN),
            remindDaysBefore = intent.getStringExtra(EXTRA_REMIND_DAYS).orEmpty(),
            remindTime = intent.getIntExtra(EXTRA_REMIND_TIME, -1).takeIf { it >= 0 },
        )
    }
}