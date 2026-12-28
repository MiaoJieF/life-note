package com.local.lifebook.feature.ledger.budget

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.local.lifebook.core.database.entity.BudgetEntity
import com.local.lifebook.core.database.entity.CategoryEntity
import com.local.lifebook.core.time.titleText
import com.local.lifebook.core.util.MoneyFormatter
import com.local.lifebook.feature.ledger.component.BudgetProgress
import com.local.lifebook.feature.ledger.component.CategoryAvatar
import com.local.lifebook.feature.ledger.component.EmptyHint
import com.local.lifebook.feature.ledger.component.LedgerDropdown
import com.local.lifebook.feature.ledger.component.LedgerScreenHeader
import com.local.lifebook.feature.ledger.component.MonthSwitcher
import com.local.lifebook.feature.ledger.component.SectionCard
import com.local.lifebook.feature.ledger.component.categoryColorOf
import com.local.lifebook.core.designsystem.feedback.tapFeedback

/** 预算页：月度总预算与分类预算的进度与提醒线。 */
@Composable
fun LedgerBudgetScreen(
    modifier: Modifier = Modifier,
    viewModel: LedgerBudgetViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var dialogVisible by rememberSaveable { mutableStateOf(false) }
    var dialogCategoryId by rememberSaveable { mutableStateOf<Long?>(null) }
    var dialogAmount by rememberSaveable { mutableStateOf("") }

    fun openDialog(categoryId: Long?, amount: Long) {
        dialogCategoryId = categoryId
        dialogAmount = if (amount > 0L) MoneyFormatter.plain(amount) else ""
        dialogVisible = true
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { LedgerScreenHeader(title = "预算") }
        item {
            MonthSwitcher(
                text = state.month.titleText(),
                onPrevious = viewModel::previousMonth,
                onNext = viewModel::nextMonth,
            )
        }

        item {
            SectionCard(title = "总预算") {
                val totalBudget = state.totalBudget
                if (totalBudget == null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "本月支出 ${MoneyFormatter.format(state.totalSpent)}，尚未设置总预算",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(onClick = { openDialog(null, 0L) }) { Text("设置") }
                    }
                } else {
                    BudgetProgress(
                        label = "本月总预算",
                        spent = state.totalSpent,
                        limit = totalBudget.amount,
                        threshold = totalBudget.alertThreshold,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = { openDialog(null, totalBudget.amount) }) { Text("修改") }
                        TextButton(onClick = { viewModel.deleteBudget(totalBudget) }) { Text("删除") }
                    }
                }
            }
        }

        item {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "分类预算",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    TextButton(onClick = { openDialog(state.expenseCategories.firstOrNull()?.id, 0L) }) {
                        Text("添加")
                    }
                }
                if (state.rows.isEmpty()) {
                    EmptyHint("还没有分类预算，点击「添加」为餐饮、交通等分类分别设限额")
                } else {
                    state.rows.forEachIndexed { index, row ->
                        CategoryBudgetItem(
                            row = row,
                            showDivider = index > 0,
                            onEdit = { openDialog(row.category.id, row.budget.amount) },
                            onDelete = { viewModel.deleteBudget(row.budget) },
                        )
                    }
                }
            }
        }
    }

    if (dialogVisible) {
        BudgetEditDialog(
            categories = state.expenseCategories,
            initialCategoryId = dialogCategoryId,
            initialAmount = dialogAmount,
            onDismiss = { dialogVisible = false },
            onSave = { categoryId, cents ->
                viewModel.saveBudget(categoryId, cents)
                dialogVisible = false
            },
        )
    }
}

/** 分类预算行：直接排在「分类预算」卡片内，用细分割线区分，不再套第二层玻璃卡片。 */
@Composable
private fun CategoryBudgetItem(
    row: CategoryBudgetRow,
    showDivider: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp),
    ) {
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(bottom = 10.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onEdit),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CategoryAvatar(
                name = row.category.name,
                color = categoryColorOf(row.category, row.category.id),
                size = 32.dp,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 10.dp),
            ) {
                Text(
                    text = row.category.name,
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text = "预算 ${MoneyFormatter.format(row.budget.amount)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onDelete) { Text("删除") }
        }
        BudgetProgress(
            label = "已用",
            spent = row.spent,
            limit = row.budget.amount,
            threshold = row.budget.alertThreshold,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun BudgetEditDialog(
    categories: List<CategoryEntity>,
    initialCategoryId: Long?,
    initialAmount: String,
    onDismiss: () -> Unit,
    onSave: (categoryId: Long?, amount: Long) -> Unit,
) {
    var categoryId by remember { mutableStateOf(initialCategoryId) }
    var amountText by remember { mutableStateOf(initialAmount) }
    val cents = MoneyFormatter.parseToCents(amountText)
    val categoryName = categories.firstOrNull { it.id == categoryId }?.name ?: "总预算"

    AlertDialog(
        modifier = Modifier.tapFeedback(),
        onDismissRequest = onDismiss,
        title = { Text("设置月度预算") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LedgerDropdown(
                    selectedText = categoryName,
                    options = listOf<Pair<Long?, String>>(null to "总预算") +
                        categories.map { it.id to it.name },
                    onSelect = { categoryId = it },
                    fillWidth = true,
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("预算金额（元）") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { cents?.let { onSave(categoryId, it) } },
                enabled = cents != null && cents > 0L,
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}
