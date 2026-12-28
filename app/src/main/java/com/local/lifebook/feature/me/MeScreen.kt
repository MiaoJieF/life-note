package com.local.lifebook.feature.me

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.local.lifebook.core.designsystem.component.LifeCircleIconButton
import com.local.lifebook.core.designsystem.component.LifeSectionHeader
import com.local.lifebook.core.designsystem.theme.GlassCard
import com.local.lifebook.core.designsystem.theme.LifeBookRadius
import com.local.lifebook.core.designsystem.theme.LifeBookSpacing
import com.local.lifebook.core.designsystem.theme.ThemePreset
import com.local.lifebook.core.designsystem.theme.themePresetOf
import com.local.lifebook.core.reminder.NotificationChannels
import com.local.lifebook.core.reminder.ReminderBannerCard
import com.local.lifebook.core.reminder.ReminderIssueKind
import com.local.lifebook.core.reminder.openIssueTarget
import com.local.lifebook.core.reminder.rememberReminderHealth
import com.local.lifebook.feature.me.domain.MeAggregator

/**
 * 我的：把所有低频但重要的工具与数据入口从今日页收拢到这里。
 * 每张卡都带一句实时状态（由本地数据库聚合），点进去即知能看到什么。
 */
@Composable
fun MeScreen(
    onOpenTodo: () -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenAnniversary: () -> Unit,
    onOpenDiary: () -> Unit,
    onOpenWeight: () -> Unit,
    onOpenFocus: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (state.loading) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val summary = state.summary
    val settings = state.settings
    val context = LocalContext.current
    val health by rememberReminderHealth()
    val notificationGranted = health.notificationGranted
    var previousNotificationGranted by remember { mutableStateOf(notificationGranted) }

    // 从系统通知设置返回且权限已恢复时，按真实状态重排提醒
    LaunchedEffect(notificationGranted) {
        if (notificationGranted && !previousNotificationGranted && settings.notificationsEnabled) {
            NotificationChannels.ensureAll(context)
            viewModel.rescheduleReminders()
        }
        previousNotificationGranted = notificationGranted
    }

    val versionName = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull().orEmpty()
    }
    val themeLabel = themePresetOf(settings.themePreset).label

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = LifeBookSpacing.Screen,
            end = LifeBookSpacing.Screen,
            top = 8.dp,
            bottom = 96.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "我的",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 30.sp,
                        lineHeight = 38.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                LifeCircleIconButton(
                    icon = Icons.Rounded.Tune,
                    contentDescription = "设置",
                    onClick = onOpenSettings,
                )
            }
        }

        val issues = health.hardIssues
        if (settings.notificationsEnabled && issues.isNotEmpty()) {
            val bannerTitle: String
            val bannerDescription: String
            val bannerAction: String
            val onBannerClick: () -> Unit
            if (issues.size >= 2) {
                bannerTitle = "提醒还没准备好"
                bannerDescription = "还有 ${issues.size} 项设置会影响提醒送达"
                bannerAction = "去处理"
                onBannerClick = onOpenSettings
            } else {
                val issue = issues.first()
                bannerTitle = if (issue.kind == ReminderIssueKind.NOTIFICATION_PERMISSION) {
                    "通知权限未开启"
                } else {
                    issue.title
                }
                bannerDescription = issue.description
                bannerAction = issue.actionLabel
                onBannerClick = { context.openIssueTarget(issue) }
            }
            item {
                ReminderBannerCard(
                    title = bannerTitle,
                    description = bannerDescription,
                    actionLabel = bannerAction,
                    onClick = onBannerClick,
                )
            }
        }

        item {
            LifeSectionHeader(title = "规划与记录")
        }

        item {
            MeToolRow {
                MeToolCard(
                    title = "待办",
                    status = MeAggregator.todoText(summary.todoPending),
                    icon = Icons.Filled.Checklist,
                    tone = MeTones.Blue,
                    onClick = onOpenTodo,
                    modifier = Modifier.weight(1f),
                )
                MeToolCard(
                    title = "日程",
                    status = MeAggregator.scheduleText(summary.scheduleToday),
                    icon = Icons.Filled.CalendarMonth,
                    tone = MeTones.Bronze,
                    onClick = onOpenSchedule,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            MeToolRow {
                MeToolCard(
                    title = "纪念日",
                    status = summary.anniversaryText,
                    icon = Icons.Rounded.Favorite,
                    tone = MeTones.Terra,
                    onClick = onOpenAnniversary,
                    modifier = Modifier.weight(1f),
                )
                MeToolCard(
                    title = "日记",
                    status = summary.diaryText,
                    icon = Icons.AutoMirrored.Filled.MenuBook,
                    tone = MeTones.Sage,
                    onClick = onOpenDiary,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            MeToolRow {
                MeToolCard(
                    title = "体重",
                    status = summary.weightText,
                    icon = Icons.Filled.MonitorWeight,
                    tone = MeTones.Slate,
                    onClick = onOpenWeight,
                    modifier = Modifier.weight(1f),
                )
                MeToolCard(
                    title = "专注",
                    status = MeAggregator.focusText(summary.focusMinutesToday),
                    icon = Icons.Filled.TrackChanges,
                    tone = MeTones.Ink,
                    onClick = onOpenFocus,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(2.dp))
            LifeSectionHeader(title = "回顾与数据")
        }

        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(LifeBookRadius.Card),
                contentPadding = PaddingValues(vertical = 4.dp),
            ) {
                MeDataRow(
                    title = "综合统计",
                    status = "本月 ${summary.monthlyRecords} 条记录",
                    icon = Icons.Filled.Insights,
                    onClick = onOpenStats,
                )
                HorizontalDivider(
                    modifier = Modifier.padding(start = 58.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                )
                MeDataRow(
                    title = "数据备份",
                    status = if (settings.autoBackupEnabled) "自动备份已开启" else "自动备份已关闭",
                    icon = Icons.Filled.Save,
                    onClick = onOpenBackup,
                )
                HorizontalDivider(
                    modifier = Modifier.padding(start = 58.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                )
                MeDataRow(
                    title = "设置",
                    status = "$themeLabel · 启动页 ${settings.launchTab.label}",
                    icon = Icons.Filled.Settings,
                    onClick = onOpenSettings,
                )
            }
        }

        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(LifeBookRadius.Card),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MeTones.Bronze.soft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MeTones.Bronze.ink,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 12.dp),
                    ) {
                        Text(
                            text = "数据只属于你",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "所有记录仅保存在本机 · 自动备份${
                                if (settings.autoBackupEnabled) "已开启" else "已关闭"
                            }",
                            modifier = Modifier.padding(top = 2.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (versionName.isNotBlank()) {
                        Text(
                            text = "v$versionName",
                            modifier = Modifier.padding(end = 48.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MeToolRow(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

@Composable
private fun MeToolCard(
    title: String,
    status: String,
    icon: ImageVector,
    tone: ToolTone,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val bubbleColor = if (dark) tone.ink.copy(alpha = 0.24f) else tone.soft
    val iconColor = if (dark) lerp(tone.ink, Color.White, 0.35f) else tone.ink
    GlassCard(
        modifier = modifier.height(96.dp),
        shape = RoundedCornerShape(20.dp),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(bubbleColor),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp),
                horizontalAlignment = Alignment.End,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = status,
                    modifier = Modifier.padding(top = 3.dp),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun MeDataRow(
    title: String,
    status: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        Text(
            text = title,
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = status,
            modifier = Modifier.padding(start = 8.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier
                .padding(start = 2.dp)
                .size(18.dp),
        )
    }
}

private data class ToolTone(val soft: Color, val ink: Color)

private object MeTones {
    val Blue = ToolTone(Color(0xFFEAF1F4), Color(0xFF4F6F85))
    val Bronze = ToolTone(Color(0xFFF5EDE4), Color(0xFF9A785A))
    val Terra = ToolTone(Color(0xFFF8EAE5), Color(0xFFB5684B))
    val Sage = ToolTone(Color(0xFFEBF1EC), Color(0xFF527A64))
    val Slate = ToolTone(Color(0xFFEDF1F4), Color(0xFF577489))
    val Ink = ToolTone(Color(0xFFF0EDE8), Color(0xFF5E5A52))
}