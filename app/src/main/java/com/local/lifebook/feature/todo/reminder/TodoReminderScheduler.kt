package com.local.lifebook.feature.todo.reminder

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.local.lifebook.core.database.entity.TodoEntity
import com.local.lifebook.core.reminder.ReminderAlarmDispatcher
import com.local.lifebook.core.reminder.ReminderKind
import com.local.lifebook.core.reminder.ReminderTicketStore
import com.local.lifebook.feature.todo.domain.TodoReminderPlanner
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 待办提醒调度：统一通过 [ReminderAlarmDispatcher] 排程（优先系统级闹钟 setAlarmClock），
 * 并在排程时写入提醒票据，供下次打开应用时发现被系统拦截的漏提醒。
 */
@Singleton
class TodoReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatcher: ReminderAlarmDispatcher,
    private val ticketStore: ReminderTicketStore,
) {

    fun scheduleAll(todos: List<TodoEntity>) {
        todos.forEach(::schedule)
    }

    fun schedule(todo: TodoEntity, afterMillis: Long = System.currentTimeMillis()) {
        val triggerAt = TodoReminderPlanner.nextTriggerMillis(todo, afterMillis)
        if (triggerAt == null) {
            cancel(todo.id)
            return
        }
        val pendingIntent = pendingIntentOf(todo.id, triggerAt, PendingIntent.FLAG_UPDATE_CURRENT)
            ?: return
        dispatcher.schedule(triggerAt, pendingIntent, todo.id.toInt())
        ticketStore.record(ReminderKind.TODO, todo.id, todo.title, triggerAt)
    }

    fun cancel(id: Long) {
        pendingIntentOf(id, 0L, PendingIntent.FLAG_NO_CREATE)?.let(dispatcher::cancel)
        ticketStore.remove(ReminderKind.TODO, id)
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

    internal companion object {
        const val ACTION = "com.local.lifebook.action.TODO_REMINDER"
        const val EXTRA_TODO_ID = "todo_id"
        const val EXTRA_TRIGGER_AT = "todo_trigger_at"
    }
}