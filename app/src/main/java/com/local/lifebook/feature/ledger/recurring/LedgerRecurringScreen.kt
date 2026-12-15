package com.local.lifebook.feature.ledger.recurring

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.local.lifebook.core.database.entity.AccountEntity
import com.local.lifebook.core.database.entity.CategoryEntity
import com.local.lifebook.core.designsystem.theme.GlassCard
import com.local.lifebook.core.model.RepeatType
import com.local.lifebook.core.model.TransactionKind
import com.local.lifebook.core.util.MoneyFormatter
import com.local.lifebook.feature.ledger.component.EmptyHint
import com.local.lifebook.feature.ledger.component.LedgerColors
import com.local.lifebook.feature.ledger.component.LedgerDropdown
import com.local.lifebook.feature.ledger.component.SectionCard
import com.local.lifebook.feature.ledger.component.TextDropdown
import com.local.lifebook.feature.ledger.component.categoryColorOf
import java.time.LocalDate
import com.local.lifebook.core.designsystem.feedback.tapFeedback

private val ruleLabels = listOf("每天", "每周", "每月", "每年")

/** 周期账单页：管理自动账单模板，到期后在记账首页生成待确认草稿。 */
@Composable
fun LedgerRecurringScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LedgerRecurringViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }) {
                Icon(Icons.Filled.Add, contentDescription = "新增周期账单")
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
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "返回")
                    }
                    Text(
                        text = "周期账单",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    IconButton(onClick = viewModel::generateNow) {
                        Icon(Icons.Filled.Refresh, contentDescription = "检查到期账单")
                    }
                }
            }

            item {
                SectionCard {
                    Text(
                        text = "到期账单会自动生成「待确认」流水，不会直接计入余额。回到记账首页确认后才会入账。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (state.rows.isEmpty()) {
                item { EmptyHint("还没有周期账单，点击右下角新增") }
            }

            items(state.rows.size) { index ->
                val row = state.rows[index]
                RecurringItem(row = row, onDelete = { viewModel.deleteBill(row.bill) })
            }
        }
    }

    if (showAdd) {
        RecurringAddDialog(
            accounts = state.accounts,
            expenseCategories = state.expenseCategories,
            incomeCategories = state.incomeCategories,
            onDismiss = { showAdd = false },
            onSave = { kind, amount, categoryId, accountId, note, ruleType, dayOfMonth ->
                viewModel.addBill(kind, amount, categoryId, accountId, note, ruleType, dayOfMonth)
                showAdd = false
            },
        )
    }
}

@Composable
private fun RecurringItem(row: RecurringRow, onDelete: () -> Unit) {
    val template = row.template
    val color = if (template?.kind == TransactionKind.INCOME) LedgerColors.Income else LedgerColors.Expense
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = template?.note?.ifBlank { row.categoryName } ?: "模板已损坏",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        text = "${row.categoryName} · ${row.accountName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = template?.let { MoneyFormatter.format(it.amount) } ?: "--",
                    style = MaterialTheme.typography.titleMedium,
                    color = color,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${row.ruleText} · 下次 ${row.nextAtText}",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onDelete) {
                    Text(text = "删除", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun RecurringAddDialog(
    accounts: List<AccountEntity>,
    expenseCategories: List<CategoryEntity>,
    incomeCategories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (
        kind: TransactionKind,
        amount: Long,
        categoryId: Long?,
        accountId: Long,
        note: String,
        ruleType: RepeatType,
        dayOfMonth: Int,
    ) -> Unit,
) {
    var kind by remember { mutableStateOf(TransactionKind.EXPENSE) }
    var amountText by remember { mutableStateOf("") }
    var categoryId by remember { mutableStateOf<Long?>(null) }
    var accountId by remember { mutableStateOf(accounts.firstOrNull()?.id) }
    var note by remember { mutableStateOf("") }
    var ruleLabel by remember { mutableStateOf("每月") }
    var dayText by remember {
        mutableStateOf(LocalDate.now().dayOfMonth.toString())
    }

    val categories = if (kind == TransactionKind.EXPENSE) expenseCategories else incomeCategories
    val cents = MoneyFormatter.parseToCents(amountText)
    val day = dayText.toIntOrNull() ?: 0
    val isMonthly = ruleLabel == "每月"
    val ruleType = when (ruleLabel) {
        "每天" -> RepeatType.DAILY
        "每周" -> RepeatType.WEEKLY
        "每年" -> RepeatType.YEARLY
        else -> RepeatType.MONTHLY
    }
    val canSave = cents != null && cents > 0L && accountId != null && (!isMonthly || day in 1..31)

    AlertDialog(
        modifier = Modifier.tapFeedback(),
        onDismissRequest = onDismiss,
        title = { Text("新增周期账单") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = kind == TransactionKind.EXPENSE,
                        onClick = {
                            kind = TransactionKind.EXPENSE
                            categoryId = null
                        },
                        label = { Text("支出") },
                    )
                    FilterChip(
                        selected = kind == TransactionKind.INCOME,
                        onClick = {
                            kind = TransactionKind.INCOME
                            categoryId = null
                        },
                        label = { Text("收入") },
                    )
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("金额（元）") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                LedgerDropdown(
                    selectedText = categories.firstOrNull { it.id == categoryId }?.name ?: "未分类",
                    options = listOf<Pair<Long?, String>>(null to "未分类") +
                        categories.map { it.id to it.name },
                    onSelect = { categoryId = it },
                )
                LedgerDropdown(
                    selectedText = accounts.firstOrNull { it.id == accountId }?.name ?: "选择账户",
                    options = accounts.map { it.id to it.name },
                    onSelect = { id -> if (id != null) accountId = id },
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "重复",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    TextDropdown(
                        selectedText = ruleLabel,
                        options = ruleLabels,
                        onSelect = { ruleLabel = it },
                    )
                }
                if (isMonthly) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "每月几号",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        OutlinedTextField(
                            value = dayText,
                            onValueChange = { dayText = it },
                            modifier = Modifier
                                .width(96.dp)
                                .height(56.dp),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            isError = day !in 1..31,
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("备注（如：房租）") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val amount = cents ?: return@TextButton
                    val account = accountId ?: return@TextButton
                    onSave(kind, amount, categoryId, account, note, ruleType, day)
                },
                enabled = canSave,
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}
