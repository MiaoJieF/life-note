package com.local.lifebook.feature.anniversary

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.local.lifebook.core.designsystem.component.SecondaryTopBar
import com.local.lifebook.core.designsystem.component.SwipeToDelete
import com.local.lifebook.core.designsystem.component.TonalChip
import com.local.lifebook.core.designsystem.icon.LifeBookIcons
import com.local.lifebook.core.designsystem.theme.GlassCard
import com.local.lifebook.core.model.AnniversaryDirection
import com.local.lifebook.core.model.RepeatType
import com.local.lifebook.core.database.entity.AnniversaryEntity
import com.local.lifebook.feature.anniversary.domain.AnniversaryReminderPlanner
import com.local.lifebook.core.designsystem.feedback.tapFeedback

/** 纪念日列表：置顶优先，支持全部/倒数/正数筛选，点击进入编辑。 */
@Composable
fun AnniversaryScreen(
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AnniversaryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var pendingDelete by remember { mutableStateOf<AnniversaryItem?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) {
                Icon(Icons.Filled.Add, contentDescription = "新建纪念日")
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            SecondaryTopBar(
                title = "纪念日",
                onBack = onBack,
                statusText = "${state.items.size} 个",
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AnniversaryFilter.entries.forEach { filter ->
                    TonalChip(
                        label = filter.label,
                        selected = state.filter == filter,
                        onClick = { viewModel.setFilter(filter) },
                    )
                }
            }

            if (state.loading) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            } else if (state.items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (state.filter == AnniversaryFilter.ALL) {
                            "还没有纪念日，点右下角新建一个"
                        } else {
                            "当前分类下没有纪念日"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    // 底部留出 FAB 的高度，最后一张卡片可以完整滚到 FAB 上方
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.items, key = { it.entity.id }) { item ->
                        AnniversaryCard(
                            item = item,
                            onClick = { onEdit(item.entity.id) },
                            onTogglePin = { viewModel.togglePin(item) },
                            onDelete = { pendingDelete = item },
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { item ->
        AlertDialog(
            modifier = Modifier.tapFeedback(),
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除纪念日") },
            text = { Text("确定删除「${item.entity.title}」吗？此操作不可恢复。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.delete(item)
                        pendingDelete = null
                    },
                ) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun AnniversaryCard(
    item: AnniversaryItem,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onDelete: () -> Unit,
) {
    val entity = item.entity
    val accent = if (entity.color != 0) Color(entity.color) else MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    SwipeToDelete(
        onDelete = onDelete,
        modifier = Modifier.fillMaxWidth(),
    ) {
        GlassCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 16.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
            Column(
                modifier = Modifier.width(84.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val vector = LifeBookIcons.anniversaryIcon(entity.icon)
                if (vector != null) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = vector,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
                when {
                    entity.direction == AnniversaryDirection.COUNT_UP -> {
                        Text("已经", style = MaterialTheme.typography.bodySmall, color = muted)
                        Text(
                            text = "${item.days}",
                            style = MaterialTheme.typography.titleLarge,
                            color = accent,
                        )
                        Text("天", style = MaterialTheme.typography.bodySmall, color = muted)
                    }

                    item.days > 0L -> {
                        Text("还有", style = MaterialTheme.typography.bodySmall, color = muted)
                        Text(
                            text = "${item.days}",
                            style = MaterialTheme.typography.titleLarge,
                            color = accent,
                        )
                        Text("天", style = MaterialTheme.typography.bodySmall, color = muted)
                    }

                    item.days == 0L -> {
                        Text(
                            text = "今天",
                            style = MaterialTheme.typography.titleMedium,
                            color = accent,
                        )
                    }

                    else -> {
                        Text("已过", style = MaterialTheme.typography.bodySmall, color = muted)
                        Text(
                            text = "${-item.days}",
                            style = MaterialTheme.typography.titleLarge,
                            color = muted,
                        )
                        Text("天", style = MaterialTheme.typography.bodySmall, color = muted)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
            ) {
                Text(
                    text = entity.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = dateText(item),
                    style = MaterialTheme.typography.bodySmall,
                    color = muted,
                )
                item.lunarText?.let { lunar ->
                    Text(text = lunar, style = MaterialTheme.typography.bodySmall, color = muted)
                }
                if (item.isToday && entity.direction == AnniversaryDirection.COUNTDOWN) {
                    Text(
                        text = "就是今天",
                        style = MaterialTheme.typography.bodySmall,
                        color = accent,
                    )
                }
                if (item.leapSkipped) {
                    Text(
                        text = "本年无闰月，已顺延",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                Text(
                    text = repeatSummary(entity),
                    style = MaterialTheme.typography.bodySmall,
                    color = muted,
                )
                reminderSummary(entity)?.let { reminder ->
                    Text(
                        text = reminder,
                        style = MaterialTheme.typography.bodySmall,
                        color = muted,
                    )
                }
            }

            IconButton(onClick = onTogglePin) {
                Icon(
                    // 置顶用实心星，未置顶用空心星轮廓，不再用半透明灰实心星
                    imageVector = if (entity.pinned) Icons.Filled.Star else Icons.Outlined.StarOutline,
                    contentDescription = if (entity.pinned) "取消置顶" else "置顶",
                    tint = if (entity.pinned) accent else muted,
                )
            }
        }
    }
}
}

private fun dateText(item: AnniversaryItem): String {
    val date = item.occurrenceDate
    return "${date.year}年${date.monthValue}月${date.dayOfMonth}日"
}

private fun repeatSummary(entity: AnniversaryEntity): String = when (entity.repeatType) {
    RepeatType.NONE -> "不重复"
    RepeatType.WEEKLY -> "每周"
    RepeatType.MONTHLY -> "每月"
    RepeatType.YEARLY -> "每年"
    RepeatType.DAILY -> "每天"
    RepeatType.EVERY_N_DAYS -> "间隔重复"
}

private fun reminderSummary(entity: AnniversaryEntity): String? {
    val offsets = AnniversaryReminderPlanner.parseDaysBefore(entity.remindDaysBefore)
    val minuteOfDay = entity.remindTime ?: return null
    if (offsets.isEmpty()) return null
    val label = AnniversaryReminderPlanner.dayOffsetLabel(offsets.max())
    val more = if (offsets.size > 1) " 等" else ""
    return "提醒：$label$more %02d:%02d".format(minuteOfDay / 60, minuteOfDay % 60)
}
