package com.local.lifebook.feature.todo.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.local.lifebook.core.database.entity.TodoEntity
import com.local.lifebook.feature.todo.domain.TodoReminderPlanner
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 待办提醒调度。Android 12+ 有精确闹钟授权时使用精确闹钟，
 * 未授权则降级为 setAndAllowWhileIdle，并在通知里保留可读提示，
 * 不申请任何联网能力，也不新增后台任务依赖。
 */
@Singleton
class TodoReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    fun scheduleAll(todos: List<TodoEntity>) {
        todos.forEach(::schedule)
    }

    fun schedule(todo: TodoEntity, afterMillis: Long = System.currentTimeMillis()) {
        val triggerAt = TodoReminderPlanner.nextTriggerMillis(todo, afterMillis)
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        if (triggerAt == null || alarmManager == null) {
            cancel(todo.id)
            return
        }
        val pendingIntent = pendingIntentOf(todo.id, triggerAt, PendingIntent.FLAG_UPDATE_CURRENT)
            ?: return
        setAlarm(alarmManager, triggerAt, pendingIntent)
    }

    fun cancel(id: Long) {
        val pendingIntent = pendingIntentOf(id, 0L, PendingIntent.FLAG_NO_CREATE) ?: return
        context.getSystemService(AlarmManager::class.java)?.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    internal fun intentOf(id: Long, triggerAt: Long): Intent =
        Intent(context, TodoReminderReceiver::class.java).apply {
            action = ACTION
            putExtra(EXTRA_TODO_ID, id)
            putExtra(EXTRA_TRIGGER_AT, triggerAt)
        }

    private fun pendingIntentOf(id: Long, triggerAt: Long, flags: Int): PendingIntent? =
        PendingIntent.getBroadcast(
            context,
            id.toInt(),
            intentOf(id, triggerAt),
            flags or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun setAlarm(alarmManager: AlarmManager, triggerAt: Long, pendingIntent: PendingIntent) {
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

    internal companion object {
        const val ACTION = "com.local.lifebook.action.TODO_REMINDER"
        const val EXTRA_TODO_ID = "todo_id"
        const val EXTRA_TRIGGER_AT = "todo_trigger_at"
    }
}
