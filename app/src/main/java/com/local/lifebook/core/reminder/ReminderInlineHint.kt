package com.local.lifebook.core.reminder

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * 新建/编辑事项页的提醒轻提示：只提示当前事项选用的渠道，不阻断保存。
 * 同一时刻只展示优先级最高的一个硬性问题，全部正常时不显示。
 */
@Composable
fun ReminderInlineHint(
    health: ReminderHealth,
    notificationsEnabled: Boolean,
    channel: ReminderChannel,
    onEnableNotifications: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val issue = when {
        !notificationsEnabled -> InlineIssue(
            text = "通知提醒已在设置中关闭，保存后到点不会提醒",
            action = "去开启",
            onClick = onEnableNotifications,
        )
        !health.notificationGranted -> InlineIssue(
            text = "系统通知权限未开启，保存后到点不会弹出提醒",
            action = "去开启",
            onClick = { context.openAppNotificationSettings() },
        )
        health.channelIssueFor(channel) != null -> InlineIssue(
            text = "「${channel.title}」已在系统里关闭，保存后到点不会弹出提醒",
            action = "去开启",
            onClick = { context.openChannelNotificationSettings(channel.id) },
        )
        !health.exactGranted -> InlineIssue(
            text = "精确提醒未授权，提醒可能延迟几分钟",
            action = "去开启",
            onClick = { context.openExactAlarmSettings() },
        )
        else -> null
    } ?: return

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.NotificationsOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = issue.text,
            modifier = Modifier
                .weight(1f)
                .padding(start = 8.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = issue.action,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = issue.onClick)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

private data class InlineIssue(
    val text: String,
    val action: String,
    val onClick: () -> Unit,
)