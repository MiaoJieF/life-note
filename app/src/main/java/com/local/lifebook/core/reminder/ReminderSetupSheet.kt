package com.local.lifebook.core.reminder

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * 统一的系统设置检查弹层。
 * 只展示可执行的系统入口，不展示应用无法读取的声音、振动、悬浮、锁屏状态。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderSetupSheet(
    isFirstRun: Boolean = false,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val health by rememberReminderHealth()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text(
                text = if (isFirstRun) "让提醒能弹出" else "系统设置检查",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = if (isFirstRun) {
                    "系统通知权限已开启。下面这些开关系统不会告诉应用，需要你点开确认。"
                } else {
                    "下面这些开关系统不会告诉应用，需要你点开确认。"
                },
                modifier = Modifier.padding(top = 6.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Text(
                text = "通知样式",
                modifier = Modifier.padding(top = 18.dp),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "每个类别都要打开「声音、振动、悬浮通知、锁屏显示」。",
                modifier = Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(modifier = Modifier.padding(top = 4.dp)) {
                ReminderChannel.entries.forEach { channel ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { context.openChannelNotificationSettings(channel.id) }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = channel.title,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            text = "去设置",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

            Text(
                text = "后台保活",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "1. 最近任务里长按生活簿卡片，点「锁定」\n" +
                    "2. 手机管家 → 应用管理 → 生活簿 → 自启动：允许\n" +
                    "3. 应用信息 → 省电策略 → 无限制",
                modifier = Modifier.padding(top = 6.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "电池无限制",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        text = if (health.batteryUnrestricted) {
                            "已设置：系统不会在省电时限制提醒"
                        } else {
                            "省电模式下提醒可能延后"
                        },
                        modifier = Modifier.padding(top = 2.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!health.batteryUnrestricted) {
                    TextButton(onClick = { context.openBatteryUnrestrictedSettings() }) {
                        Text("去设置")
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isFirstRun) {
                    TextButton(onClick = onDismiss) {
                        Text("稍后再说")
                    }
                }
                TextButton(
                    onClick = {
                        context.openAppNotificationSettings()
                        if (isFirstRun) onDismiss()
                    },
                ) {
                    Text("打开通知管理")
                }
                if (!isFirstRun) {
                    TextButton(onClick = onDismiss) {
                        Text("知道了")
                    }
                }
            }
        }
    }
}