package com.local.lifebook.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.local.lifebook.core.designsystem.component.SecondaryTopBar
import com.local.lifebook.core.designsystem.component.TonalChip
import com.local.lifebook.core.designsystem.theme.GlassCard
import com.local.lifebook.core.designsystem.theme.ThemePreset
import com.local.lifebook.core.reminder.NextReminder
import com.local.lifebook.core.reminder.NotificationChannels
import com.local.lifebook.core.reminder.ReminderHealth
import com.local.lifebook.core.reminder.ReminderHealthIssue
import com.local.lifebook.core.reminder.ReminderSelfCheckState
import com.local.lifebook.core.reminder.ReminderSetupSheet
import com.local.lifebook.core.reminder.SelfCheckOutcome
import com.local.lifebook.core.reminder.openAppNotificationSettings
import com.local.lifebook.core.reminder.openIssueTarget
import com.local.lifebook.core.reminder.rememberReminderHealth
import com.local.lifebook.core.settings.DarkModePreference
import com.local.lifebook.core.settings.LaunchTab
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

/** 设置页：提醒守护、提醒设置、外观、按键反馈、专注默认参数与数据入口。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenStats: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val selfCheck by viewModel.selfCheck.collectAsStateWithLifecycle()
    val nextReminder by viewModel.nextReminder.collectAsStateWithLifecycle()
    val health by rememberReminderHealth()
    val context = LocalContext.current
    val notificationGranted = health.notificationGranted
    var awaitingNotificationEnable by remember { mutableStateOf(false) }
    var previousNotificationGranted by remember { mutableStateOf(notificationGranted) }
    var selfCheckConfirm by remember { mutableStateOf(false) }
    var selfCheckBlocked by remember { mutableStateOf(false) }
    var showSetupSheet by remember { mutableStateOf(false) }
    var selfCheckHintDismissed by remember { mutableStateOf(false) }
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }

    // 从系统通知设置返回后，如果权限已恢复，按真实状态同步开关并重排提醒
    LaunchedEffect(notificationGranted) {
        if (notificationGranted && !previousNotificationGranted) {
            NotificationChannels.ensureAll(context)
            if (settings.notificationsEnabled) {
                viewModel.rescheduleReminders()
            } else if (awaitingNotificationEnable) {
                viewModel.setNotificationsEnabled(true)
            }
            awaitingNotificationEnable = false
        }
        previousNotificationGranted = notificationGranted
    }

    // 自检进行中每秒刷新倒计时并检查超时，停留在设置页也能自动切到「未送达」
    LaunchedEffect(selfCheck.isRunning, selfCheck.pendingFireAt) {
        if (!selfCheck.isRunning) return@LaunchedEffect
        while (true) {
            nowMillis = System.currentTimeMillis()
            viewModel.evaluateSelfCheck()
            delay(1_000L)
        }
    }

    // 新一轮自检开始时重新显示进行中提示
    LaunchedEffect(selfCheck.pendingFireAt) {
        if (selfCheck.pendingFireAt > 0L) selfCheckHintDismissed = false
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshReminderStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(modifier = modifier.fillMaxSize()) {
        SecondaryTopBar(title = "设置", onBack = onBack)
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                ReminderGuardCard(
                    enabled = settings.notificationsEnabled,
                    health = health,
                    nextReminder = nextReminder,
                    selfCheck = selfCheck,
                    selfCheckHintDismissed = selfCheckHintDismissed,
                    nowMillis = nowMillis,
                    onOpenIssue = { issue -> context.openIssueTarget(issue) },
                    onOpenSetupSheet = { showSetupSheet = true },
                    onSelfCheckClick = {
                        when {
                            selfCheck.isRunning -> selfCheckHintDismissed = false
                            !settings.notificationsEnabled || !health.notificationGranted ->
                                selfCheckBlocked = true
                            else -> selfCheckConfirm = true
                        }
                    },
                    onCancelSelfCheck = {
                        viewModel.cancelSelfCheck()
                        selfCheckHintDismissed = true
                    },
                    onDismissSelfCheckHint = { selfCheckHintDismissed = true },
                )
            }

            item {
                SettingsSection(title = "提醒设置") {
                    SettingSwitchRow(
                        title = "通知提醒",
                        description = when {
                            !settings.notificationsEnabled -> "已关闭，打开后按设定时间提醒"
                            !notificationGranted -> "系统通知权限未开启，待办、日程和纪念日不会弹出提醒"
                            else -> "关闭后不再弹出待办、日程与纪念日提醒"
                        },
                        checked = settings.notificationsEnabled && notificationGranted,
                        onCheckedChange = { enabled ->
                            when {
                                !enabled -> viewModel.setNotificationsEnabled(false)
                                notificationGranted -> viewModel.setNotificationsEnabled(true)
                                else -> {
                                    awaitingNotificationEnable = true
                                    context.openAppNotificationSettings()
                                }
                            }
                        },
                    )

                    if (settings.notificationsEnabled && !notificationGranted) {
                        TextButton(
                            onClick = { context.openAppNotificationSettings() },
                            contentPadding = PaddingValues(0.dp),
                        ) {
                            Text("去开启系统通知权限")
                        }
                    }

                    Text(
                        text = "新建事项默认提前提醒",
                        modifier = Modifier.padding(top = 12.dp),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        text = "新建待办和日程时自动采用，已有事项不受影响",
                        modifier = Modifier.padding(top = 2.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OptionChipRow(
                        options = remindMinuteOptions,
                        selectedValue = settings.defaultRemindMinutes,
                        onSelect = viewModel::setDefaultRemindMinutes,
                    )

                    Text(
                        text = "习惯补卡窗口",
                        modifier = Modifier.padding(top = 12.dp),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    OptionChipRow(
                        options = makeupWindowOptions,
                        selectedValue = settings.makeupWindowDays,
                        onSelect = viewModel::setMakeupWindowDays,
                    )
                }
            }

            item {
                SettingsSection(title = "外观") {
                    Text("主题色", style = MaterialTheme.typography.bodyLarge)
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        // 枚举首位即默认主题「墨白」，其余方案按声明顺序排列
                        val presets = ThemePreset.entries
                        presets.forEach { preset ->
                            TonalChip(
                                label = preset.label,
                                selected = settings.themePreset == preset.ordinal,
                                onClick = { viewModel.setThemePreset(preset.ordinal) },
                                leading = {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(preset.lightPrimary),
                                    )
                                },
                            )
                        }
                    }

                    Text(
                        text = "深色模式",
                        modifier = Modifier.padding(top = 12.dp),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Row(
                        modifier = Modifier.padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        darkModeOptions.forEach { (mode, label) ->
                            TonalChip(
                                label = label,
                                selected = settings.darkMode == mode,
                                onClick = { viewModel.setDarkMode(mode) },
                            )
                        }
                    }

                    SettingSwitchRow(
                        title = "动态取色",
                        description = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                            "开启后使用系统壁纸配色，主题色预设将不生效"
                        } else {
                            "需要 Android 12 及以上系统"
                        },
                        checked = settings.dynamicColor &&
                            android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S,
                        enabled = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S,
                        onCheckedChange = viewModel::setDynamicColor,
                    )

                    Text(
                        text = "启动页",
                        modifier = Modifier.padding(top = 12.dp),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        text = "打开应用时进入的页面，之后仍可在底部导航自由切换",
                        modifier = Modifier.padding(top = 2.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LaunchTab.entries.forEach { tab ->
                            TonalChip(
                                label = tab.label,
                                selected = settings.launchTab == tab,
                                onClick = { viewModel.setLaunchTab(tab) },
                            )
                        }
                    }
                }
            }

            item {
                SettingsSection(title = "按键反馈") {
                    SettingSwitchRow(
                        title = "按键声音",
                        description = "点击按钮和数字键盘时播放系统点击音",
                        checked = settings.buttonSoundEnabled,
                        onCheckedChange = viewModel::setButtonSoundEnabled,
                    )
                    SettingSwitchRow(
                        title = "按键震动",
                        description = "点击按钮和数字键盘时轻震反馈",
                        checked = settings.buttonHapticEnabled,
                        onCheckedChange = viewModel::setButtonHapticEnabled,
                    )
                }
            }

            item {
                SettingsSection(title = "专注默认参数") {
                    StepperRow(
                        title = "专注时长",
                        valueText = "${settings.focusDurationMinutes} 分钟",
                        onMinus = { viewModel.setFocusDurationMinutes(settings.focusDurationMinutes - 5) },
                        onPlus = { viewModel.setFocusDurationMinutes(settings.focusDurationMinutes + 5) },
                        canMinus = settings.focusDurationMinutes > 5,
                        canPlus = settings.focusDurationMinutes < 120,
                    )
                    StepperRow(
                        title = "短休息",
                        valueText = "${settings.shortBreakMinutes} 分钟",
                        onMinus = { viewModel.setShortBreakMinutes(settings.shortBreakMinutes - 1) },
                        onPlus = { viewModel.setShortBreakMinutes(settings.shortBreakMinutes + 1) },
                        canMinus = settings.shortBreakMinutes > 1,
                        canPlus = settings.shortBreakMinutes < 30,
                    )
                    StepperRow(
                        title = "长休息",
                        valueText = "${settings.longBreakMinutes} 分钟",
                        onMinus = { viewModel.setLongBreakMinutes(settings.longBreakMinutes - 5) },
                        onPlus = { viewModel.setLongBreakMinutes(settings.longBreakMinutes + 5) },
                        canMinus = settings.longBreakMinutes > 5,
                        canPlus = settings.longBreakMinutes < 60,
                    )
                    StepperRow(
                        title = "长休前番茄数",
                        valueText = "${settings.pomodorosBeforeLongBreak} 个",
                        onMinus = { viewModel.setPomodorosBeforeLongBreak(settings.pomodorosBeforeLongBreak - 1) },
                        onPlus = { viewModel.setPomodorosBeforeLongBreak(settings.pomodorosBeforeLongBreak + 1) },
                        canMinus = settings.pomodorosBeforeLongBreak > 2,
                        canPlus = settings.pomodorosBeforeLongBreak < 8,
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    SettingSwitchRow(
                        title = "自动开始休息",
                        description = "专注结束后直接进入休息倒计时",
                        checked = settings.autoStartBreak,
                        onCheckedChange = viewModel::setAutoStartBreak,
                    )
                    SettingSwitchRow(
                        title = "保持屏幕常亮",
                        description = "专注过程中不自动息屏",
                        checked = settings.focusKeepScreenOn,
                        onCheckedChange = viewModel::setFocusKeepScreenOn,
                    )
                    SettingSwitchRow(
                        title = "完成时震动",
                        description = "专注或休息结束时短震提醒",
                        checked = settings.focusVibrate,
                        onCheckedChange = viewModel::setFocusVibrate,
                    )

                    Text(
                        text = "默认白噪音",
                        modifier = Modifier.padding(top = 12.dp),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        noiseOptions.forEach { (value, label) ->
                            TonalChip(
                                label = label,
                                selected = settings.focusNoise == value,
                                onClick = { viewModel.setFocusNoise(value) },
                            )
                        }
                    }
                }
            }

            item {
                SettingsSection(title = "数据") {
                    DataEntryRow(
                        title = "备份与恢复",
                        description = "导出或恢复全部本地数据与设置",
                        onClick = onOpenBackup,
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    DataEntryRow(
                        title = "全局统计",
                        description = "查看记账、习惯、专注、待办与摘录汇总",
                        onClick = onOpenStats,
                    )
                }
            }

            item {
                SettingsSection(title = "关于") {
                    Text(
                        text = "生活簿 · 纯离线生活管理",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        text = "所有数据仅保存在本机，不申请联网权限。建议定期在「备份与恢复」中导出备份。",
                        modifier = Modifier.padding(top = 6.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    if (selfCheckConfirm) {
        AlertDialog(
            onDismissRequest = { selfCheckConfirm = false },
            title = { Text("提醒自检") },
            text = {
                Text("将在 1 分钟后发一条测试提醒。\n\n现在可以把生活簿从最近任务上滑清掉，验证清后台后能否准时收到。")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        selfCheckConfirm = false
                        selfCheckHintDismissed = false
                        viewModel.startSelfCheck()
                    },
                ) {
                    Text("开始自检")
                }
            },
            dismissButton = {
                TextButton(onClick = { selfCheckConfirm = false }) {
                    Text("取消")
                }
            },
        )
    }

    if (selfCheckBlocked) {
        AlertDialog(
            onDismissRequest = { selfCheckBlocked = false },
            title = { Text("先开启通知权限") },
            text = {
                Text(
                    when {
                        !settings.notificationsEnabled && !health.notificationGranted ->
                            "通知提醒已关闭，且系统通知权限未开启。请先开启通知提醒，并允许生活簿发送通知，再开始自检。"
                        !settings.notificationsEnabled ->
                            "通知提醒已在设置中关闭。请先开启通知提醒，再开始自检。"
                        else ->
                            "系统通知权限未开启，自检结果无法通过通知送达。请先允许生活簿发送通知，再开始自检。"
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        selfCheckBlocked = false
                        when {
                            !settings.notificationsEnabled && health.notificationGranted -> {
                                viewModel.setNotificationsEnabled(true)
                            }
                            !settings.notificationsEnabled -> {
                                awaitingNotificationEnable = true
                                context.openAppNotificationSettings()
                            }
                            else -> context.openAppNotificationSettings()
                        }
                    },
                ) {
                    Text("去开启")
                }
            },
            dismissButton = {
                TextButton(onClick = { selfCheckBlocked = false }) {
                    Text("取消")
                }
            },
        )
    }

    if (selfCheck.showResultDialog) {
        val outcome = selfCheck.resultOutcome
        AlertDialog(
            onDismissRequest = { viewModel.acknowledgeSelfCheck() },
            title = {
                Text(
                    when (outcome) {
                        SelfCheckOutcome.PASSED -> "提醒已送达通知栏"
                        SelfCheckOutcome.DELAYED -> "提醒有延迟"
                        else -> "自检未送达"
                    },
                )
            },
            text = {
                Text(
                    when (outcome) {
                        SelfCheckOutcome.PASSED ->
                            "如果刚才没有弹出横幅或没有响铃，请检查通知样式。"
                        SelfCheckOutcome.DELAYED ->
                            "测试提醒晚了 ${selfCheck.resultDelaySeconds} 秒送达，可能是省电或后台限制导致。"
                        else ->
                            "2 分钟内没有收到测试提醒。可能是生活簿被清后台或强行停止，或自启动未开启。请按设置方法检查后重试。"
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.acknowledgeSelfCheck()
                        showSetupSheet = true
                    },
                ) {
                    Text(
                        when (outcome) {
                            SelfCheckOutcome.PASSED -> "检查通知样式"
                            else -> "查看设置方法"
                        },
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.acknowledgeSelfCheck() }) {
                    Text("知道了")
                }
            },
        )
    }

    if (showSetupSheet) {
        ReminderSetupSheet(
            isFirstRun = false,
            onDismiss = { showSetupSheet = false },
        )
    }
}

@Composable
private fun ReminderGuardCard(
    enabled: Boolean,
    health: ReminderHealth,
    nextReminder: NextReminder?,
    selfCheck: ReminderSelfCheckState,
    selfCheckHintDismissed: Boolean,
    nowMillis: Long,
    onOpenIssue: (ReminderHealthIssue) -> Unit,
    onOpenSetupSheet: () -> Unit,
    onSelfCheckClick: () -> Unit,
    onCancelSelfCheck: () -> Unit,
    onDismissSelfCheckHint: () -> Unit,
) {
    val issues = health.hardIssues
    val badgeText = when {
        !enabled -> "提醒已关闭"
        issues.isNotEmpty() -> "还有 ${issues.size} 项待处理"
        else -> "基础项正常"
    }
    val badgeSoft: Color
    val badgeInk: Color
    when {
        !enabled -> {
            badgeSoft = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
            badgeInk = MaterialTheme.colorScheme.onSurfaceVariant
        }
        issues.isEmpty() -> {
            badgeSoft = Color(0xFFEBF1EC)
            badgeInk = Color(0xFF527A64)
        }
        else -> {
            badgeSoft = Color(0xFFF8EAE5)
            badgeInk = Color(0xFFB5684B)
        }
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "提醒守护",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(badgeSoft)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelMedium,
                        color = badgeInk,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            when {
                !enabled -> {
                    Text(
                        text = "通知提醒已关闭，待办、日程和纪念日到点都不会提醒。可在下方「提醒设置」中重新开启。",
                        modifier = Modifier.padding(top = 6.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                issues.isNotEmpty() -> {
                    issues.forEach { issue ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = issue.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                                Text(
                                    text = issue.description,
                                    modifier = Modifier.padding(top = 2.dp),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = { onOpenIssue(issue) }) {
                                Text(issue.actionLabel)
                            }
                        }
                    }
                }
                else -> {
                    Text(
                        text = "系统通知、提醒类别和精确闹钟正常；声音、悬浮和自启动请在系统设置中确认。",
                        modifier = Modifier.padding(top = 6.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

            Text(
                text = "下一条提醒",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = when {
                    !enabled -> "提醒已关闭"
                    nextReminder == null -> "暂无待触发的提醒"
                    else -> "${formatTriggerTime(nextReminder.triggerAt)} · " +
                        "${nextReminder.kindLabel}「${nextReminder.title}」"
                },
                modifier = Modifier.padding(top = 2.dp),
                style = MaterialTheme.typography.bodyLarge,
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

            SuggestionRow(
                title = "系统设置检查",
                description = "通知样式、后台保活、电池",
                actionText = "检查",
                actionEnabled = true,
                onAction = onOpenSetupSheet,
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onSelfCheckClick)
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "提醒自检",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        text = "1 分钟后发一条测试提醒，验证能否准时送达",
                        modifier = Modifier.padding(top = 2.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = selfCheckStatusText(selfCheck, nowMillis),
                    modifier = Modifier.padding(start = 8.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.End,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(start = 2.dp)
                        .size(18.dp),
                )
            }

            if (selfCheck.isRunning && !selfCheckHintDismissed) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .padding(12.dp),
                ) {
                    Column {
                        Text(
                            text = selfCheckHintTitle(selfCheck, nowMillis),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            text = "现在可以把生活簿从最近任务上滑清掉，看看清后台后还能不能准时收到。",
                            modifier = Modifier.padding(top = 4.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(onClick = onCancelSelfCheck) {
                                Text("取消自检")
                            }
                            TextButton(onClick = onDismissSelfCheckHint) {
                                Text("知道了")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SuggestionRow(
    title: String,
    description: String,
    actionText: String,
    actionEnabled: Boolean,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = description,
                modifier = Modifier.padding(top = 2.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(
            onClick = onAction,
            enabled = actionEnabled,
        ) {
            Text(actionText)
        }
    }
}

private val darkModeOptions = listOf(
    DarkModePreference.SYSTEM to "跟随系统",
    DarkModePreference.LIGHT to "浅色",
    DarkModePreference.DARK to "深色",
)

private val remindMinuteOptions = listOf(
    -1 to "不提醒",
    0 to "准时",
    5 to "提前 5 分钟",
    10 to "提前 10 分钟",
    15 to "提前 15 分钟",
    30 to "提前 30 分钟",
)

private val makeupWindowOptions = listOf(
    3 to "3 天",
    7 to "7 天",
    14 to "14 天",
    30 to "30 天",
)

private val noiseOptions = listOf(
    "SILENCE" to "静音",
    "WHITE" to "白噪音",
    "PINK" to "粉噪音",
    "BROWN" to "棕噪音",
)

private fun selfCheckStatusText(state: ReminderSelfCheckState, now: Long): String = when {
    state.isRunning && now >= state.pendingFireAt -> "进行中，等待送达…"
    state.isRunning ->
        "进行中，预计 ${formatHmTime(state.pendingFireAt)}（还有 ${selfCheckSecondsLeft(state, now)} 秒）"
    state.lastOutcome == SelfCheckOutcome.PASSED ->
        "上次：已送达 · ${formatTriggerTime(state.lastTestedAt)}"
    state.lastOutcome == SelfCheckOutcome.DELAYED ->
        "上次：延迟 ${state.lastDelaySeconds} 秒"
    state.lastOutcome == SelfCheckOutcome.FAILED -> "上次：未送达"
    else -> "开始自检"
}

private fun selfCheckSecondsLeft(state: ReminderSelfCheckState, now: Long): Long =
    ((state.pendingFireAt - now + 999L) / 1000L).coerceAtLeast(1L)

private fun selfCheckHintTitle(state: ReminderSelfCheckState, now: Long): String =
    if (now >= state.pendingFireAt) {
        "自检时间已到，正在等待送达…"
    } else {
        "自检提醒将在 ${formatHmTime(state.pendingFireAt)} 响起（还有 ${selfCheckSecondsLeft(state, now)} 秒）"
    }

private fun formatHmTime(millis: Long): String {
    if (millis <= 0L) return "--:--"
    return Instant.ofEpochMilli(millis)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("HH:mm"))
}

private fun formatTriggerTime(triggerAt: Long): String {
    if (triggerAt <= 0L) return "--"
    val zone = ZoneId.systemDefault()
    val date = Instant.ofEpochMilli(triggerAt).atZone(zone).toLocalDate()
    val today = Instant.ofEpochMilli(System.currentTimeMillis()).atZone(zone).toLocalDate()
    val time = formatHmTime(triggerAt)
    return when (date) {
        today -> "今天 $time"
        today.plusDays(1) -> "明天 $time"
        today.plusDays(2) -> "后天 $time"
        else -> "${date.monthValue}月${date.dayOfMonth}日 $time"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit,
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Column(modifier = Modifier.padding(top = 8.dp)) { content() }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            Text(
                text = description,
                modifier = Modifier.padding(top = 2.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
        )
    }
}

@Composable
private fun StepperRow(
    title: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    canMinus: Boolean,
    canPlus: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
        )
        TextButton(onClick = onMinus, enabled = canMinus) {
            Text(text = "−", style = MaterialTheme.typography.titleMedium)
        }
        Text(
            text = valueText,
            modifier = Modifier.widthIn(min = 64.dp),
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
        )
        TextButton(onClick = onPlus, enabled = canPlus) {
            Text(text = "+", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OptionChipRow(
    options: List<Pair<Int, String>>,
    selectedValue: Int,
    onSelect: (Int) -> Unit,
) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (value, label) ->
            TonalChip(
                label = label,
                selected = selectedValue == value,
                onClick = { onSelect(value) },
            )
        }
    }
}

@Composable
private fun DataEntryRow(
    title: String,
    description: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = description,
                modifier = Modifier.padding(top = 2.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}