package com.local.lifebook.core.reminder

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/** 硬性影响提醒送达的问题类型，按严重程度排序。 */
enum class ReminderIssueKind {
    NOTIFICATION_PERMISSION,
    CHANNEL_BLOCKED,
    EXACT_ALARM,
}

data class ReminderHealthIssue(
    val kind: ReminderIssueKind,
    val title: String,
    val description: String,
    val actionLabel: String,
    val channelId: String? = null,
)

/**
 * 提醒健康快照，只记录能可靠读取的硬性状态。
 * 声音、振动、悬浮、锁屏与厂商自启动无法通过公开 API 准确读取，
 * 统一引导用户在系统设置里确认，不伪装成已检测状态。
 */
data class ReminderHealth(
    val notificationGranted: Boolean = true,
    val blockedChannels: List<Pair<String, String>> = emptyList(),
    val exactGranted: Boolean = true,
    val batteryUnrestricted: Boolean = false,
) {

    val hardIssues: List<ReminderHealthIssue>
        get() = buildList {
            if (!notificationGranted) {
                add(
                    ReminderHealthIssue(
                        kind = ReminderIssueKind.NOTIFICATION_PERMISSION,
                        title = "系统通知权限未开启",
                        description = "到点不会弹出提醒",
                        actionLabel = "去开启",
                    ),
                )
            }
            blockedChannels.forEach { (channelId, channelTitle) ->
                add(
                    ReminderHealthIssue(
                        kind = ReminderIssueKind.CHANNEL_BLOCKED,
                        title = "提醒渠道被关闭",
                        description = "「$channelTitle」已在系统里关闭",
                        actionLabel = "去开启",
                        channelId = channelId,
                    ),
                )
            }
            if (!exactGranted) {
                add(
                    ReminderHealthIssue(
                        kind = ReminderIssueKind.EXACT_ALARM,
                        title = "精确提醒未授权",
                        description = "提醒可能延迟几分钟",
                        actionLabel = "去开启",
                    ),
                )
            }
        }

    val isReady: Boolean get() = hardIssues.isEmpty()

    /** 按渠道类型取出对应的 blocked 问题，供编辑页只显示当前事项相关渠道。 */
    fun channelIssueFor(channel: ReminderChannel): ReminderHealthIssue? =
        hardIssues.firstOrNull { it.kind == ReminderIssueKind.CHANNEL_BLOCKED && it.channelId == channel.id }
}

fun Context.readReminderHealth(): ReminderHealth {
    val notificationManager = getSystemService(NotificationManager::class.java)
    // 只把系统明确标记为 IMPORTANCE_NONE 的渠道视为关闭；声音、振动、
    // 锁屏和悬浮在 MIUI/HyperOS 上不可靠，不在应用内做检测。
    val blocked = ReminderChannel.entries.mapNotNull { channel ->
        val systemChannel = notificationManager?.getNotificationChannel(channel.id)
        if (systemChannel?.importance == NotificationManager.IMPORTANCE_NONE) {
            channel.id to channel.title
        } else {
            null
        }
    }
    return ReminderHealth(
        notificationGranted = hasNotificationPermission(),
        blockedChannels = blocked,
        exactGranted = hasExactAlarmPermission(this),
        batteryUnrestricted = isBatteryUnrestricted(this),
    )
}

fun hasExactAlarmPermission(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
    val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return false
    return alarmManager.canScheduleExactAlarms()
}

fun isBatteryUnrestricted(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
    val powerManager = context.getSystemService(PowerManager::class.java) ?: return true
    return powerManager.isIgnoringBatteryOptimizations(context.packageName)
}

@Composable
fun rememberReminderHealth(): MutableState<ReminderHealth> {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val health = remember { mutableStateOf(context.readReminderHealth()) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                health.value = context.readReminderHealth()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return health
}

fun Context.openIssueTarget(issue: ReminderHealthIssue) {
    when (issue.kind) {
        ReminderIssueKind.NOTIFICATION_PERMISSION -> openAppNotificationSettings()
        ReminderIssueKind.CHANNEL_BLOCKED -> openChannelNotificationSettings(issue.channelId.orEmpty())
        ReminderIssueKind.EXACT_ALARM -> openExactAlarmSettings()
    }
}

fun Context.openChannelNotificationSettings(channelId: String) {
    val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        .putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    startActivitySafely(intent) { openAppNotificationSettings() }
}

fun Context.openExactAlarmSettings() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val intent = Intent(
            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
            Uri.parse("package:$packageName"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivitySafely(intent) { openAppDetailsSettings() }
    } else {
        openAppDetailsSettings()
    }
}

fun Context.openBatteryUnrestrictedSettings() {
    val request = Intent(
        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
        Uri.parse("package:$packageName"),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val fallback = {
        val list = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivitySafely(list) { openAppDetailsSettings() }
    }
    startActivitySafely(request, fallback)
}

fun Context.openAppDetailsSettings() {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.parse("package:$packageName"),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    startActivitySafely(intent)
}

private fun Context.startActivitySafely(intent: Intent, fallback: (() -> Unit)? = null) {
    runCatching { startActivity(intent) }
        .onFailure { error ->
            if (error is ActivityNotFoundException) fallback?.invoke()
        }
}