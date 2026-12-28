package com.local.lifebook.feature.focus

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.local.lifebook.core.database.entity.HabitEntity
import com.local.lifebook.core.designsystem.feedback.tapFeedback
import com.local.lifebook.core.model.FocusMode
import com.local.lifebook.core.settings.AppSettings
import com.local.lifebook.feature.focus.domain.FocusNoise
import com.local.lifebook.feature.focus.domain.FocusStats
import com.local.lifebook.feature.focus.domain.FocusStatus
import com.local.lifebook.feature.focus.domain.FocusTimerMath
import com.local.lifebook.feature.focus.domain.FocusTimerState
import com.local.lifebook.feature.focus.domain.label

// 专注页采用独立于主题的深墨沉浸皮肤：完全可控的对比度，避免浅色主题下黑底浅环失效。
private val FocusBgTop = Color(0xFF171B1C)
private val FocusBgBottom = Color(0xFF232A2B)
private val FocusSurface = Color(0xFF252C2D)
private val FocusSurfaceHi = Color(0xFF323B3C)
private val FocusText = Color(0xFFF4EFE6)
private val FocusTextMuted = Color(0xFFA7B1AE)
private val FocusBronze = Color(0xFFC99C6D)
private val FocusBronzeInk = Color(0xFF241B12)
private val FocusDanger = Color(0xFFE7A18F)

/**
 * 专注页：沉浸式深墨全屏番茄计时，保留模式、时长、环境音与关联习惯。
 * 计时逻辑在单例 Controller + 前台服务中，退出本页不打断计时。
 */
@Composable
fun FocusScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FocusViewModel = hiltViewModel(),
) {
    val timer by viewModel.timer.collectAsStateWithLifecycle()
    val habits by viewModel.habits.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()

    var showSettings by remember { mutableStateOf(false) }
    var showOptions by remember { mutableStateOf(false) }
    var confirmAbandon by remember { mutableStateOf(false) }

    LaunchedEffect(timer.isActive) {
        if (timer.isActive) showOptions = false
    }

    ImmersiveSystemBarsEffect()
    ScreenOnEffect(enabled = settings.focusKeepScreenOn && timer.isRunning)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(FocusBgTop, FocusBgBottom))),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 8.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            FocusTopBar(
                completedPomodoros = timer.completedPomodoros,
                onBack = onBack,
                onOpenSettings = { showSettings = true },
            )

            Spacer(modifier = Modifier.height(18.dp))

            FocusModeCapsule(
                timer = timer,
                onClick = { if (!timer.isActive) showOptions = true },
            )

            Spacer(modifier = Modifier.height(22.dp))

            FocusTimerRing(timer = timer)

            Spacer(modifier = Modifier.height(14.dp))

            FocusHabitCapsule(
                timer = timer,
                onClick = { if (!timer.isActive) showOptions = true },
            )

            Spacer(modifier = Modifier.height(18.dp))

            FocusTodayStats(stats = stats)

            Spacer(modifier = Modifier.height(22.dp))

            FocusModeSegmented(
                timer = timer,
                onSelectMode = { mode ->
                    if (!timer.isActive) viewModel.selectMode(mode)
                },
            )

            Spacer(modifier = Modifier.height(12.dp))

            FocusNoiseChips(
                selected = timer.noise,
                onSelectNoise = viewModel::selectNoise,
            )

            Spacer(modifier = Modifier.height(22.dp))

            FocusControls(
                timer = timer,
                onToggle = viewModel::toggleTimer,
                onAbandon = { confirmAbandon = true },
            )
        }
    }

    if (showOptions && !timer.isActive) {
        FocusOptionsSheet(
            timer = timer,
            settings = settings,
            habits = habits,
            onSelectMode = viewModel::selectMode,
            onSelectMinutes = viewModel::selectMinutes,
            onSelectNoise = viewModel::selectNoise,
            onSelectHabit = viewModel::selectHabit,
            onIncrementChange = viewModel::setIncrementHabit,
            onDismiss = { showOptions = false },
        )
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
        FocusConfirmDialog(
            title = "放弃本次${timer.mode.label()}？",
            message = "已经进行的时间会记录为未完成，不计入专注统计。",
            confirmLabel = "放弃",
            dismissLabel = "继续计时",
            onConfirm = {
                confirmAbandon = false
                viewModel.abandon()
            },
            onDismiss = { confirmAbandon = false },
        )
    }
}

/** 沉浸页深色背景需要浅色状态栏/导航栏图标，离开时恢复进入前的设置。 */
@Composable
private fun ImmersiveSystemBarsEffect() {
    val context = LocalContext.current
    val view = LocalView.current
    if (!view.isInEditMode) {
        DisposableEffect(view) {
            val window = context.findActivity()?.window
            val controller = window?.let { WindowCompat.getInsetsController(it, view) }
            val originalLightStatus = controller?.isAppearanceLightStatusBars ?: true
            val originalLightNav = controller?.isAppearanceLightNavigationBars ?: true
            controller?.isAppearanceLightStatusBars = false
            controller?.isAppearanceLightNavigationBars = false
            onDispose {
                controller?.isAppearanceLightStatusBars = originalLightStatus
                controller?.isAppearanceLightNavigationBars = originalLightNav
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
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
private fun FocusTopBar(
    completedPomodoros: Int,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FocusCircleButton(
            icon = Icons.Rounded.ArrowBack,
            contentDescription = "返回",
            onClick = onBack,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
        ) {
            Text(
                text = "专注",
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = FocusText,
            )
            Text(
                text = if (completedPomodoros > 0) {
                    "今天已完成 $completedPomodoros 个番茄"
                } else {
                    "一次只做一件事"
                },
                fontSize = 12.sp,
                color = FocusTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        FocusCircleButton(
            icon = Icons.Rounded.MoreHoriz,
            contentDescription = "专注设置",
            onClick = onOpenSettings,
        )
    }
}

@Composable
private fun FocusCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(FocusSurface)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = FocusText,
            modifier = Modifier.size(21.dp),
        )
    }
}

@Composable
private fun FocusModeCapsule(
    timer: FocusTimerState,
    onClick: () -> Unit,
) {
    val minutes = timer.plannedSeconds / 60
    val title = when (timer.mode) {
        FocusMode.FOCUS -> "深度专注"
        FocusMode.SHORT_BREAK -> "短休"
        FocusMode.LONG_BREAK -> "长休"
    }
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(FocusSurface)
            .clickable(enabled = !timer.isActive, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .background(FocusBronze, CircleShape),
        )
        Text(
            text = "$title · $minutes 分钟",
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = FocusText,
            maxLines = 1,
        )
    }
}

@Composable
private fun FocusTimerRing(timer: FocusTimerState) {
    val statusText = when (timer.status) {
        FocusStatus.IDLE -> if (timer.isFocus) "准备开始" else "准备休息"
        FocusStatus.RUNNING -> if (timer.isFocus) "正在专注" else "正在休息"
        FocusStatus.PAUSED -> "已暂停"
    }
    Box(
        modifier = Modifier.size(252.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(
            progress = { timer.progress },
            modifier = Modifier.size(252.dp),
            color = FocusBronze,
            trackColor = Color(0xFF353E3F),
            strokeWidth = 7.dp,
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = FocusTimerMath.formatTime(timer.remainingSeconds),
                fontSize = 52.sp,
                lineHeight = 56.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.sp,
                color = FocusText,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(
                            color = if (timer.status == FocusStatus.RUNNING) FocusBronze else FocusTextMuted,
                            shape = CircleShape,
                        ),
                )
                Text(
                    text = statusText,
                    fontSize = 13.sp,
                    color = if (timer.status == FocusStatus.RUNNING) FocusBronze else FocusTextMuted,
                )
            }
        }
    }
}

@Composable
private fun FocusHabitCapsule(
    timer: FocusTimerState,
    onClick: () -> Unit,
) {
    val hasHabit = timer.habitId != null
    val label = when {
        !hasHabit -> "未关联习惯"
        timer.isActive && !timer.incrementHabit -> "关联习惯 · ${timer.habitName}"
        else -> "完成后打卡 · ${timer.habitName}"
    }
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(FocusSurface)
            .clickable(enabled = !timer.isActive, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = if (hasHabit) FocusBronze else FocusTextMuted,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            fontSize = 13.sp,
            color = if (hasHabit) FocusText else FocusTextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FocusTodayStats(stats: FocusStats) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = FocusSurface,
        contentColor = FocusText,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
        ) {
            FocusStatCell("${stats.todayMinutes}", "今日分钟", Modifier.weight(1f))
            FocusStatCell("${stats.todayPomodoros}", "今日番茄", Modifier.weight(1f))
            FocusStatCell("${stats.streakDays}", "连续天数", Modifier.weight(1f))
        }
    }
}

@Composable
private fun FocusStatCell(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = FocusText,
        )
        Text(
            text = label,
            fontSize = 11.sp,
            color = FocusTextMuted,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

@Composable
private fun FocusModeSegmented(
    timer: FocusTimerState,
    onSelectMode: (FocusMode) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(FocusSurface)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FocusMode.entries.forEach { mode ->
            val selected = timer.mode == mode
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) FocusBronze else Color.Transparent)
                    .clickable(enabled = !timer.isActive) { onSelectMode(mode) }
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = mode.label(),
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = when {
                        selected -> FocusBronzeInk
                        timer.isActive -> FocusTextMuted.copy(alpha = 0.5f)
                        else -> FocusTextMuted
                    },
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun FocusNoiseChips(
    selected: FocusNoise,
    onSelectNoise: (FocusNoise) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = "环境音",
            fontSize = 11.sp,
            color = FocusTextMuted,
            modifier = Modifier.padding(start = 4.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FocusNoise.entries.forEach { noise ->
                val isSelected = selected == noise
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isSelected) FocusBronze else FocusSurface)
                        .clickable { onSelectNoise(noise) }
                        .padding(horizontal = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = noise.label,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) FocusBronzeInk else FocusTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun FocusControls(
    timer: FocusTimerState,
    onToggle: () -> Unit,
    onAbandon: () -> Unit,
) {
    if (timer.isActive) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(
                onClick = onAbandon,
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp),
                shape = CircleShape,
                border = BorderStroke(1.dp, FocusSurfaceHi),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = FocusTextMuted),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Stop,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "结束", fontSize = 15.sp)
            }
            Button(
                onClick = onToggle,
                modifier = Modifier
                    .weight(1.5f)
                    .height(56.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = FocusBronze,
                    contentColor = FocusBronzeInk,
                ),
            ) {
                Icon(
                    imageVector = if (timer.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (timer.isRunning) "暂停" else "继续",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    } else {
        Button(
            onClick = onToggle,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = FocusBronze,
                contentColor = FocusBronzeInk,
            ),
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(21.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (timer.isFocus) "开始专注" else "开始休息",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FocusOptionsSheet(
    timer: FocusTimerState,
    settings: AppSettings,
    habits: List<HabitEntity>,
    onSelectMode: (FocusMode) -> Unit,
    onSelectMinutes: (Int) -> Unit,
    onSelectNoise: (FocusNoise) -> Unit,
    onSelectHabit: (HabitEntity?) -> Unit,
    onIncrementChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = FocusSurface,
        contentColor = FocusText,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(FocusSurfaceHi),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "专注选项",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FocusText,
                    )
                    Text(
                        text = "模式、时长、环境音与关联习惯",
                        fontSize = 12.sp,
                        color = FocusTextMuted,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                TextButton(
                    onClick = onDismiss,
                    colors = ButtonDefaults.textButtonColors(contentColor = FocusBronze),
                ) {
                    Text("完成", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            FocusOptionSection(title = "模式") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FocusMode.entries.forEach { mode ->
                        FocusChoiceChip(
                            label = mode.label(),
                            selected = timer.mode == mode,
                            onClick = { onSelectMode(mode) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            if (timer.mode == FocusMode.FOCUS) {
                val currentMinutes = timer.plannedSeconds / 60
                val presets = remember(settings.focusDurationMinutes) {
                    (listOf(25, 45, 60) + settings.focusDurationMinutes).distinct().sorted()
                }
                FocusOptionSection(title = "专注时长") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        presets.forEach { minutes ->
                            FocusChoiceChip(
                                label = "$minutes 分钟",
                                selected = currentMinutes == minutes,
                                onClick = { onSelectMinutes(minutes) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            FocusOptionSection(title = "环境音（本地合成）") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FocusNoise.entries.forEach { noise ->
                        FocusChoiceChip(
                            label = noise.label,
                            selected = timer.noise == noise,
                            onClick = { onSelectNoise(noise) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            FocusOptionSection(title = "关联习惯") {
                if (habits.isEmpty()) {
                    Text(
                        text = "暂无习惯，可先到习惯页创建",
                        fontSize = 13.sp,
                        color = FocusTextMuted,
                    )
                } else {
                    var expanded by remember { mutableStateOf(false) }
                    Box {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(FocusSurfaceHi)
                                .clickable(enabled = !timer.isActive) { expanded = true }
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = timer.habitName ?: "不关联习惯",
                                modifier = Modifier.weight(1f),
                                fontSize = 15.sp,
                                color = if (timer.habitId != null) FocusText else FocusTextMuted,
                            )
                            Text(
                                text = if (expanded) "收起" else "选择",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (timer.isActive) FocusTextMuted.copy(alpha = 0.5f) else FocusBronze,
                            )
                        }
                        DropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false },
                            containerColor = FocusSurface,
                            modifier = Modifier.tapFeedback(),
                        ) {
                            DropdownMenuItem(
                                text = { Text("不关联习惯", color = FocusText) },
                                onClick = {
                                    expanded = false
                                    onSelectHabit(null)
                                },
                            )
                            habits.forEach { habit ->
                                DropdownMenuItem(
                                    text = { Text(habit.name, color = FocusText) },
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
                                fontSize = 14.sp,
                                color = FocusText,
                            )
                            Text(
                                text = "专注结束时自动帮关联习惯打卡",
                                fontSize = 12.sp,
                                color = FocusTextMuted,
                            )
                        }
                        Switch(
                            checked = timer.incrementHabit,
                            onCheckedChange = onIncrementChange,
                            enabled = timer.habitId != null,
                            colors = focusSwitchColors(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusOptionSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = FocusTextMuted,
            modifier = Modifier.padding(start = 4.dp),
        )
        content()
    }
}

@Composable
private fun FocusChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Box(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) FocusBronze else FocusSurfaceHi)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = when {
                selected -> FocusBronzeInk
                enabled -> FocusTextMuted
                else -> FocusTextMuted.copy(alpha = 0.4f)
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun focusSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = FocusBronzeInk,
    checkedTrackColor = FocusBronze,
    uncheckedThumbColor = FocusTextMuted,
    uncheckedTrackColor = FocusSurfaceHi,
    uncheckedBorderColor = FocusSurfaceHi,
    disabledUncheckedThumbColor = FocusTextMuted.copy(alpha = 0.4f),
    disabledUncheckedTrackColor = FocusSurfaceHi.copy(alpha = 0.5f),
    disabledCheckedThumbColor = FocusBronzeInk.copy(alpha = 0.4f),
    disabledCheckedTrackColor = FocusBronze.copy(alpha = 0.4f),
)

@Composable
private fun FocusConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    dismissLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = FocusSurface,
            contentColor = FocusText,
            modifier = Modifier
                .fillMaxWidth()
                .tapFeedback(),
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = title,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = FocusText,
                )
                Text(
                    text = message,
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                    color = FocusTextMuted,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = onDismiss,
                        colors = ButtonDefaults.textButtonColors(contentColor = FocusTextMuted),
                    ) {
                        Text(dismissLabel, fontSize = 14.sp)
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    TextButton(
                        onClick = onConfirm,
                        colors = ButtonDefaults.textButtonColors(contentColor = FocusDanger),
                    ) {
                        Text(confirmLabel, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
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

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = FocusSurface,
            contentColor = FocusText,
            modifier = Modifier
                .fillMaxWidth()
                .tapFeedback(),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "专注设置",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = FocusText,
                )
                Text(
                    text = "默认真实时长与结束提醒",
                    fontSize = 12.sp,
                    color = FocusTextMuted,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                FocusStepperRow(
                    label = "专注时长",
                    value = focus,
                    unit = "分钟",
                    range = 5..120,
                    onChange = { focus = it },
                )
                FocusStepperRow(
                    label = "短休时长",
                    value = shortBreak,
                    unit = "分钟",
                    range = 1..30,
                    onChange = { shortBreak = it },
                )
                FocusStepperRow(
                    label = "长休时长",
                    value = longBreak,
                    unit = "分钟",
                    range = 5..60,
                    onChange = { longBreak = it },
                )
                FocusStepperRow(
                    label = "长休间隔",
                    value = threshold,
                    unit = "个番茄",
                    range = 2..8,
                    onChange = { threshold = it },
                )
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 6.dp),
                    color = FocusSurfaceHi,
                )
                FocusSwitchRow(
                    title = "自动开始休息",
                    subtitle = "专注结束后立即进入休息计时",
                    checked = autoStartBreak,
                    onCheckedChange = { autoStartBreak = it },
                )
                FocusSwitchRow(
                    title = "保持屏幕常亮",
                    subtitle = "计时进行时不自动熄屏",
                    checked = keepScreenOn,
                    onCheckedChange = { keepScreenOn = it },
                )
                FocusSwitchRow(
                    title = "完成时震动",
                    subtitle = "专注或休息结束时震动提醒",
                    checked = vibrate,
                    onCheckedChange = { vibrate = it },
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = onDismiss,
                        colors = ButtonDefaults.textButtonColors(contentColor = FocusTextMuted),
                    ) {
                        Text("取消", fontSize = 14.sp)
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    TextButton(
                        onClick = {
                            onSave(
                                focus,
                                shortBreak,
                                longBreak,
                                threshold,
                                autoStartBreak,
                                keepScreenOn,
                                vibrate,
                            )
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = FocusBronze),
                    ) {
                        Text("保存", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusStepperRow(
    label: String,
    value: Int,
    unit: String,
    range: IntRange,
    onChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            color = FocusText,
            modifier = Modifier.weight(1f),
        )
        TextButton(
            onClick = { onChange((value - 1).coerceIn(range)) },
            enabled = value > range.first,
            colors = ButtonDefaults.textButtonColors(
                contentColor = FocusBronze,
                disabledContentColor = FocusTextMuted.copy(alpha = 0.35f),
            ),
        ) {
            Text("－", fontSize = 16.sp)
        }
        Text(
            text = "$value $unit",
            fontSize = 13.sp,
            color = FocusText,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.width(72.dp),
        )
        TextButton(
            onClick = { onChange((value + 1).coerceIn(range)) },
            enabled = value < range.last,
            colors = ButtonDefaults.textButtonColors(
                contentColor = FocusBronze,
                disabledContentColor = FocusTextMuted.copy(alpha = 0.35f),
            ),
        ) {
            Text("＋", fontSize = 16.sp)
        }
    }
}

@Composable
private fun FocusSwitchRow(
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
                fontSize = 14.sp,
                color = FocusText,
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = FocusTextMuted,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = focusSwitchColors(),
        )
    }
}