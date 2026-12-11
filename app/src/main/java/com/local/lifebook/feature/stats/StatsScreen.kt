package com.local.lifebook.feature.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.local.lifebook.core.designsystem.theme.GlassCard
import com.local.lifebook.core.util.MoneyFormatter
import com.local.lifebook.feature.stats.domain.CategoryShare
import com.local.lifebook.feature.stats.domain.OverviewStats

/** 全局统计：把各模块的关键指标汇总到一页，帮助快速了解当前状态。 */
@Composable
fun StatsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: StatsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            Text(text = "全局统计", style = MaterialTheme.typography.titleLarge)
        }

        if (state.loading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            StatsContent(stats = state.stats)
        }
    }
}

@Composable
private fun StatsContent(stats: OverviewStats) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            StatsSection(title = "本月记账") {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    MetricColumn(
                        label = "支出",
                        value = MoneyFormatter.format(stats.monthExpense),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f),
                    )
                    MetricColumn(
                        label = "收入",
                        value = MoneyFormatter.format(stats.monthIncome),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    MetricColumn(
                        label = "结余",
                        value = MoneyFormatter.format(stats.monthIncome - stats.monthExpense),
                        modifier = Modifier.weight(1f),
                    )
                }
                if (stats.topExpenseCategories.isEmpty()) {
                    StatsHint("本月还没有支出记录。")
                } else {
                    Text(
                        text = "支出最多",
                        modifier = Modifier.padding(top = 12.dp, bottom = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    stats.topExpenseCategories.forEach { share ->
                        CategoryRow(share)
                    }
                }
            }
        }

        item {
            StatsSection(title = "习惯") {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    MetricColumn(
                        label = "活跃习惯",
                        value = "${stats.habitActiveCount}",
                        modifier = Modifier.weight(1f),
                    )
                    MetricColumn(
                        label = "今日完成",
                        value = "${stats.habitDoneToday}/${stats.habitScheduledToday}",
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    MetricColumn(
                        label = "近 7 天打卡",
                        value = "${stats.habitWeekCheckIns} 次",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item {
            StatsSection(title = "专注") {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    MetricColumn(
                        label = "今日专注",
                        value = "${stats.focusTodayMinutes} 分钟",
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    MetricColumn(
                        label = "本周专注",
                        value = "${stats.focusWeekMinutes} 分钟",
                        modifier = Modifier.weight(1f),
                    )
                    MetricColumn(
                        label = "本周番茄",
                        value = "${stats.focusWeekPomodoros} 个",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item {
            StatsSection(title = "待办与日程") {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    MetricColumn(
                        label = "未完成待办",
                        value = "${stats.todoOpen}",
                        modifier = Modifier.weight(1f),
                    )
                    MetricColumn(
                        label = "今日到期",
                        value = "${stats.todoDueToday}",
                        modifier = Modifier.weight(1f),
                    )
                    MetricColumn(
                        label = "已逾期",
                        value = "${stats.todoOverdue}",
                        color = if (stats.todoOverdue > 0) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                StatsHint("未来 7 天有 ${stats.scheduleNextWeek} 个日程安排。")
            }
        }

        item {
            StatsSection(title = "读书与摘录") {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    MetricColumn(
                        label = "书架书籍",
                        value = "${stats.bookCount} 本",
                        modifier = Modifier.weight(1f),
                    )
                    MetricColumn(
                        label = "已读完",
                        value = "${stats.bookFinishedCount} 本",
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    MetricColumn(
                        label = "摘录",
                        value = "${stats.excerptCount} 条",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item {
            StatsSection(title = "日记与纪念日") {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    MetricColumn(
                        label = "日记总数",
                        value = "${stats.diaryCount} 篇",
                        modifier = Modifier.weight(1f),
                    )
                    MetricColumn(
                        label = "本月日记",
                        value = "${stats.diaryThisMonth} 篇",
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    MetricColumn(
                        label = "纪念日",
                        value = "${stats.anniversaryCount} 个",
                        modifier = Modifier.weight(1f),
                    )
                }
                val title = stats.nearestAnniversaryTitle
                val days = stats.nearestAnniversaryDays
                if (title != null && days != null) {
                    val suffix = when {
                        stats.nearestAnniversaryCountUp -> "已 ${days} 天"
                        days == 0L -> "就是今天"
                        else -> "还有 ${days} 天"
                    }
                    StatsHint("最近的纪念日：$title · $suffix")
                } else {
                    StatsHint("还没有纪念日。")
                }
            }
        }
    }
}

@Composable
private fun StatsSection(
    title: String,
    content: @Composable () -> Unit,
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Column(modifier = Modifier.padding(top = 10.dp)) { content() }
        }
    }
}

@Composable
private fun MetricColumn(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    Column(modifier = modifier) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = color,
            maxLines = 1,
        )
        Text(
            text = label,
            modifier = Modifier.padding(top = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CategoryRow(share: CategoryShare) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = share.name,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = MoneyFormatter.format(share.amount),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StatsHint(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(top = 10.dp),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
