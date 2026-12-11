package com.local.lifebook.feature.ledger.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.local.lifebook.core.database.entity.TransactionEntity
import com.local.lifebook.core.designsystem.theme.GlassCard
import com.local.lifebook.core.model.TransactionKind
import com.local.lifebook.core.time.dayTitleText
import com.local.lifebook.core.time.shortText
import com.local.lifebook.core.time.titleText
import com.local.lifebook.core.time.toLocalDate
import com.local.lifebook.core.time.toLocalTimeText
import com.local.lifebook.core.util.MoneyFormatter
import com.local.lifebook.feature.ledger.TransactionRow
import com.local.lifebook.feature.ledger.component.CategoryAvatar
import com.local.lifebook.feature.ledger.component.EmptyHint
import com.local.lifebook.feature.ledger.component.LedgerColors
import com.local.lifebook.feature.ledger.component.LedgerDropdown
import com.local.lifebook.feature.ledger.component.LedgerScreenHeader
import com.local.lifebook.feature.ledger.component.MonthSwitcher
import com.local.lifebook.feature.ledger.component.categoryColorOf

/** 记账首页：月份切换、汇总、待确认账单、筛选与按日流水列表。 */
@Composable
fun LedgerHomeScreen(
    onOpenRecurring: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LedgerHomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showQuickAdd by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<TransactionEntity?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        // 外层 Scaffold 已处理系统栏内边距，这里不再重复叠加，保证各标签页顶部高度一致
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            FloatingActionButton(onClick = { showQuickAdd = true }) {
                Icon(Icons.Filled.Add, contentDescription = "记一笔")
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
                LedgerScreenHeader(title = "记账") {
                    IconButton(onClick = onOpenRecurring) {
                        Icon(Icons.Filled.DateRange, contentDescription = "周期账单")
                    }
                }
            }
            item {
                MonthSwitcher(
                    text = state.month.titleText(),
                    onPrevious = viewModel::previousMonth,
                    onNext = viewModel::nextMonth,
                )
            }
            item { SummaryCard(expense = state.expenseTotal, income = state.incomeTotal) }

            if (state.drafts.isNotEmpty()) {
                item {
                    DraftSection(
                        drafts = state.drafts,
                        onConfirm = viewModel::confirmDraft,
                        onDiscard = viewModel::discardDraft,
                    )
                }
            }

            item {
                FilterSection(
                    state = state,
                    onKeyword = viewModel::setKeyword,
                    onKind = viewModel::setKind,
                    onCategory = viewModel::setCategory,
                    onAccount = viewModel::setAccount,
                    onMinAmount = viewModel::setMinAmount,
                    onMaxAmount = viewModel::setMaxAmount,
                    onToggle = viewModel::toggleFilters,
                    onClear = viewModel::clearFilters,
                )
            }

            if (state.groups.isEmpty()) {
                item { EmptyHint("本月还没有符合条件的流水，点右下角记一笔") }
            }

            state.groups.forEach { group ->
                item(key = "day-${group.date}") { DayHeader(group) }
                items(group.rows, key = { "row-${it.entity.id}" }) { row ->
                    TransactionItem(row = row, onClick = { editing = row.entity })
                }
            }
        }
    }

    if (showQuickAdd) {
        QuickAddSheet(
            accounts = state.accounts.filter { !it.isArchived },
            expenseCategories = state.expenses,
            incomeCategories = state.incomes,
            onDismiss = { showQuickAdd = false },
            onCreateCategory = { name, color, kind, onCreated ->
                viewModel.addCategory(name, color, kind, onCreated)
            },
            onSave = { input, keepOpen ->
                viewModel.addTransaction(input)
                // 「再记」保存后保留面板继续录入
                if (!keepOpen) showQuickAdd = false
            },
        )
    }

    editing?.let { transaction ->
        TransactionEditDialog(
            transaction = transaction,
            categories = state.expenses + state.incomes,
            accounts = state.accounts,
            onDismiss = { editing = null },
            onSave = { updated ->
                viewModel.updateTransaction(updated)
                editing = null
            },
            onDelete = { deleted ->
                viewModel.deleteTransaction(deleted)
                editing = null
            },
        )
    }
}

@Composable
private fun SummaryCard(expense: Long, income: Long) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(16.dp)) {
            SummaryItem(label = "支出", amount = expense, color = LedgerColors.Expense, modifier = Modifier.weight(1f))
            SummaryItem(label = "收入", amount = income, color = LedgerColors.Income, modifier = Modifier.weight(1f))
            SummaryItem(
                label = "结余",
                amount = income - expense,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SummaryItem(
    label: String,
    amount: Long,
    color: androidx.compose.ui.graphics.Color,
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
private fun DraftSection(
    drafts: List<TransactionRow>,
    onConfirm: (Long) -> Unit,
    onDiscard: (Long) -> Unit,
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "待确认账单（${drafts.size}）",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
                text = "由周期账单自动生成，确认后才计入余额与统计",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
            )
            drafts.forEach { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = row.entity.note.ifBlank { row.categoryName },
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${row.entity.occurredAt.toLocalDate().shortText()} · ${row.accountName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                        )
                    }
                    Text(
                        text = MoneyFormatter.format(row.entity.amount),
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (row.entity.kind == TransactionKind.EXPENSE) {
                            LedgerColors.Expense
                        } else {
                            LedgerColors.Income
                        },
                    )
                    TextButton(onClick = { onConfirm(row.entity.id) }) { Text("确认") }
                    TextButton(onClick = { onDiscard(row.entity.id) }) { Text("忽略") }
                }
            }
        }
    }
}

@Composable
private fun FilterSection(
    state: LedgerHomeUiState,
    onKeyword: (String) -> Unit,
    onKind: (TransactionKind?) -> Unit,
    onCategory: (Long?) -> Unit,
    onAccount: (Long?) -> Unit,
    onMinAmount: (String) -> Unit,
    onMaxAmount: (String) -> Unit,
    onToggle: () -> Unit,
    onClear: () -> Unit,
) {
    val topCategories = (state.expenses + state.incomes)
        .filter { it.parentId == null }
        .map { it.id to it.name }
    val selectedCategory = (state.expenses + state.incomes).firstOrNull { it.id == state.filter.categoryId }
    val selectedAccount = state.accounts.firstOrNull { it.id == state.filter.accountId }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = state.filter.keyword,
            onValueChange = onKeyword,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("搜索备注或分类") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = state.filter.kind == null,
                onClick = { onKind(null) },
                label = { Text("全部") },
            )
            FilterChip(
                selected = state.filter.kind == TransactionKind.EXPENSE,
                onClick = { onKind(TransactionKind.EXPENSE) },
                label = { Text("支出") },
            )
            FilterChip(
                selected = state.filter.kind == TransactionKind.INCOME,
                onClick = { onKind(TransactionKind.INCOME) },
                label = { Text("收入") },
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            LedgerDropdown(
                selectedText = selectedCategory?.name ?: "全部分类",
                options = listOf<Pair<Long?, String>>(null to "全部分类") + topCategories,
                onSelect = onCategory,
                modifier = Modifier.weight(1f),
            )
            LedgerDropdown(
                selectedText = selectedAccount?.name ?: "全部账户",
                options = listOf<Pair<Long?, String>>(null to "全部账户") +
                    state.accounts.map { it.id to it.name },
                onSelect = onAccount,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onToggle) { Text(if (state.filter.expanded) "收起" else "金额") }
        }
        if (state.filter.expanded) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.filter.minAmount,
                    onValueChange = onMinAmount,
                    modifier = Modifier.weight(1f),
                    label = { Text("最低金额") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                OutlinedTextField(
                    value = state.filter.maxAmount,
                    onValueChange = onMaxAmount,
                    modifier = Modifier.weight(1f),
                    label = { Text("最高金额") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            }
            if (state.filter.hasAmountFilter) {
                TextButton(onClick = onClear) { Text("清除金额筛选") }
            }
        }
    }
}

@Composable
private fun DayHeader(group: DayGroup) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = group.date.dayTitleText(),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (group.expense > 0L) {
            Text(
                text = "支 ${MoneyFormatter.format(group.expense)}",
                style = MaterialTheme.typography.bodySmall,
                color = LedgerColors.Expense,
            )
        }
        if (group.income > 0L) {
            Text(
                text = "收 ${MoneyFormatter.format(group.income)}",
                modifier = Modifier.padding(start = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = LedgerColors.Income,
            )
        }
    }
}

@Composable
private fun TransactionItem(row: TransactionRow, onClick: () -> Unit) {
    val color = if (row.categoryColor != 0) {
        Color(row.categoryColor)
    } else {
        categoryColorOf(null, row.entity.categoryId ?: 0L)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryAvatar(name = row.categoryName, color = color)
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
        ) {
            Text(
                text = row.entity.note.ifBlank { row.categoryName },
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${row.categoryName} · ${row.accountName} · ${row.entity.occurredAt.toLocalTimeText()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val isExpense = row.entity.kind == TransactionKind.EXPENSE
        Text(
            text = (if (isExpense) "-" else "+") + MoneyFormatter.format(row.entity.amount),
            style = MaterialTheme.typography.bodyLarge,
            color = if (isExpense) LedgerColors.Expense else LedgerColors.Income,
        )
    }
}
