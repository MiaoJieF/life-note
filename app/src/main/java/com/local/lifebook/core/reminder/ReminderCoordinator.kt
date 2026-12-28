package com.local.lifebook.core.reminder

import com.local.lifebook.feature.anniversary.data.AnniversaryRepository
import com.local.lifebook.feature.anniversary.domain.AnniversaryReminderPlanner
import com.local.lifebook.feature.anniversary.reminder.AnniversaryReminderScheduler
import com.local.lifebook.feature.schedule.data.ScheduleRepository
import com.local.lifebook.feature.schedule.domain.ScheduleReminderPlanner
import com.local.lifebook.feature.schedule.reminder.ScheduleReminderScheduler
import com.local.lifebook.feature.todo.data.TodoRepository
import com.local.lifebook.feature.todo.domain.TodoReminderPlanner
import com.local.lifebook.feature.todo.reminder.TodoReminderScheduler
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

/** 最近一条待触发的提醒，用于设置页「提醒守护」展示下一条提醒。 */
data class NextReminder(
    val triggerAt: Long,
    val kindLabel: String,
    val title: String,
)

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
    private val ticketStore: ReminderTicketStore,
    private val missedReminderNotice: MissedReminderNotice,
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

    /**
     * 发现期间未送达的提醒并交给今日页展示。
     * 必须在 [rescheduleAll] 之前调用，否则重排会刷新/删除旧票据。
     */
    fun inspectMissed(now: Long = System.currentTimeMillis()) {
        val missed = ticketStore.takeMissed(now)
        missedReminderNotice.report(missed)
    }

    /** 汇总最近一条尚未触发的提醒；没有则返回 null。 */
    suspend fun nextReminder(now: Long = System.currentTimeMillis()): NextReminder? {
        val candidates = buildList {
            anniversaryRepository.anniversaries.first().forEach { entity ->
                AnniversaryReminderPlanner.nextTriggerMillis(entity, now)?.let { triggerAt ->
                    add(NextReminder(triggerAt, "纪念日", entity.title))
                }
            }
            todoRepository.pendingReminders().forEach { todo ->
                TodoReminderPlanner.nextTriggerMillis(todo, now)?.let { triggerAt ->
                    add(NextReminder(triggerAt, "待办", todo.title))
                }
            }
            scheduleRepository.allSchedules.first().forEach { schedule ->
                ScheduleReminderPlanner.nextTriggerMillis(schedule, now)?.let { triggerAt ->
                    add(NextReminder(triggerAt, "日程", schedule.title))
                }
            }
        }
        return candidates.minByOrNull { it.triggerAt }
    }
}