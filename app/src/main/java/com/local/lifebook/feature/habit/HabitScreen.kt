package com.local.lifebook.feature.habit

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
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.local.lifebook.core.database.entity.HabitEntity
import com.local.lifebook.core.designsystem.theme.GlassCard
import com.local.lifebook.core.time.dayTitleText
import com.local.lifebook.core.time.shortText
import com.local.lifebook.core.time.weekdayName
import java.time.LocalDate
import com.local.lifebook.core.designsystem.feedback.tapFeedback

/** 今日习惯列表：打卡、多次进度、补卡、归档与统计入口。 */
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

    val done = state.items.count { it.completedToday }
    val total = state.items.size

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) {
                Icon(Icons.Filled.Add, contentDescription = "新建习惯")
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "习惯",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = state.today.dayTitleText(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = "今日完成 $done / $total",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = if (total == 0) "还没有习惯" else "今日进度",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        if (total > 0) {
                            LinearProgressIndicator(
                                progress = { if (total == 0) 0f else done.toFloat() / total },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp)
                                    .height(8.dp)
                                    .clip(CircleShape),
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            )
                        } else {
                            Text(
                                text = "从一个小目标开始，例如每天喝八杯水。",
                                modifier = Modifier.padding(top = 6.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedButton(
                                onClick = onAdd,
                                modifier = Modifier.padding(top = 12.dp),
                            ) {
                                Text("新建第一个习惯")
                            }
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
    }

    val backfillItem = backfillHabitId?.let { id ->
        state.items.firstOrNull { it.habit.id == id }
    }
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
            title = { Text("删除习惯") },
            text = { Text("删除后「${item.habit.name}」的全部打卡记录将一并清空，无法恢复。建议优先归档。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.delete(item)
                        deleteTarget = null
                    },
                ) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun HabitCard(
    item: HabitTodayItem,
    onToggle: () -> Unit,
    onAdjust: (Int) -> Unit,
    onBackfill: () -> Unit,
    onEdit: () -> Unit,
    onStats: () -> Unit,
    onArchive: () -> Unit,
) {
    val accent = if (item.habit.color != 0) Color(item.habit.color) else MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    var menuExpanded by remember { mutableStateOf(false) }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HabitAvatar(habit = item.habit, accent = accent)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                ) {
                    Text(
                        text = item.habit.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${item.frequencyText} · 连续 ${item.currentStreak} 天",
                        style = MaterialTheme.typography.bodySmall,
                        color = muted,
                    )
                    if (item.periodLabel != null) {
                        Text(
                            text = "${item.periodLabel} ${item.periodCount}/${item.periodTarget}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (item.periodCount >= item.periodTarget) accent else muted,
                        )
                    }
                }

                HabitCheckButton(
                    completed = item.completedToday,
                    scheduled = item.scheduledToday,
                    accent = accent,
                    onClick = onToggle,
                )

                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "更多", tint = muted)
                    }
                    DropdownMenu(
                        modifier = Modifier.tapFeedback(),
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
                        DropdownMenuItem(
                            text = { Text("归档") },
                            onClick = {
                                menuExpanded = false
                                onArchive()
                            },
                        )
                    }
                }
            }

            if (item.dailyTarget > 1 && item.scheduledToday) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "今日 ${item.todayCount}/${item.dailyTarget}",
                        style = MaterialTheme.typography.bodySmall,
                        color = muted,
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    OutlinedButton(
                        onClick = { onAdjust(-1) },
                        enabled = item.todayCount > 0,
                        modifier = Modifier.size(width = 44.dp, height = 34.dp),
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        Text("−", fontSize = 18.sp)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = { onAdjust(1) },
                        enabled = item.todayCount < item.dailyTarget,
                        modifier = Modifier.size(width = 44.dp, height = 34.dp),
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        Text("+", fontSize = 18.sp)
                    }
                }
                LinearProgressIndicator(
                    progress = {
                        (item.todayCount.toFloat() / item.dailyTarget.toFloat()).coerceIn(0f, 1f)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .height(6.dp)
                        .clip(CircleShape),
                    color = accent,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            }

            if (!item.scheduledToday) {
                Text(
                    text = "今天不是打卡日",
                    modifier = Modifier.padding(top = 6.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = muted,
                )
            }
            if (item.isMakeupToday) {
                Text(
                    text = "今天的记录为补卡，不计入完美连续",
                    modifier = Modifier.padding(top = 6.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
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
        if (habit.icon.isNotBlank()) {
            Text(text = habit.icon, fontSize = 22.sp)
        } else {
            Text(
                text = habit.name.take(1).ifBlank { "习" },
                style = MaterialTheme.typography.titleMedium,
                color = accent,
            )
        }
    }
}

@Composable
private fun HabitCheckButton(
    completed: Boolean,
    scheduled: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    val background = when {
        !scheduled -> MaterialTheme.colorScheme.surfaceVariant
        completed -> accent
        else -> accent.copy(alpha = 0.12f)
    }
    val tint = when {
        !scheduled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        completed -> Color.White
        else -> accent
    }
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(background)
            .clickable(enabled = scheduled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (scheduled) {
            Icon(Icons.Filled.Check, contentDescription = if (completed) "已完成" else "打卡", tint = tint)
        } else {
            Text(text = "休", style = MaterialTheme.typography.bodySmall, color = tint)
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
    GlassCard(modifier = Modifier.fillMaxWidth()) {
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
    val accent = if (item.habit.color != 0) Color(item.habit.color) else MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    AlertDialog(
        modifier = Modifier.tapFeedback(),
        onDismissRequest = onDismiss,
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
