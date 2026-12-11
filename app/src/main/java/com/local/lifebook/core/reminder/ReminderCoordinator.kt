package com.local.lifebook.core.reminder

import com.local.lifebook.feature.anniversary.data.AnniversaryRepository
import com.local.lifebook.feature.anniversary.reminder.AnniversaryReminderScheduler
import com.local.lifebook.feature.schedule.data.ScheduleRepository
import com.local.lifebook.feature.schedule.reminder.ScheduleReminderScheduler
import com.local.lifebook.feature.todo.data.TodoRepository
import com.local.lifebook.feature.todo.reminder.TodoReminderScheduler
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

/**
 * 提醒总控：开机、改时间、改时区或应用启动后统一重排，
 * 保证进程被杀或系统时间变化后提醒仍然有效。
 */
@Singleton
class ReminderCoordinator @Inject constructor(
    private val anniversaryRepository: AnniversaryRepository,
    private val todoRepository: TodoRepository,
    private val scheduleRepository: ScheduleRepository,
    private val anniversaryScheduler: AnniversaryReminderScheduler,
    private val todoScheduler: TodoReminderScheduler,
    private val scheduleScheduler: ScheduleReminderScheduler,
) {

    suspend fun rescheduleAll() {
        anniversaryScheduler.scheduleAll(anniversaryRepository.anniversaries.first())
        todoRepository.pendingReminders().forEach(todoScheduler::schedule)
        scheduleRepository.allSchedules.first().forEach(scheduleScheduler::schedule)
    }

    /** 用户在设置中关闭通知时调用：撤销全部待触发的本地闹钟。 */
    suspend fun cancelAll() {
        anniversaryRepository.anniversaries.first().forEach { anniversaryScheduler.cancel(it.id) }
        todoRepository.pendingReminders().forEach { todoScheduler.cancel(it.id) }
        scheduleRepository.allSchedules.first().forEach { scheduleScheduler.cancel(it.id) }
    }
}
