package com.local.lifebook.feature.ledger.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.local.lifebook.core.database.entity.AccountEntity
import com.local.lifebook.core.database.entity.CategoryEntity
import com.local.lifebook.core.database.entity.TransactionEntity
import com.local.lifebook.core.model.TransactionKind
import com.local.lifebook.core.time.toEpochMillis
import com.local.lifebook.core.time.toLocalDate
import com.local.lifebook.core.util.MoneyFormatter
import com.local.lifebook.feature.ledger.component.LedgerDropdown
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * 流水编辑弹窗。保存时保留原流水的时间点，只允许修改日期，
 * 避免编辑金额时意外改变当天的具体时刻。
 */
@Composable
fun TransactionEditDialog(
    transaction: TransactionEntity,
    categories: List<CategoryEntity>,
    accounts: List<AccountEntity>,
    onDismiss: () -> Unit,
    onSave: (TransactionEntity) -> Unit,
    onDelete: (TransactionEntity) -> Unit,
) {
    var kind by remember(transaction.id) { mutableStateOf(transaction.kind) }
    var amountText by remember(transaction.id) { mutableStateOf(MoneyFormatter.plain(transaction.amount)) }
    var categoryId by remember(transaction.id) { mutableStateOf(transaction.categoryId) }
    var accountId by remember(transaction.id) { mutableStateOf(transaction.accountId) }
    var note by remember(transaction.id) { mutableStateOf(transaction.note) }
    var dateText by remember(transaction.id) {
        mutableStateOf(transaction.occurredAt.toLocalDate().toString())
    }

    val kindCategories = categories.filter { it.kind == kind }
    val cents = MoneyFormatter.parseToCents(amountText)
    val date = runCatching { LocalDate.parse(dateText) }.getOrNull()
    val originalTime = Instant.ofEpochMilli(transaction.occurredAt)
        .atZone(ZoneId.systemDefault())
        .toLocalTime()
    val canSave = cents != null && cents > 0L && date != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "编辑流水") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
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
                    modifier = Modifier.padding(top = 4.dp),
                    label = { Text("金额（元）") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                LedgerDropdown(
                    selectedText = kindCategories.firstOrNull { it.id == categoryId }?.name ?: "未分类",
                    options = listOf<Pair<Long?, String>>(null to "未分类") +
                        kindCategories.map { it.id to it.name },
                    onSelect = { categoryId = it },
                )
                LedgerDropdown(
                    selectedText = accounts.firstOrNull { it.id == accountId }?.name ?: "选择账户",
                    options = accounts.map { it.id to it.name },
                    onSelect = { id -> if (id != null) accountId = id },
                )
                OutlinedTextField(
                    value = dateText,
                    onValueChange = { dateText = it },
                    modifier = Modifier.padding(top = 4.dp),
                    label = { Text("日期（yyyy-MM-dd）") },
                    singleLine = true,
                    isError = date == null,
                    supportingText = { if (date == null) Text("日期格式不正确") },
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("备注") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val validDate = date ?: return@TextButton
                    val amount = cents ?: return@TextButton
                    onSave(
                        transaction.copy(
                            kind = kind,
                            amount = amount,
                            categoryId = categoryId,
                            accountId = accountId,
                            occurredAt = validDate.toEpochMillis(originalTime),
                            note = note.trim(),
                        ),
                    )
                },
                enabled = canSave,
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onDelete(transaction) }) {
                    Text(text = "删除", color = MaterialTheme.colorScheme.error)
                }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        },
    )
}
