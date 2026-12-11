package com.local.lifebook.feature.ledger.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.local.lifebook.core.designsystem.theme.GlassCard
import com.local.lifebook.core.time.dayTitleText
import com.local.lifebook.core.time.shortText
import com.local.lifebook.core.time.titleText
import com.local.lifebook.core.time.toLocalDate
import com.local.lifebook.core.util.MoneyFormatter
import com.local.lifebook.feature.ledger.TransactionRow
import com.local.lifebook.feature.ledger.component.CategoryAvatar
import com.local.lifebook.feature.ledger.component.EmptyHint
import com.local.lifebook.feature.ledger.component.LedgerColors
import com.local.lifebook.feature.ledger.component.LedgerScreenHeader
import com.local.lifebook.feature.ledger.component.MonthSwitcher
import com.local.lifebook.feature.ledger.component.SectionCard
import kotlin.math.abs

/** 统计页：趋势柱状图 + 支出分类环形图 + 账户分布，点击分类可下钻明细。 */
@Composable
fun LedgerStatsScreen(
    modifier: Modifier = Modifier,
    viewModel: LedgerStatsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { LedgerScreenHeader(title = "统计") }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilterChip(
                    selected = state.unit == StatsUnit.MONTH,
                    onClick = { viewModel.setUnit(StatsUnit.MONTH) },
                    label = { Text("按月") },
                )
                FilterChip(
                    selected = state.unit == StatsUnit.YEAR,
                    onClick = { viewModel.setUnit(StatsUnit.YEAR) },
                    label = { Text("按年") },
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }

        item {
            MonthSwitcher(
                text = if (state.unit == StatsUnit.MONTH) {
                    state.anchor.titleText()
                } else {
                    "${state.anchor.year}年"
                },
                onPrevious = viewModel::previous,
                onNext = viewModel::next,
            )
        }

        item { StatsSummary(expense = state.expenseTotal, income = state.incomeTotal) }

        item {
            SectionCard(title = "收支趋势") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LegendDot(color = LedgerColors.Expense, label = "支出")
                    LegendDot(color = LedgerColors.Income, label = "收入")
                }
                if (state.bars.isEmpty()) {
                    EmptyHint("当前区间还没有流水")
                } else {
                    LedgerBarChart(bars = state.bars, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }

        item {
            SectionCard(title = "支出分类") {
                if (state.categories.isEmpty()) {
                    EmptyHint("当前区间没有支出")
                } else {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        LedgerDonut(
                            slices = state.categories,
                            centerTitle = MoneyFormatter.format(state.expenseTotal),
                            centerSubtitle = "总支出",
                        )
                    }
                    state.categories.forEach { slice ->
                        CategoryLegendRow(
                            slice = slice,
                            selected = state.drillCategoryId == slice.categoryId,
                            onClick = { viewModel.toggleDrill(slice.categoryId) },
                        )
                    }
                    Text(
                        text = "点击分类可查看明细",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }

        item {
            SectionCard(title = "账户分布") {
                Text(
                    text = "总资产 ${MoneyFormatter.format(state.totalAssets)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (state.accounts.isEmpty()) {
                    EmptyHint("暂无账户")
                } else {
                    state.accounts.forEach { account ->
                        Column(modifier = Modifier.padding(top = 10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = account.name,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Text(
                                    text = MoneyFormatter.format(account.balance),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { abs(account.ratio).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                                    .height(6.dp)
                                    .clip(CircleShape),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        if (state.drillCategoryId != null) {
            item {
                SectionCard(title = "${state.drillTitle} 明细") {
                    if (state.drillRows.isEmpty()) {
                        EmptyHint("该分类下没有流水")
                    } else {
                        state.drillRows.forEach { row -> DrillRow(row) }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsSummary(expense: Long, income: Long) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(16.dp)) {
            SummaryColumn("支出", expense, LedgerColors.Expense, Modifier.weight(1f))
            SummaryColumn("收入", income, LedgerColors.Income, Modifier.weight(1f))
            SummaryColumn(
                "结余",
                income - expense,
                MaterialTheme.colorScheme.primary,
                Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SummaryColumn(
    label: String,
    amount: Long,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = MoneyFormatter.format(amount),
            style = MaterialTheme.typography.titleMedium,
            color = color,
        )
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(end = 16.dp),
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            modifier = Modifier.padding(start = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CategoryLegendRow(
    slice: CategorySlice,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .clip(CircleShape)
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(slice.color),
        )
        Text(
            text = slice.name,
            modifier = Modifier
                .weight(1f)
                .padding(start = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "${(slice.ratio * 100).toInt()}%",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = MoneyFormatter.format(slice.amount),
            modifier = Modifier.padding(start = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun DrillRow(row: TransactionRow) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryAvatar(
            name = row.categoryName,
            color = if (row.categoryColor != 0) Color(row.categoryColor) else MaterialTheme.colorScheme.primary,
            size = 32.dp,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp),
        ) {
            Text(
                text = row.entity.note.ifBlank { row.categoryName },
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${row.entity.occurredAt.toLocalDate().shortText()} · ${row.accountName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = MoneyFormatter.format(row.entity.amount),
            style = MaterialTheme.typography.bodyMedium,
            color = LedgerColors.Expense,
        )
    }
}
