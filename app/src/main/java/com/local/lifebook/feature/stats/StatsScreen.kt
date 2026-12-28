package com.local.lifebook.feature.stats

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.local.lifebook.core.designsystem.component.SecondaryTopBar
import com.local.lifebook.core.designsystem.theme.GlassCard
import com.local.lifebook.core.util.MoneyFormatter
import com.local.lifebook.feature.ledger.component.LedgerColors
import com.local.lifebook.feature.stats.domain.CategoryShare
import com.local.lifebook.feature.stats.domain.OverviewStats
import kotlin.math.roundToInt

/** 全局统计：把各模块的关键指标汇总到一页，帮助快速了解当前状态。 */
@Composable
fun StatsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: StatsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(modifier = modifier.fillMaxSize()) {
        SecondaryTopBar(title = "全局统计", onBack = onBack)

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
                val expense = stats.monthExpense
                val balance = stats.monthIncome - stats.monthExpense

                // 顶部：支出作为主数字，右侧胶囊给出占收入比例，一眼看懂本月花销水平
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "本月支出",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    if (stats.monthIncome > 0) {
                        // 四舍五入，避免 37.5% 被截成 37%
                        val ratio = (expense * 100.0 / stats.monthIncome).roundToInt().coerceAtLeast(0)
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        ) {
                            Text(
                                text = "占收入 $ratio%",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
                Text(
                    text = MoneyFormatter.format(expense),
                    modifier = Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = LedgerColors.Expense,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )

                // 收入与结余放进同一块浅色托盘，等宽两列 + 中间分隔线，版面左右平衡
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LedgerMiniMetric(
                        label = "收入",
                        value = MoneyFormatter.format(stats.monthIncome),
                        color = LedgerColors.Income,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 14.dp),
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(32.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    )
                    LedgerMiniMetric(
                        label = "结余",
                        value = MoneyFormatter.format(balance),
                        color = if (balance < 0) {
                            LedgerColors.OverBudget
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 14.dp),
                    )
                }

                if (stats.topExpenseCategories.isEmpty()) {
                    StatsHint("本月还没有支出记录。")
                } else {
                    Text(
                        text = "支出最多",
                        modifier = Modifier.padding(top = 16.dp, bottom = 10.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val topAmount = stats.topExpenseCategories.first().amount.coerceAtLeast(1L)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        stats.topExpenseCategories.forEach { share ->
                            CategoryRow(
                                share = share,
                                totalExpense = expense,
                                topAmount = topAmount,
                            )
                        }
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
            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            modifier = Modifier.padding(top = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 托盘里的辅助指标：小标签 + 等宽数字。 */
@Composable
private fun LedgerMiniMetric(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            modifier = Modifier.padding(top = 2.dp),
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 支出分类行：分类名 + 占比 + 金额，下方用长度表示相对最大支出的比例，
 * 让「支出最多」不只是三行干巴巴的文字。
 */
@Composable
private fun CategoryRow(
    share: CategoryShare,
    totalExpense: Long,
    topAmount: Long,
) {
    val percent = if (totalExpense > 0) {
        (share.amount * 100.0 / totalExpense).roundToInt()
    } else {
        0
    }
    val barFraction = (share.amount.toFloat() / topAmount.toFloat()).coerceIn(0f, 1f)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = share.name,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "$percent%",
                modifier = Modifier.padding(horizontal = 8.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = MoneyFormatter.format(share.amount),
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .height(6.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(barFraction)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(LedgerColors.Expense),
            )
        }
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
