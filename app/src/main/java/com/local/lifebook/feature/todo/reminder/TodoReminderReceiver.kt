package com.local.lifebook.feature.todo.reminder

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.local.lifebook.MainActivity
import com.local.lifebook.core.database.entity.TodoEntity
import com.local.lifebook.core.reminder.NotificationChannels
import com.local.lifebook.core.reminder.ReminderChannel
import com.local.lifebook.core.reminder.ReminderKind
import com.local.lifebook.core.reminder.ReminderTicketStore
import com.local.lifebook.core.reminder.hasNotificationPermission
import com.local.lifebook.core.settings.SettingsRepository
import com.local.lifebook.feature.todo.data.TodoRepository
import com.local.lifebook.feature.todo.domain.TodoTimeRules
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 待办提醒接收器：通知一次，核销本次票据，并按重复规则安排下一次。
 * 接收器通过 Hilt 读取最新任务，避免删除或完成后仍弹出旧提醒。
 */
@AndroidEntryPoint
class TodoReminderReceiver : BroadcastReceiver() {

    @Inject
    lateinit var repository: TodoRepository

    @Inject
    lateinit var scheduler: TodoReminderScheduler

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var ticketStore: ReminderTicketStore

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(TodoReminderScheduler.EXTRA_TODO_ID, 0L)
        if (id <= 0L) return
        val triggerAt = intent.getLongExtra(TodoReminderScheduler.EXTRA_TRIGGER_AT, 0L)
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                if (!settingsRepository.settings.first().notificationsEnabled) return@launch
                val todo = repository.todo(id)
                if (todo != null && todo.completedAt == null) {
                    postNotification(context.applicationContext, todo)
                    ticketStore.markDelivered(ReminderKind.TODO, id)
                    // 从本次触发时刻往后滚动，避免闹钟提前送达时重复提醒同一次
                    scheduler.schedule(
                        todo,
                        triggerAt.takeIf { it > 0L } ?: System.currentTimeMillis(),
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun postNotification(context: Context, todo: TodoEntity) {
        if (!context.hasNotificationPermission()) return

        NotificationChannels.ensureAll(context)
        val contentIntent = PendingIntent.getActivity(
            context,
            todo.id.toInt(),
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val detail = if (todo.repeatRule != null) "重复任务" else TodoTimeRules.dueText(todo.dueAt)
        val notification = NotificationCompat.Builder(context, ReminderChannel.TODO.id)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("待办提醒")
            .setContentText("${todo.title} · $detail")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        NotificationManagerCompat.from(context)
            .notify(NOTIFICATION_ID_BASE + todo.id.toInt(), notification)
    }

    private companion object {
        const val NOTIFICATION_ID_BASE = 2_000_000
    }
}