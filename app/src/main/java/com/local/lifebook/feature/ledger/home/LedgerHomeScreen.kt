package com.local.lifebook.feature.ledger.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.local.lifebook.core.database.entity.TransactionEntity
import com.local.lifebook.core.designsystem.component.LifeCircleIconButton
import com.local.lifebook.core.designsystem.component.TonalChip
import com.local.lifebook.core.designsystem.theme.GlassCard
import com.local.lifebook.core.designsystem.theme.LifeBookRadius
import com.local.lifebook.core.designsystem.theme.LocalLifeBookTokens
import com.local.lifebook.core.model.TransactionKind
import com.local.lifebook.core.time.dayTitleText
import com.local.lifebook.core.time.shortText
import com.local.lifebook.core.time.titleText
import com.local.lifebook.core.time.toLocalDate
import com.local.lifebook.core.util.MoneyFormatter
import com.local.lifebook.feature.ledger.TransactionRow
import com.local.lifebook.feature.ledger.component.EmptyHint
import com.local.lifebook.feature.ledger.component.LedgerColors
import com.local.lifebook.feature.ledger.component.LedgerTransactionItem
import com.local.lifebook.feature.ledger.component.MonthSwitcher
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class FilterPicker { CATEGORY, ACCOUNT, AMOUNT }

/**
 * 记账首页：月度摘要主卡 + 单行筛选 + 按日流水卡。
 * 记一笔由「＋」快速记录抽屉承载，这里不再放独立 FAB。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LedgerHomeScreen(
    onOpenRecurring: () -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier,
    quickAddRequest: Int = 0,
    onOpenStats: () -> Unit = {},
    viewModel: LedgerHomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showQuickAdd by rememberSaveable { mutableStateOf(false) }
    var handledRequest by rememberSaveable { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<TransactionEntity?>(null) }
    var picker by remember { mutableStateOf<FilterPicker?>(null) }

    // 来自全局＋的「记一笔」直达请求；每次只消费一次
    LaunchedEffect(quickAddRequest) {
        if (quickAddRequest > handledRequest) {
            handledRequest = quickAddRequest
            showQuickAdd = true
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        // 外层 Scaffold 已处理系统栏内边距，这里不再重复叠加，保证各标签页顶部高度一致
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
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
                    Text(
                        text = "记账",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 30.sp,
                            lineHeight = 38.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    LifeCircleIconButton(
                        icon = Icons.Filled.Search,
                        contentDescription = "搜索流水",
                        onClick = onOpenSearch,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    LifeCircleIconButton(
                        icon = Icons.Filled.Refresh,
                        contentDescription = "周期账单",
                        onClick = onOpenRecurring,
                    )
                }
            }

            item {
                MonthSwitcher(
                    text = state.month.titleText(),
                    onPrevious = viewModel::previousMonth,
                    onNext = viewModel::nextMonth,
                )
            }

            item {
                MonthlySummaryCard(
                    expense = state.expenseTotal,
                    income = state.incomeTotal,
                    previousExpense = state.previousExpenseTotal,
                    onClick = onOpenStats,
                )
            }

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
                SingleRowFilter(
                    state = state,
                    onClearAll = viewModel::clearFilters,
                    onKind = viewModel::setKind,
                    onOpenPicker = { picker = it },
                    onToggleSort = viewModel::toggleSort,
                )
            }

            if (state.groups.isEmpty()) {
                item { EmptyHint("本月还没有符合条件的流水，点右下角「＋」记一笔") }
            }

            state.groups.forEach { group ->
                item(key = "day-${group.date}") {
                    DayCard(group = group, onRowClick = { editing = it.entity })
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

    picker?.let { target ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { picker = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            when (target) {
                FilterPicker.CATEGORY -> {
                    val options = listOf<Pair<Long?, String>>(null to "全部分类") +
                        (state.expenses + state.incomes)
                            .filter { it.parentId == null }
                            .map { it.id to it.name }
                    PickerSheetContent(
                        title = "选择分类",
                        options = options,
                        selectedId = state.filter.categoryId,
                        onSelect = {
                            viewModel.setCategory(it)
                            picker = null
                        },
                    )
                }
                FilterPicker.ACCOUNT -> {
                    val options = listOf<Pair<Long?, String>>(null to "全部账户") +
                        state.accounts.map { it.id to it.name }
                    PickerSheetContent(
                        title = "选择账户",
                        options = options,
                        selectedId = state.filter.accountId,
                        onSelect = {
                            viewModel.setAccount(it)
                            picker = null
                        },
                    )
                }
                FilterPicker.AMOUNT -> {
                    var minInput by remember(target) { mutableStateOf(state.filter.minAmount) }
                    var maxInput by remember(target) { mutableStateOf(state.filter.maxAmount) }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = "金额区间",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = minInput,
                                onValueChange = { minInput = it },
                                modifier = Modifier.weight(1f),
                                label = { Text("最低金额") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            )
                            OutlinedTextField(
                                value = maxInput,
                                onValueChange = { maxInput = it },
                                modifier = Modifier.weight(1f),
                                label = { Text("最高金额") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            TextButton(
                                onClick = {
                                    viewModel.setMinAmount("")
                                    viewModel.setMaxAmount("")
                                    picker = null
                                },
                                modifier = Modifier.weight(1f),
                            ) { Text("清除金额") }
                            Button(
                                onClick = {
                                    viewModel.setMinAmount(minInput)
                                    viewModel.setMaxAmount(maxInput)
                                    picker = null
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(22.dp),
                            ) { Text("应用") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthlySummaryCard(
    expense: Long,
    income: Long,
    previousExpense: Long,
    onClick: () -> Unit,
) {
    val tokens = LocalLifeBookTokens.current
    val ink = tokens.heroSurface
    val onInk = tokens.onHeroSurface
    val compareText = if (previousExpense > 0L) {
        val percent = ((expense - previousExpense) * 100.0 / previousExpense).roundToInt()
        when {
            percent > 0 -> "较上月 +$percent%"
            percent < 0 -> "较上月 −${abs(percent)}%"
            else -> "与上月持平"
        }
    } else {
        null
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(ink)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "本月支出",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                color = onInk.copy(alpha = 0.7f),
            )
            if (compareText != null) {
                Text(
                    text = compareText,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(onInk.copy(alpha = 0.14f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = onInk,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = MoneyFormatter.format(expense),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 28.sp,
                    lineHeight = 34.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
                color = onInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SummaryMetaLine(label = "收入", amount = income, color = onInk)
                SummaryMetaLine(label = "结余", amount = income - expense, color = onInk)
            }
        }
        Text(
            text = "点按查看统计",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            color = onInk.copy(alpha = 0.5f),
        )
    }
}

@Composable
private fun SummaryMetaLine(
    label: String,
    amount: Long,
    color: androidx.compose.ui.graphics.Color,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            color = color.copy(alpha = 0.62f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = MoneyFormatter.format(amount),
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.5.sp,
                fontFeatureSettings = "tnum",
            ),
            color = color,
            maxLines = 1,
        )
    }
}

@Composable
private fun SingleRowFilter(
    state: LedgerHomeUiState,
    onClearAll: () -> Unit,
    onKind: (TransactionKind?) -> Unit,
    onOpenPicker: (FilterPicker) -> Unit,
    onToggleSort: () -> Unit,
) {
    val filter = state.filter
    val selectedCategory = (state.expenses + state.incomes).firstOrNull { it.id == filter.categoryId }
    val selectedAccount = state.accounts.firstOrNull { it.id == filter.accountId }
    val allSelected = filter.kind == null &&
        filter.categoryId == null &&
        filter.accountId == null &&
        !filter.hasAmountFilter

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TonalChip(
                label = "全部",
                selected = allSelected,
                onClick = onClearAll,
            )
            TonalChip(
                label = "支出",
                selected = filter.kind == TransactionKind.EXPENSE,
                onClick = { onKind(TransactionKind.EXPENSE) },
            )
            TonalChip(
                label = "收入",
                selected = filter.kind == TransactionKind.INCOME,
                onClick = { onKind(TransactionKind.INCOME) },
            )
            TonalChip(
                label = selectedCategory?.name ?: "分类",
                selected = filter.categoryId != null,
                onClick = { onOpenPicker(FilterPicker.CATEGORY) },
            )
            TonalChip(
                label = selectedAccount?.name ?: "账户",
                selected = filter.accountId != null,
                onClick = { onOpenPicker(FilterPicker.ACCOUNT) },
            )
            TonalChip(
                label = "金额",
                selected = filter.hasAmountFilter,
                onClick = { onOpenPicker(FilterPicker.AMOUNT) },
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        LifeCircleIconButton(
            icon = Icons.Filled.SwapVert,
            contentDescription = if (filter.sortAscending) "排序：最早在前" else "排序：最新在前",
            onClick = onToggleSort,
        )
    }
}

@Composable
private fun PickerSheetContent(
    title: String,
    options: List<Pair<Long?, String>>,
    selectedId: Long?,
    onSelect: (Long?) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
    ) {
        Text(
            text = title,
            modifier = Modifier.padding(bottom = 8.dp),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            options.forEach { (id, label) ->
                val selected = id == selectedId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(id) }
                        .padding(horizontal = 4.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = label,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (selected) {
                        Text(
                            text = "✓",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCard(
    group: DayGroup,
    onRowClick: (TransactionRow) -> Unit,
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(LifeBookRadius.Card),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            DayHeader(group)
            group.rows.forEach { row ->
                LedgerTransactionItem(row = row, onClick = { onRowClick(row) })
            }
        }
    }
}

@Composable
private fun DraftSection(
    drafts: List<TransactionRow>,
    onConfirm: (Long) -> Unit,
    onDiscard: (Long) -> Unit,
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(LifeBookRadius.Card),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "待确认账单（${drafts.size}）",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "由周期账单自动生成，确认后才计入余额与统计",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                            text = row.categoryName,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = buildList {
                                if (row.entity.note.isNotBlank()) add(row.entity.note)
                                add(row.entity.occurredAt.toLocalDate().shortText())
                                add(row.accountName)
                            }.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = MoneyFormatter.format(row.entity.amount),
                        style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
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
private fun DayHeader(group: DayGroup) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = group.date.dayTitleText(),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (group.expense > 0L) {
            Text(
                text = "支 ${MoneyFormatter.format(group.expense)}",
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = LedgerColors.Expense,
            )
        }
        if (group.income > 0L) {
            Text(
                text = "收 ${MoneyFormatter.format(group.income)}",
                modifier = Modifier.padding(start = 8.dp),
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = LedgerColors.Income,
            )
        }
    }
}