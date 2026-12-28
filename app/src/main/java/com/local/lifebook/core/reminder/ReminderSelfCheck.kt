package com.local.lifebook.core.reminder

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class SelfCheckOutcome { NONE, PASSED, DELAYED, FAILED }

data class ReminderSelfCheckState(
    /** 大于 0 表示正在进行中的自检应在该时刻触发 */
    val pendingFireAt: Long = 0L,
    /** 尚未被用户确认的本次结果；NONE 表示当前没有需要弹框的结果 */
    val resultOutcome: SelfCheckOutcome = SelfCheckOutcome.NONE,
    val resultDelaySeconds: Long = 0L,
    val resultAcknowledged: Boolean = true,
    val lastOutcome: SelfCheckOutcome = SelfCheckOutcome.NONE,
    val lastTestedAt: Long = 0L,
    val lastDelaySeconds: Long = 0L,
) {
    val isRunning: Boolean get() = pendingFireAt > 0L
    val showResultDialog: Boolean
        get() = resultOutcome != SelfCheckOutcome.NONE && !resultAcknowledged
}

/** 触发时间与应触发时刻相差不超过 10 秒视为准时，否则视为延迟。 */
fun classifySelfCheckDelay(delayMillis: Long): SelfCheckOutcome =
    if (delayMillis <= SELF_CHECK_PASS_TOLERANCE_MILLIS) {
        SelfCheckOutcome.PASSED
    } else {
        SelfCheckOutcome.DELAYED
    }

fun isSelfCheckTimedOut(fireAt: Long, now: Long): Boolean =
    fireAt > 0L && now > fireAt + SELF_CHECK_FAILURE_TIMEOUT_MILLIS

const val SELF_CHECK_PASS_TOLERANCE_MILLIS = 10_000L
const val SELF_CHECK_FAILURE_TIMEOUT_MILLIS = 120_000L
const val SELF_CHECK_DELAY_MILLIS = 60_000L

/**
 * 提醒自检状态机：开始 → 1 分钟后触发 → 通过/延迟/未送达。
 * 状态保存在独立 SharedPreferences 中，进程被杀后依然可以恢复与判定。
 */
@Singleton
class ReminderSelfCheckManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dispatcher: ReminderAlarmDispatcher,
) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(load())
    val state: StateFlow<ReminderSelfCheckState> = _state.asStateFlow()

    @Synchronized
    fun start(
        now: Long = System.currentTimeMillis(),
        delayMillis: Long = SELF_CHECK_DELAY_MILLIS,
    ): Boolean {
        pendingIntent(PendingIntent.FLAG_NO_CREATE)?.let { existing ->
            runCatching { dispatcher.cancel(existing) }
        }
        val fireAt = now + delayMillis
        val pending = pendingIntent(PendingIntent.FLAG_UPDATE_CURRENT) ?: return false
        val scheduled = runCatching {
            dispatcher.schedule(fireAt, pending, SELF_CHECK_REQUEST_CODE)
        }.isSuccess
        if (!scheduled) return false
        val current = _state.value
        update(
            current.copy(
                pendingFireAt = fireAt,
                resultOutcome = SelfCheckOutcome.NONE,
                resultDelaySeconds = 0L,
                resultAcknowledged = true,
            ),
        )
        return true
    }

    @Synchronized
    fun cancel() {
        pendingIntent(PendingIntent.FLAG_NO_CREATE)?.let { existing ->
            runCatching { dispatcher.cancel(existing) }
        }
        val current = _state.value
        if (current.pendingFireAt > 0L) {
            update(current.copy(pendingFireAt = 0L))
        }
    }

    /** 自检通知真正发出后调用；即使晚了也算送达，并按延迟秒数给出结论。 */
    @Synchronized
    fun onDelivered(now: Long = System.currentTimeMillis()) {
        val current = _state.value
        val fireAt = current.pendingFireAt.takeIf { it > 0L } ?: return
        val delayMillis = (now - fireAt).coerceAtLeast(0L)
        val outcome = classifySelfCheckDelay(delayMillis)
        val delaySeconds = if (outcome == SelfCheckOutcome.PASSED) {
            0L
        } else {
            (delayMillis + 999L) / 1000L
        }
        update(
            current.copy(
                pendingFireAt = 0L,
                resultOutcome = outcome,
                resultDelaySeconds = delaySeconds,
                resultAcknowledged = false,
                lastOutcome = outcome,
                lastTestedAt = fireAt,
                lastDelaySeconds = delaySeconds,
            ),
        )
    }

    /** 回到应用时检查是否已经超时仍未送达；超时则判定失败并等待用户确认。 */
    @Synchronized
    fun evaluate(now: Long = System.currentTimeMillis()) {
        val current = _state.value
        if (!isSelfCheckTimedOut(current.pendingFireAt, now)) return
        val fireAt = current.pendingFireAt
        update(
            current.copy(
                pendingFireAt = 0L,
                resultOutcome = SelfCheckOutcome.FAILED,
                resultDelaySeconds = 0L,
                resultAcknowledged = false,
                lastOutcome = SelfCheckOutcome.FAILED,
                lastTestedAt = fireAt,
                lastDelaySeconds = 0L,
            ),
        )
    }

    @Synchronized
    fun acknowledgeResult() {
        val current = _state.value
        if (current.resultOutcome == SelfCheckOutcome.NONE || current.resultAcknowledged) return
        update(current.copy(resultAcknowledged = true))
    }

    private fun pendingIntent(flags: Int): PendingIntent? = PendingIntent.getBroadcast(
        context.applicationContext,
        SELF_CHECK_REQUEST_CODE,
        Intent(context.applicationContext, ReminderSelfCheckReceiver::class.java).apply {
            action = ACTION_SELF_CHECK
        },
        flags or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun update(state: ReminderSelfCheckState) {
        _state.value = state
        prefs.edit()
            .putLong(KEY_PENDING_FIRE_AT, state.pendingFireAt)
            .putString(KEY_RESULT_OUTCOME, state.resultOutcome.name)
            .putLong(KEY_RESULT_DELAY_SECONDS, state.resultDelaySeconds)
            .putBoolean(KEY_RESULT_ACK, state.resultAcknowledged)
            .putString(KEY_LAST_OUTCOME, state.lastOutcome.name)
            .putLong(KEY_LAST_TESTED_AT, state.lastTestedAt)
            .putLong(KEY_LAST_DELAY_SECONDS, state.lastDelaySeconds)
            .commit()
    }

    private fun load(): ReminderSelfCheckState = ReminderSelfCheckState(
        pendingFireAt = prefs.getLong(KEY_PENDING_FIRE_AT, 0L),
        resultOutcome = prefs.getString(KEY_RESULT_OUTCOME, null)
            ?.let { runCatching { SelfCheckOutcome.valueOf(it) }.getOrNull() }
            ?: SelfCheckOutcome.NONE,
        resultDelaySeconds = prefs.getLong(KEY_RESULT_DELAY_SECONDS, 0L),
        resultAcknowledged = prefs.getBoolean(KEY_RESULT_ACK, true),
        lastOutcome = prefs.getString(KEY_LAST_OUTCOME, null)
            ?.let { runCatching { SelfCheckOutcome.valueOf(it) }.getOrNull() }
            ?: SelfCheckOutcome.NONE,
        lastTestedAt = prefs.getLong(KEY_LAST_TESTED_AT, 0L),
        lastDelaySeconds = prefs.getLong(KEY_LAST_DELAY_SECONDS, 0L),
    )

    companion object {
        const val ACTION_SELF_CHECK = "com.local.lifebook.action.SELF_CHECK"
        private const val SELF_CHECK_REQUEST_CODE = 9_900_001
        private const val PREFS_NAME = "reminder_self_check"
        private const val KEY_PENDING_FIRE_AT = "pending_fire_at"
        private const val KEY_RESULT_OUTCOME = "result_outcome"
        private const val KEY_RESULT_DELAY_SECONDS = "result_delay_seconds"
        private const val KEY_RESULT_ACK = "result_ack"
        private const val KEY_LAST_OUTCOME = "last_outcome"
        private const val KEY_LAST_TESTED_AT = "last_tested_at"
        private const val KEY_LAST_DELAY_SECONDS = "last_delay_seconds"
    }
}