package com.local.lifebook.feature.focus

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.local.lifebook.core.database.entity.HabitEntity
import com.local.lifebook.core.designsystem.theme.GlassCard
import com.local.lifebook.core.model.FocusMode
import com.local.lifebook.core.settings.AppSettings
import com.local.lifebook.feature.focus.domain.FocusNoise
import com.local.lifebook.feature.focus.domain.FocusStats
import com.local.lifebook.feature.focus.domain.FocusStatus
import com.local.lifebook.feature.focus.domain.FocusTimerMath
import com.local.lifebook.feature.focus.domain.FocusTimerState
import com.local.lifebook.feature.focus.domain.label
import com.local.lifebook.core.designsystem.feedback.tapFeedback

/**
 * 专注页：番茄计时、白噪音、关联习惯与统计。
 * 计时逻辑在单例 Controller + 前台服务中，页面只负责展示与下发操作。
 */
@Composable
fun FocusScreen(
    modifier: Modifier = Modifier,
    viewModel: FocusViewModel = hiltViewModel(),
) {
    val timer by viewModel.timer.collectAsStateWithLifecycle()
    val habits by viewModel.habits.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()

    var showSettings by remember { mutableStateOf(false) }
    var confirmAbandon by remember { mutableStateOf(false) }

    ScreenOnEffect(enabled = settings.focusKeepScreenOn && timer.isRunning)

    Scaffold(modifier = modifier.fillMaxSize()) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Header(
                completedPomodoros = timer.completedPomodoros,
                onOpenSettings = { showSettings = true },
            )

            TimerCard(
                timer = timer,
                onToggle = viewModel::toggleTimer,
                onAbandon = { confirmAbandon = true },
            )

            if (!timer.isActive) {
                ModeSelector(timer = timer, onSelectMode = viewModel::selectMode)
                if (timer.mode == FocusMode.FOCUS) {
                    DurationSelector(timer = timer, settings = settings, onSelect = viewModel::selectMinutes)
                }
            }

            NoiseSelector(timer = timer, onSelectNoise = viewModel::selectNoise)

            HabitSelector(
                timer = timer,
                habits = habits,
                onSelectHabit = viewModel::selectHabit,
                onIncrementChange = viewModel::setIncrementHabit,
            )

            StatsSection(stats = stats)
        }
    }

    if (showSettings) {
        FocusSettingsDialog(
            settings = settings,
            onDismiss = { showSettings = false },
            onSave = { focus, shortBreak, longBreak, threshold, autoBreak, keepOn, vibrate ->
                viewModel.saveSettings(
                    focusMinutes = focus,
                    shortBreakMinutes = shortBreak,
                    longBreakMinutes = longBreak,
                    pomodorosBeforeLongBreak = threshold,
                    autoStartBreak = autoBreak,
                    keepScreenOn = keepOn,
                    vibrate = vibrate,
                )
                showSettings = false
            },
        )
    }

    if (confirmAbandon) {
        AlertDialog(
            modifier = Modifier.tapFeedback(),
            onDismissRequest = { confirmAbandon = false },
            title = { Text("放弃本次${timer.mode.label()}？") },
            text = { Text("已经进行的时间会记录为未完成，不计入专注统计。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmAbandon = false
                        viewModel.abandon()
                    },
                ) {
                    Text("放弃", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmAbandon = false }) { Text("继续计时") }
            },
        )
    }
}

/** 计时进行中按设置保持屏幕常亮，离开页面或暂停时恢复。 */
@Composable
private fun ScreenOnEffect(enabled: Boolean) {
    val view = LocalView.current
    DisposableEffect(enabled) {
        view.keepScreenOn = enabled
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
private fun Header(completedPomodoros: Int, onOpenSettings: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "专注",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = if (completedPomodoros > 0) {
                    "今天已完成 $completedPomodoros 个番茄"
                } else {
                    "一次只做一件事"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onOpenSettings) {
            Icon(Icons.Filled.Settings, contentDescription = "专注设置")
        }
    }
}

@Composable
private fun TimerCard(
    timer: FocusTimerState,
    onToggle: () -> Unit,
    onAbandon: () -> Unit,
) {
    val accent = if (timer.isFocus) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.tertiary
    }
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { timer.progress },
                    modifier = Modifier.size(240.dp),
                    color = accent,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeWidth = 10.dp,
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = timer.mode.label(),
                        style = MaterialTheme.typography.labelLarge,
                        color = accent,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = FocusTimerMath.formatTime(timer.remainingSeconds),
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = when (timer.status) {
                            FocusStatus.IDLE -> "准备开始"
                            FocusStatus.RUNNING -> "进行中"
                            FocusStatus.PAUSED -> "已暂停"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Button(
                onClick = onToggle,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Text(
                    text = when (timer.status) {
                        FocusStatus.IDLE -> if (timer.isFocus) "开始专注" else "开始休息"
                        FocusStatus.RUNNING -> "暂停"
                        FocusStatus.PAUSED -> "继续"
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            if (timer.isActive) {
                OutlinedButton(onClick = onAbandon, modifier = Modifier.fillMaxWidth()) {
                    Text("放弃本次${timer.mode.label()}")
                }
            }
        }
    }
}

@Composable
private fun ModeSelector(timer: FocusTimerState, onSelectMode: (FocusMode) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "模式",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FocusMode.entries.forEach { mode ->
                FilterChip(
                    selected = timer.mode == mode,
                    onClick = { onSelectMode(mode) },
                    label = { Text(mode.label()) },
                )
            }
        }
    }
}

@Composable
private fun DurationSelector(
    timer: FocusTimerState,
    settings: AppSettings,
    onSelect: (Int) -> Unit,
) {
    val currentMinutes = timer.plannedSeconds / 60
    val presets = remember(settings.focusDurationMinutes) {
        (listOf(25, 45, 60) + settings.focusDurationMinutes).distinct().sorted()
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "专注时长",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            presets.forEach { minutes ->
                FilterChip(
                    selected = currentMinutes == minutes,
                    onClick = { onSelect(minutes) },
                    label = { Text("$minutes 分钟") },
                )
            }
        }
    }
}

@Composable
private fun NoiseSelector(timer: FocusTimerState, onSelectNoise: (FocusNoise) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "白噪音（本地合成）",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FocusNoise.entries.forEach { noise ->
                FilterChip(
                    selected = timer.noise == noise,
                    onClick = { onSelectNoise(noise) },
                    label = { Text(noise.label) },
                )
            }
        }
    }
}

@Composable
private fun HabitSelector(
    timer: FocusTimerState,
    habits: List<HabitEntity>,
    onSelectHabit: (HabitEntity?) -> Unit,
    onIncrementChange: (Boolean) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "关联习惯",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (habits.isEmpty()) {
            Text(
                text = "暂无习惯，可先到习惯页创建",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Box {
                OutlinedButton(
                    onClick = { expanded = true },
                    enabled = !timer.isActive,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = timer.habitName ?: "不关联习惯",
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Start,
                    )
                    Text("选择")
                }
                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    modifier = Modifier.tapFeedback(),
                ) {
                    DropdownMenuItem(
                        text = { Text("不关联习惯") },
                        onClick = {
                            expanded = false
                            onSelectHabit(null)
                        },
                    )
                    habits.forEach { habit ->
                        DropdownMenuItem(
                            text = { Text(habit.name) },
                            onClick = {
                                expanded = false
                                onSelectHabit(habit)
                            },
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "完成后习惯 +1 次",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "专注结束时自动帮关联习惯打卡",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = timer.incrementHabit,
                    onCheckedChange = onIncrementChange,
                    enabled = timer.habitId != null,
                )
            }
        }
    }
}

@Composable
private fun StatsSection(stats: FocusStats) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "专注统计",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                StatCell(value = "${stats.todayMinutes}", label = "今日分钟", modifier = Modifier.weight(1f))
                StatCell(value = "${stats.todayPomodoros}", label = "今日番茄", modifier = Modifier.weight(1f))
                StatCell(value = "${stats.weekMinutes}", label = "本周分钟", modifier = Modifier.weight(1f))
                StatCell(value = "${stats.streakDays}", label = "连续天数", modifier = Modifier.weight(1f))
            }
            HorizontalDivider()
            Text(
                text = "今日时段分布",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HourlyChart(stats.hourlyMinutes)
            Text(
                text = "本周 ${stats.weekPomodoros} 个番茄 · 累计 ${stats.totalMinutes} 分钟 / ${stats.totalPomodoros} 个番茄",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StatCell(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HourlyChart(hourlyMinutes: List<Int>) {
    val max = hourlyMinutes.maxOrNull()?.coerceAtLeast(1) ?: 1
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(88.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            hourlyMinutes.forEach { minutes ->
                val fraction = (minutes.toFloat() / max).coerceIn(0.04f, 1f)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(fraction)
                            .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                            .background(
                                if (minutes > 0) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                            ),
                    )
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("0", "6", "12", "18", "24").forEachIndexed { index, label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = when (index) {
                        0 -> TextAlign.Start
                        4 -> TextAlign.End
                        else -> TextAlign.Center
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun FocusSettingsDialog(
    settings: AppSettings,
    onDismiss: () -> Unit,
    onSave: (
        focus: Int,
        shortBreak: Int,
        longBreak: Int,
        threshold: Int,
        autoStartBreak: Boolean,
        keepScreenOn: Boolean,
        vibrate: Boolean,
    ) -> Unit,
) {
    var focus by remember { mutableIntStateOf(settings.focusDurationMinutes) }
    var shortBreak by remember { mutableIntStateOf(settings.shortBreakMinutes) }
    var longBreak by remember { mutableIntStateOf(settings.longBreakMinutes) }
    var threshold by remember { mutableIntStateOf(settings.pomodorosBeforeLongBreak) }
    var autoStartBreak by remember { mutableStateOf(settings.autoStartBreak) }
    var keepScreenOn by remember { mutableStateOf(settings.focusKeepScreenOn) }
    var vibrate by remember { mutableStateOf(settings.focusVibrate) }

    AlertDialog(
        modifier = Modifier.tapFeedback(),
        onDismissRequest = onDismiss,
        title = { Text("专注设置") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                StepperRow(
                    label = "专注时长",
                    value = focus,
                    unit = "分钟",
                    range = 5..120,
                    onChange = { focus = it },
                )
                StepperRow(
                    label = "短休时长",
                    value = shortBreak,
                    unit = "分钟",
                    range = 1..30,
                    onChange = { shortBreak = it },
                )
                StepperRow(
                    label = "长休时长",
                    value = longBreak,
                    unit = "分钟",
                    range = 5..60,
                    onChange = { longBreak = it },
                )
                StepperRow(
                    label = "长休间隔",
                    value = threshold,
                    unit = "个番茄",
                    range = 2..8,
                    onChange = { threshold = it },
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                SwitchRow(
                    title = "自动开始休息",
                    subtitle = "专注结束后立即进入休息计时",
                    checked = autoStartBreak,
                    onCheckedChange = { autoStartBreak = it },
                )
                SwitchRow(
                    title = "保持屏幕常亮",
                    subtitle = "计时进行时不自动熄屏",
                    checked = keepScreenOn,
                    onCheckedChange = { keepScreenOn = it },
                )
                SwitchRow(
                    title = "完成时震动",
                    subtitle = "专注或休息结束时震动提醒",
                    checked = vibrate,
                    onCheckedChange = { vibrate = it },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(focus, shortBreak, longBreak, threshold, autoStartBreak, keepScreenOn, vibrate)
                },
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

@Composable
private fun StepperRow(
    label: String,
    value: Int,
    unit: String,
    range: IntRange,
    onChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            onClick = { onChange((value - 1).coerceIn(range)) },
            enabled = value > range.first,
        ) {
            Text("－")
        }
        Text(
            text = "$value $unit",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(72.dp),
        )
        TextButton(
            onClick = { onChange((value + 1).coerceIn(range)) },
            enabled = value < range.last,
        ) {
            Text("＋")
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
