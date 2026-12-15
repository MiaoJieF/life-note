package com.local.lifebook.feature.settings

import android.Manifest
import android.app.AlarmManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.local.lifebook.core.designsystem.theme.GlassCard
import com.local.lifebook.core.designsystem.theme.ThemePreset
import com.local.lifebook.core.settings.DarkModePreference

/** 设置页：外观、提醒、习惯、专注默认参数与数据入口。 */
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
    val context = LocalContext.current
    var canScheduleExact by remember { mutableStateOf(hasExactAlarmPermission(context)) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                canScheduleExact = hasExactAlarmPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted -> if (granted) viewModel.setNotificationsEnabled(true) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                }
                Text(text = "设置", style = MaterialTheme.typography.titleLarge)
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
                ) {
                    // 默认主题固定排在最前，其余按枚举声明顺序；不改动枚举本身，避免已保存的序号错位
                    val presets = listOf(ThemePreset.BLUE_WHITE) +
                        ThemePreset.entries.filter { it != ThemePreset.BLUE_WHITE }
                    presets.forEach { preset ->
                        FilterChip(
                            selected = settings.themePreset == preset.ordinal,
                            onClick = { viewModel.setThemePreset(preset.ordinal) },
                            label = { Text(preset.label) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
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
                        FilterChip(
                            selected = settings.darkMode == mode,
                            onClick = { viewModel.setDarkMode(mode) },
                            label = { Text(label) },
                        )
                    }
                }

                SettingSwitchRow(
                    title = "动态取色",
                    description = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        "开启后使用系统壁纸配色，主题色预设将不生效"
                    } else {
                        "需要 Android 12 及以上系统"
                    },
                    checked = settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                    enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                    onCheckedChange = viewModel::setDynamicColor,
                )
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
            SettingsSection(title = "提醒与通知") {
                SettingSwitchRow(
                    title = "通知提醒",
                    description = "关闭后不再弹出待办、日程与纪念日提醒",
                    checked = settings.notificationsEnabled,
                    onCheckedChange = { enabled ->
                        val needsPermission = enabled &&
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS,
                            ) != PackageManager.PERMISSION_GRANTED
                        if (needsPermission) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            viewModel.setNotificationsEnabled(enabled)
                        }
                    },
                )

                Text(
                    text = "新建事项默认提前提醒",
                    modifier = Modifier.padding(top = 12.dp),
                    style = MaterialTheme.typography.bodyLarge,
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

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Text(
                        text = if (canScheduleExact) {
                            "精确提醒已授权"
                        } else {
                            "未授权精确提醒，提醒可能延迟几分钟"
                        },
                        modifier = Modifier.padding(top = 12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!canScheduleExact) {
                        TextButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(
                                            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                            Uri.parse("package:${context.packageName}"),
                                        ),
                                    )
                                }
                            },
                        ) {
                            Text("去授权精确提醒")
                        }
                    }
                }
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
                ) {
                    noiseOptions.forEach { (value, label) ->
                        FilterChip(
                            selected = settings.focusNoise == value,
                            onClick = { viewModel.setFocusNoise(value) },
                            label = { Text(label) },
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
                    description = "查看记账、习惯、专注、待办与读书汇总",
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

private val darkModeOptions = listOf(
    DarkModePreference.SYSTEM to "跟随系统",
    DarkModePreference.LIGHT to "浅色",
    DarkModePreference.DARK to "深色",
)

private val remindMinuteOptions = listOf(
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
    ) {
        options.forEach { (value, label) ->
            FilterChip(
                selected = selectedValue == value,
                onClick = { onSelect(value) },
                label = { Text(label) },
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

private fun hasExactAlarmPermission(context: android.content.Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
    val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return false
    return alarmManager.canScheduleExactAlarms()
}
