package com.local.lifebook.core.reminder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ReminderReliabilityTest {

    @Test
    fun ticketCodecRoundTripsTitlesWithSeparators() {
        val tickets = listOf(
            ReminderTicket("TODO:1", ReminderKind.TODO.name, "交周报", 1_000L),
            ReminderTicket("SCHEDULE:2", ReminderKind.SCHEDULE.name, "周会\n第二行", 2_000L),
        )
        val encoded = ReminderTicketCodec.encode(tickets)
        val decoded = ReminderTicketCodec.decode(encoded)
        assertEquals(2, decoded.size)
        assertEquals(ReminderTicket("TODO:1", "TODO", "交周报", 1_000L), decoded[0])
        assertEquals("SCHEDULE:2", decoded[1].key)
        assertEquals(2_000L, decoded[1].triggerAt)
        assertFalse(decoded[1].title.contains("\n"))
    }

    @Test
    fun ticketStoreFindsMissedOnlyAfterGraceAndMarkDeliveredClears() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = ReminderTicketStore(context)
        store.clear()
        store.record(ReminderKind.TODO, 1L, "交周报", 1_000L)
        store.record(ReminderKind.SCHEDULE, 2L, "周会", 5_000L)

        // 宽限期（2 分钟）内不算漏提醒
        assertTrue(store.takeMissed(now = 1_000L + ReminderTicketStore.GRACE_MILLIS).isEmpty())
        val missed = store.takeMissed(now = 1_000L + ReminderTicketStore.GRACE_MILLIS + 1L)
        assertEquals(listOf("TODO:1"), missed.map { it.key })
        assertEquals("交周报", missed.first().title)
        assertEquals("待办", missed.first().kindLabel)

        // 已取出的票据不会重复报告
        assertTrue(store.takeMissed(now = 10_000_000L).map { it.key } == listOf("SCHEDULE:2"))

        store.record(ReminderKind.TODO, 3L, "寄快递", 100L)
        store.markDelivered(ReminderKind.TODO, 3L)
        assertTrue(store.takeMissed(now = 10_000_000L).isEmpty())
    }

    @Test
    fun selfCheckDelayBoundaries() {
        assertEquals(SelfCheckOutcome.PASSED, classifySelfCheckDelay(0L))
        assertEquals(SelfCheckOutcome.PASSED, classifySelfCheckDelay(10_000L))
        assertEquals(SelfCheckOutcome.DELAYED, classifySelfCheckDelay(10_001L))
    }

    @Test
    fun selfCheckTimeoutBoundaries() {
        val fireAt = 1_000L
        assertFalse(isSelfCheckTimedOut(0L, Long.MAX_VALUE))
        assertFalse(isSelfCheckTimedOut(fireAt, fireAt + SELF_CHECK_FAILURE_TIMEOUT_MILLIS))
        assertTrue(isSelfCheckTimedOut(fireAt, fireAt + SELF_CHECK_FAILURE_TIMEOUT_MILLIS + 1L))
    }

    @Test
    fun selfCheckStateOnlyShowsUnacknowledgedResult() {
        val running = ReminderSelfCheckState(pendingFireAt = 123L)
        assertTrue(running.isRunning)
        assertFalse(running.showResultDialog)

        val delivered = running.copy(
            pendingFireAt = 0L,
            resultOutcome = SelfCheckOutcome.PASSED,
            resultAcknowledged = false,
        )
        assertTrue(delivered.showResultDialog)
        assertFalse(delivered.copy(resultAcknowledged = true).showResultDialog)
    }

    @Test
    fun healthHardIssuesOrderAndCount() {
        val health = ReminderHealth(
            notificationGranted = false,
            blockedChannels = listOf(ReminderChannel.TODO.id to ReminderChannel.TODO.title),
            exactGranted = false,
            batteryUnrestricted = false,
        )
        assertFalse(health.isReady)
        assertEquals(3, health.hardIssues.size)
        assertEquals(
            listOf(
                ReminderIssueKind.NOTIFICATION_PERMISSION,
                ReminderIssueKind.CHANNEL_BLOCKED,
                ReminderIssueKind.EXACT_ALARM,
            ),
            health.hardIssues.map { it.kind },
        )
        assertEquals(
            "「待办提醒」已在系统里关闭",
            health.hardIssues[1].description,
        )
        assertEquals(ReminderChannel.TODO.id, health.channelIssueFor(ReminderChannel.TODO)?.channelId)
        assertNull(health.channelIssueFor(ReminderChannel.SCHEDULE))
    }

    @Test
    fun healthReadyIgnoresOptionalSuggestions() {
        val ready = ReminderHealth(
            notificationGranted = true,
            blockedChannels = emptyList(),
            exactGranted = true,
            batteryUnrestricted = false,
        )
        assertTrue(ready.isReady)
        assertTrue(ready.hardIssues.isEmpty())
    }

    @Test
    fun reminderChannelSpecsUseV2IdsAndHighImportanceContract() {
        assertEquals("todo_reminders_v2", ReminderChannel.TODO.id)
        assertEquals("schedule_reminders_v2", ReminderChannel.SCHEDULE.id)
        assertEquals("anniversary_reminders_v2", ReminderChannel.ANNIVERSARY.id)
        assertEquals("reminder_self_check", ReminderChannel.SELF_CHECK.id)
        assertEquals(4, ReminderChannel.entries.size)
    }

    @Test
    fun selfCheckManagerPassDelayAndFailTransitions() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = ReminderSelfCheckManager(context, ReminderAlarmDispatcher(context))
        manager.cancel()

        // 通过：偏差 5 秒
        assertTrue(manager.start(now = 100_000L, delayMillis = 60_000L))
        assertTrue(manager.state.value.isRunning)
        manager.onDelivered(now = 100_000L + 60_000L + 5_000L)
        assertEquals(SelfCheckOutcome.PASSED, manager.state.value.resultOutcome)
        assertEquals(0L, manager.state.value.resultDelaySeconds)
        assertTrue(manager.state.value.showResultDialog)
        manager.acknowledgeResult()
        assertFalse(manager.state.value.showResultDialog)

        // 延迟：偏差 12 秒
        assertTrue(manager.start(now = 200_000L, delayMillis = 60_000L))
        manager.onDelivered(now = 200_000L + 60_000L + 12_000L)
        assertEquals(SelfCheckOutcome.DELAYED, manager.state.value.resultOutcome)
        assertEquals(12L, manager.state.value.resultDelaySeconds)
        assertEquals(SelfCheckOutcome.DELAYED, manager.state.value.lastOutcome)

        // 未送达：超过 2 分钟无触发
        assertTrue(manager.start(now = 300_000L, delayMillis = 60_000L))
        manager.evaluate(now = 300_000L + 60_000L + SELF_CHECK_FAILURE_TIMEOUT_MILLIS + 1L)
        assertEquals(SelfCheckOutcome.FAILED, manager.state.value.resultOutcome)
        assertFalse(manager.state.value.isRunning)
        assertTrue(manager.state.value.showResultDialog)
        assertEquals(SelfCheckOutcome.FAILED, manager.state.value.lastOutcome)
    }

    @Test
    fun mutedChannelStyleIsNotReportedButBlockedChannelIsHardIssue() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val notificationManager = context.getSystemService(NotificationManager::class.java)
        notificationManager.createNotificationChannel(
            NotificationChannel(
                ReminderChannel.TODO.id,
                ReminderChannel.TODO.title,
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_SECRET
            },
        )
        notificationManager.createNotificationChannel(
            NotificationChannel(
                ReminderChannel.SCHEDULE.id,
                ReminderChannel.SCHEDULE.title,
                NotificationManager.IMPORTANCE_NONE,
            ),
        )

        val health = context.readReminderHealth()
        assertEquals(
            listOf(ReminderChannel.SCHEDULE.id to ReminderChannel.SCHEDULE.title),
            health.blockedChannels,
        )
        assertTrue(health.channelIssueFor(ReminderChannel.SCHEDULE) != null)
        assertNull(health.channelIssueFor(ReminderChannel.TODO))
        assertFalse(health.hardIssues.any { it.channelId == ReminderChannel.TODO.id })
    }

    @Test
    fun notificationSetupGuideOnlyShowsOnce() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        NotificationSetupGuide.markShown(context)
        assertFalse(NotificationSetupGuide.shouldShow(context))
    }
}