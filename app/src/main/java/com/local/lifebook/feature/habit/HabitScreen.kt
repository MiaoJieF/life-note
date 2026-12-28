package com.local.lifebook.feature.habit

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.local.lifebook.core.database.entity.HabitEntity
import com.local.lifebook.core.designsystem.component.LifeCircleIconButton
import com.local.lifebook.core.designsystem.feedback.tapFeedback
import com.local.lifebook.core.designsystem.icon.LifeBookIcons
import com.local.lifebook.core.designsystem.theme.GlassCard
import com.local.lifebook.core.designsystem.theme.LifeBookRadius
import com.local.lifebook.core.time.dayTitleText
import com.local.lifebook.core.time.shortText
import com.local.lifebook.core.time.weekdayName
import java.time.LocalDate

/**
 * 习惯首页：今日节奏卡（环形进度 + 一周节奏点）+ 矮卡习惯列表，右侧唯一大打卡按钮。
 * 点击卡片正文进入编辑；长按弹出管理菜单（编辑、统计、补卡、归档、删除）。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HabitScreen(
    onAdd: () -> Unit,
    onEdit: (Long) -> Unit,
    onStats: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HabitViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var backfillHabitId by remember { mutableStateOf<Long?>(null) }
    var archiveTarget by remember { mutableStateOf<HabitTodayItem?>(null) }
    var deleteTarget by remember { mutableStateOf<HabitTodayItem?>(null) }
    var showArchived by rememberSaveable { mutableStateOf(false) }
    var topMenuExpanded by remember { mutableStateOf(false) }

    val done = state.items.count { it.completedToday }
    val total = state.items.size

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "习惯",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 30.sp,
                            lineHeight = 38.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = state.today.dayTitleText(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val firstHabit = state.items.firstOrNull()?.habit
                LifeCircleIconButton(
                    icon = Icons.Filled.Insights,
                    contentDescription = "习惯统计",
                    onClick = { firstHabit?.let { onStats(it.id) } },
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box {
                    LifeCircleIconButton(
                        icon = Icons.Filled.MoreVert,
                        contentDescription = "更多",
                        onClick = { topMenuExpanded = true },
                    )
                    DropdownMenu(
                        modifier = Modifier.tapFeedback(),
                        containerColor = MaterialTheme.colorScheme.surface,
                        expanded = topMenuExpanded,
                        onDismissRequest = { topMenuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("新建习惯") },
                            onClick = {
                                topMenuExpanded = false
                                onAdd()
                            },
                        )
                        if (state.archivedHabits.isNotEmpty()) {
                            DropdownMenuItem(
                                text = { Text("查看已归档（${state.archivedHabits.size}）") },
                                onClick = {
                                    topMenuExpanded = false
                                    showArchived = true
                                },
                            )
                        }
                    }
                }
            }
        }

        item {
            HabitRhythmCard(
                done = done,
                total = total,
                weekCheckins = state.weekCheckins,
                longestStreak = state.longestStreak,
                weekDays = state.weekDays,
                today = state.today,
            )
        }

        if (total == 0) {
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(LifeBookRadius.Card),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "还没有习惯",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "从一个小目标开始，例如每天喝八杯水。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "新建第一个习惯",
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .clickable(onClick = onAdd)
                                .padding(horizontal = 22.dp, vertical = 10.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }
        }

        items(state.items, key = { it.habit.id }) { item ->
            HabitCard(
                item = item,
                onToggle = { viewModel.toggleToday(item) },
                onAdjust = { delta -> viewModel.adjustCount(item, delta) },
                onBackfill = { backfillHabitId = item.habit.id },
                onEdit = { onEdit(item.habit.id) },
                onStats = { onStats(item.habit.id) },
                onArchive = { archiveTarget = item },
                onDelete = { deleteTarget = item },
            )
        }

        if (state.archivedHabits.isNotEmpty()) {
            item {
                ArchivedSection(
                    habits = state.archivedHabits,
                    expanded = showArchived,
                    onToggleExpanded = { showArchived = !showArchived },
                    onRestore = viewModel::restore,
                )
            }
        }
    }

    val backfillItem = backfillHabitId?.let { id -> state.items.firstOrNull { it.habit.id == id } }
    backfillItem?.let { item ->
        BackfillDialog(
            item = item,
            onDismiss = { backfillHabitId = null },
            onBackfill = { date -> viewModel.backfill(item, date) },
        )
    }

    archiveTarget?.let { item ->
        AlertDialog(
            modifier = Modifier.tapFeedback(),
            onDismissRequest = { archiveTarget = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("归档习惯") },
            text = { Text("归档后不再出现在今日列表，历史打卡记录保留，可随时恢复。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.archive(item)
                        archiveTarget = null
                    },
                ) { Text("归档") }
            },
            dismissButton = {
                TextButton(onClick = { archiveTarget = null }) { Text("取消") }
            },
        )
    }

    deleteTarget?.let { item ->
        AlertDialog(
            modifier = Modifier.tapFeedback(),
            onDismissRequest = { deleteTarget = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("删除习惯") },
            text = { Text("删除后「${item.habit.name}」的全部打卡记录将一并清空，无法恢复。建议优先归档。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.delete(item)
                        deleteTarget = null
                    },
                ) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun HabitRhythmCard(
    done: Int,
    total: Int,
    weekCheckins: Int,
    longestStreak: Int,
    weekDays: List<HabitWeekDay>,
    today: LocalDate,
) {
    val progress by animateFloatAsState(
        targetValue = if (total == 0) 0f else done.toFloat() / total,
        label = "todayRhythm",
    )
    val primary = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(LifeBookRadius.Card),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(72.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.size(72.dp)) {
                        val stroke = 6.dp.toPx()
                        val arcSize = Size(size.width - stroke, size.height - stroke)
                        val topLeft = Offset(stroke / 2f, stroke / 2f)
                        drawArc(
                            color = track,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = stroke, cap = StrokeCap.Round),
                        )
                        if (progress > 0f) {
                            drawArc(
                                color = primary,
                                startAngle = -90f,
                                sweepAngle = 360f * progress.coerceIn(0f, 1f),
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = stroke, cap = StrokeCap.Round),
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$done/$total",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 19.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = primary,
                        )
                        Text(
                            text = "已完成",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                            color = muted,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = if (total == 0) "还没有习惯" else "今天已完成 $done 项",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "本周 $weekCheckins 次 · 最长连续 $longestStreak 天",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = muted,
                    )
                }
            }

            if (weekDays.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    weekDays.forEach { day ->
                        WeekDot(
                            day = day,
                            isToday = day.date == today,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekDot(
    day: HabitWeekDay,
    isToday: Boolean,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val todayAccent = MaterialTheme.colorScheme.tertiary
    val label = "一二三四五六日"[day.date.dayOfWeek.value - 1].toString()

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(
                    when (day.state) {
                        HabitDayState.DONE -> primary
                        HabitDayState.PARTIAL -> primary.copy(alpha = 0.16f)
                        HabitDayState.MISSED -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                        HabitDayState.FUTURE, HabitDayState.REST, HabitDayState.TODAY -> Color.Transparent
                    },
                )
                .then(
                    when (day.state) {
                        HabitDayState.TODAY -> Modifier.border(1.5.dp, todayAccent, CircleShape)
                        HabitDayState.FUTURE, HabitDayState.REST ->
                            Modifier.border(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                CircleShape,
                            )
                        else -> Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            when (day.state) {
                HabitDayState.DONE -> Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "已完成",
                    tint = onPrimary,
                    modifier = Modifier.size(15.dp),
                )
                HabitDayState.TODAY -> Text(
                    text = "${day.date.dayOfMonth}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = todayAccent,
                )
                HabitDayState.PARTIAL -> Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(primary),
                )
                HabitDayState.MISSED -> Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(muted.copy(alpha = 0.35f)),
                )
                HabitDayState.REST -> Box(
                    modifier = Modifier
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(muted.copy(alpha = 0.3f)),
                )
                HabitDayState.FUTURE -> Unit
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = when {
                isToday -> todayAccent
                day.state == HabitDayState.FUTURE -> muted.copy(alpha = 0.4f)
                else -> muted
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HabitCard(
    item: HabitTodayItem,
    onToggle: () -> Unit,
    onAdjust: (Int) -> Unit,
    onBackfill: () -> Unit,
    onEdit: () -> Unit,
    onStats: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit,
) {
    val accent = if (item.habit.color != 0) {
        Color(HabitColors.normalize(item.habit.color))
    } else {
        MaterialTheme.colorScheme.primary
    }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    var menuExpanded by remember { mutableStateOf(false) }

    val subtitle = buildList {
        add(item.frequencyText)
        if (item.dailyTarget > 1 && item.scheduledToday) {
            add("今日 ${item.todayCount}/${item.dailyTarget}")
        }
        if (item.periodLabel != null) {
            add("${item.periodLabel} ${item.periodCount}/${item.periodTarget}")
        }
        if (!item.scheduledToday) add("今天不是打卡日")
        add("连续 ${item.currentStreak} 天")
    }.joinToString(" · ")

    Box(modifier = Modifier.fillMaxWidth()) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(LifeBookRadius.Card))
                .combinedClickable(
                    onClick = onEdit,
                    onLongClick = { menuExpanded = true },
                ),
            shape = RoundedCornerShape(LifeBookRadius.Card),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 72.dp)
                    .padding(start = 14.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HabitAvatar(habit = item.habit, accent = accent)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = item.habit.name,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                        color = if (item.periodLabel != null && item.periodCount >= item.periodTarget) {
                            accent
                        } else {
                            muted
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                HabitCheckButton(
                    completed = item.completedToday,
                    scheduled = item.scheduledToday,
                    accent = accent,
                    progress = when {
                        item.completedToday -> 1f
                        item.dailyTarget > 1 ->
                            (item.todayCount.toFloat() / item.dailyTarget).coerceIn(0f, 1f)
                        else -> 0f
                    },
                    onClick = onToggle,
                )
            }
        }
        DropdownMenu(
            modifier = Modifier.tapFeedback(),
            containerColor = MaterialTheme.colorScheme.surface,
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
        ) {
            DropdownMenuItem(
                text = { Text("编辑") },
                onClick = {
                    menuExpanded = false
                    onEdit()
                },
            )
            DropdownMenuItem(
                text = { Text("统计与热力图") },
                onClick = {
                    menuExpanded = false
                    onStats()
                },
            )
            DropdownMenuItem(
                text = { Text("补卡") },
                onClick = {
                    menuExpanded = false
                    onBackfill()
                },
            )
            if (item.dailyTarget > 1 && item.todayCount > 0) {
                DropdownMenuItem(
                    text = { Text("今日次数 −1") },
                    onClick = {
                        menuExpanded = false
                        onAdjust(-1)
                    },
                )
            }
            DropdownMenuItem(
                text = { Text("归档") },
                onClick = {
                    menuExpanded = false
                    onArchive()
                },
            )
            DropdownMenuItem(
                text = { Text("删除", color = MaterialTheme.colorScheme.error) },
                onClick = {
                    menuExpanded = false
                    onDelete()
                },
            )
        }
    }
}

@Composable
private fun HabitAvatar(habit: HabitEntity, accent: Color) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        val vector = LifeBookIcons.habitIcon(habit.icon)
        if (vector != null) {
            Icon(
                imageVector = vector,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(22.dp),
            )
        } else {
            Text(
                text = habit.name.take(1).ifBlank { "习" },
                style = MaterialTheme.typography.titleMedium,
                color = accent,
            )
        }
    }
}

/**
 * 唯一的打卡按钮：未完成是空心圆环 + 加号（多次型习惯用弧长展示今日进度），
 * 完成后变为实心圆 + 白色对勾，两种状态一眼可分。
 */
@Composable
private fun HabitCheckButton(
    completed: Boolean,
    scheduled: Boolean,
    accent: Color,
    progress: Float,
    onClick: () -> Unit,
) {
    if (!scheduled) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "休",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            )
        }
        return
    }

    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        label = "habitProgress",
    )
    val checkScale by animateFloatAsState(
        targetValue = if (completed) 1f else 0.85f,
        label = "habitCheckScale",
    )

    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(48.dp)) {
            val strokeWidth = 3.dp.toPx()
            if (completed) {
                drawCircle(color = accent, radius = size.minDimension / 2f - 1.dp.toPx())
            } else {
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                drawArc(
                    color = accent.copy(alpha = 0.26f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
                if (animatedProgress > 0f) {
                    drawArc(
                        color = accent,
                        startAngle = -90f,
                        sweepAngle = 360f * animatedProgress,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    )
                }
            }
        }
        if (completed) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = "已完成",
                tint = Color.White,
                modifier = Modifier
                    .size(24.dp)
                    .scale(checkScale),
            )
        } else {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = if (animatedProgress > 0f) "继续打卡" else "打卡",
                tint = accent,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun ArchivedSection(
    habits: List<HabitEntity>,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onRestore: (HabitEntity) -> Unit,
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(LifeBookRadius.Card),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpanded),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "已归档 ${habits.size} 个",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                )
                Icon(
                    imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                    contentDescription = if (expanded) "收起" else "展开",
                )
            }
            if (expanded) {
                habits.forEach { habit ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = habit.name,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        TextButton(onClick = { onRestore(habit) }) { Text("恢复") }
                    }
                }
            }
        }
    }
}

@Composable
private fun BackfillDialog(
    item: HabitTodayItem,
    onDismiss: () -> Unit,
    onBackfill: (LocalDate) -> Unit,
) {
    val accent = if (item.habit.color != 0) {
        Color(HabitColors.normalize(item.habit.color))
    } else {
        MaterialTheme.colorScheme.primary
    }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    AlertDialog(
        modifier = Modifier.tapFeedback(),
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("补卡 · ${item.habit.name}") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = "可补最近 ${item.recentDays.size} 天，补卡不计入完美连续。",
                    style = MaterialTheme.typography.bodySmall,
                    color = muted,
                )
                item.recentDays.forEach { day ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${day.date.shortText()} ${day.date.weekdayName()}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                text = when {
                                    !day.scheduled -> "非打卡日"
                                    day.count > 0 && day.isMakeup -> "已补卡 ${day.count}/${item.dailyTarget}"
                                    day.count > 0 -> "已完成 ${day.count}/${item.dailyTarget}"
                                    else -> "未打卡"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (day.count > 0) accent else muted,
                            )
                        }
                        if (day.scheduled && day.count == 0) {
                            TextButton(onClick = { onBackfill(day.date) }) { Text("补卡") }
                        } else if (day.count > 0) {
                            Text(
                                text = if (day.isMakeup) "补" else "✓",
                                style = MaterialTheme.typography.bodyMedium,
                                color = accent,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        },
    )
}