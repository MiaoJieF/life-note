package com.local.lifebook.core.reminder

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 提醒票据：调度器写入「已排程、尚未触发」，接收器触发后核销。
 * 应用被强行停止/冻结时接收器不会运行，票据残留；下次回到应用即可据此发现期间漏掉的提醒。
 */
@Singleton
class ReminderTicketStore @Inject constructor(
    @ApplicationContext context: Context,
) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun record(kind: ReminderKind, entityId: Long, title: String, triggerAt: Long) {
        val key = keyOf(kind, entityId)
        val next = readAll().filterNot { it.key == key } + ReminderTicket(
            key = key,
            kind = kind.name,
            title = title,
            triggerAt = triggerAt,
        )
        writeAll(next)
    }

    @Synchronized
    fun remove(kind: ReminderKind, entityId: Long) {
        val key = keyOf(kind, entityId)
        val current = readAll()
        val next = current.filterNot { it.key == key }
        if (next.size != current.size) writeAll(next)
    }

    /** 接收器真正发出通知后调用；比应收时间晚到的真实触发同样视为已送达。 */
    @Synchronized
    fun markDelivered(kind: ReminderKind, entityId: Long) {
        remove(kind, entityId)
    }

    /** 取出超过宽限期仍未核销的票据并从存储中移除，供今日页一次性提示。 */
    @Synchronized
    fun takeMissed(now: Long = System.currentTimeMillis(), graceMillis: Long = GRACE_MILLIS): List<ReminderTicket> {
        val current = readAll()
        val (missed, pending) = current.partition { now - it.triggerAt > graceMillis }
        if (missed.isNotEmpty()) writeAll(pending)
        return missed.sortedBy { it.triggerAt }
    }

    @Synchronized
    fun clear() {
        prefs.edit().remove(KEY_TICKETS).apply()
    }

    private fun keyOf(kind: ReminderKind, entityId: Long): String = "${kind.name}:$entityId"

    private fun readAll(): List<ReminderTicket> {
        val raw = prefs.getString(KEY_TICKETS, null) ?: return emptyList()
        return runCatching { ReminderTicketCodec.decode(raw) }.getOrDefault(emptyList())
    }

    private fun writeAll(tickets: List<ReminderTicket>) {
        if (tickets.isEmpty()) {
            prefs.edit().remove(KEY_TICKETS).commit()
        } else {
            prefs.edit().putString(KEY_TICKETS, ReminderTicketCodec.encode(tickets)).commit()
        }
    }

    companion object {
        const val GRACE_MILLIS = 2 * 60 * 1000L
        private const val PREFS_NAME = "reminder_tickets"
        private const val KEY_TICKETS = "tickets"
    }
}

enum class ReminderKind(val label: String) {
    TODO("待办"),
    SCHEDULE("日程"),
    ANNIVERSARY("纪念日"),
    SELF_CHECK("自检"),
}

data class ReminderTicket(
    val key: String,
    val kind: String,
    val title: String,
    val triggerAt: Long,
)

val ReminderTicket.kindLabel: String
    get() = runCatching { ReminderKind.valueOf(kind).label }.getOrDefault("提醒")

/** 用简单的制表符/换行格式持久化，避免为一个内部票据表引入额外序列化结构。 */
internal object ReminderTicketCodec {

    private const val ROW_SEPARATOR = "\n"
    private const val FIELD_SEPARATOR = "\u001F"

    fun encode(tickets: List<ReminderTicket>): String = tickets.joinToString(ROW_SEPARATOR) { ticket ->
        listOf(
            ticket.key,
            ticket.kind,
            ticket.triggerAt.toString(),
            ticket.title.replace(ROW_SEPARATOR, " ").replace(FIELD_SEPARATOR, " "),
        ).joinToString(FIELD_SEPARATOR)
    }

    fun decode(raw: String): List<ReminderTicket> = raw.split(ROW_SEPARATOR)
        .mapNotNull { row ->
            val parts = row.split(FIELD_SEPARATOR)
            if (parts.size < 4) return@mapNotNull null
            val triggerAt = parts[2].toLongOrNull() ?: return@mapNotNull null
            ReminderTicket(
                key = parts[0],
                kind = parts[1],
                title = parts.subList(3, parts.size).joinToString(FIELD_SEPARATOR),
                triggerAt = triggerAt,
            )
        }
}