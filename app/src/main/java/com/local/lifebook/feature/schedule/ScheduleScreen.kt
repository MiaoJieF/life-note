package com.local.lifebook.feature.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.local.lifebook.core.designsystem.component.CollapsibleMonthCalendar
import com.local.lifebook.core.designsystem.component.SecondaryTopBar
import com.local.lifebook.core.designsystem.theme.GlassCard
import com.local.lifebook.core.model.RepeatType
import com.local.lifebook.core.time.dayTitleText
import com.local.lifebook.core.time.toLocalTimeText
import com.local.lifebook.feature.schedule.domain.ScheduleOccurrence

/** 日程：月视图打点 + 选中日时间轴。 */
@Composable
fun ScheduleScreen(
    onBack: () -> Unit,
    onAdd: (Long) -> Unit,
    onEdit: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ScheduleViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // 默认收成一行周条，点箭头再展开整月，把首屏让给当日日程
    var calendarExpanded by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(onClick = { onAdd(state.selectedDate.toEpochDay()) }) {
                Icon(Icons.Filled.Add, contentDescription = "新建日程")
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            SecondaryTopBar(
                title = "日程",
                onBack = onBack,
                statusText = "本月 ${state.monthCount} 条",
            )

            CollapsibleMonthCalendar(
                month = state.month,
                selectedDate = state.selectedDate,
                markedDates = state.markedDates,
                expanded = calendarExpanded,
                onExpandedChange = { calendarExpanded = it },
                onSelectDate = viewModel::selectDate,
                onPreviousMonth = viewModel::previousMonth,
                onNextMonth = viewModel::nextMonth,
                onToday = viewModel::goToday,
                modifier = Modifier.padding(horizontal = 8.dp),
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = state.selectedDate.dayTitleText(),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = "${state.dayItems.size} 条",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            when {
                state.loading -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }

                state.dayItems.isEmpty() -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "这一天没有安排",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = "点右下角 +，给这一天加一个日程",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                else -> LazyColumn(
                    modifier = Modifier.weight(1f),
                    // 底部留出 FAB 的高度，最后一条日程可以完整滚到 FAB 上方
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.dayItems, key = { "${it.entity.id}_${it.startAt}" }) { item ->
                        ScheduleCard(item = item, onClick = { onEdit(item.entity.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleCard(item: ScheduleOccurrence, onClick: () -> Unit) {
    val schedule = item.entity
    val accent = if (schedule.color != 0) Color(schedule.color) else MaterialTheme.colorScheme.primary

    GlassCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.width(76.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (item.allDay) {
                    Text(
                        text = "全天",
                        style = MaterialTheme.typography.bodyMedium,
                        color = accent,
                    )
                } else {
                    Text(
                        text = item.startAt.toLocalTimeText(),
                        style = MaterialTheme.typography.titleSmall,
                        color = accent,
                    )
                    if (item.durationMillis > 0L) {
                        Text(
                            text = item.endAt.toLocalTimeText(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .padding(vertical = 10.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accent),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = schedule.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (schedule.location.isNotBlank()) {
                    Text(
                        text = schedule.location,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val repeat = repeatLabel(schedule.repeatRule?.type)
                if (repeat.isNotEmpty() || schedule.remindMinutes >= 0) {
                    Text(
                        text = buildList {
                            if (repeat.isNotEmpty()) add(repeat)
                            if (schedule.remindMinutes >= 0) {
                                add(if (schedule.remindMinutes == 0) "准时提醒" else "提前${schedule.remindMinutes}分钟提醒")
                            }
                        }.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private fun repeatLabel(type: RepeatType?): String = when (type) {
    null, RepeatType.NONE -> ""
    RepeatType.DAILY -> "每天"
    RepeatType.WEEKLY -> "每周"
    RepeatType.MONTHLY -> "每月"
    RepeatType.YEARLY -> "每年"
    RepeatType.EVERY_N_DAYS -> "间隔重复"
}
