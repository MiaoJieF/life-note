package com.local.lifebook.feature.ledger.home

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import com.local.lifebook.core.designsystem.component.SegmentedTabs
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.local.lifebook.core.database.entity.AccountEntity
import com.local.lifebook.core.database.entity.CategoryEntity
import com.local.lifebook.core.database.entity.TransactionEntity
import com.local.lifebook.core.designsystem.feedback.tapFeedback
import com.local.lifebook.core.model.TransactionKind
import com.local.lifebook.core.time.toEpochMillis
import com.local.lifebook.core.time.toLocalDate
import com.local.lifebook.core.util.MoneyFormatter
import com.local.lifebook.feature.ledger.component.normalizeCategoryColor
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 流水编辑弹窗。保存时保留原流水的时间点，只允许修改日期，
 * 避免编辑金额时意外改变当天的具体时刻。
 */
@OptIn(ExperimentalMaterial3Api::class)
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
    var date by remember(transaction.id) { mutableStateOf(transaction.occurredAt.toLocalDate()) }
    var showDatePicker by remember { mutableStateOf(false) }

    val kindCategories = categories.filter { it.kind == kind }
    val cents = MoneyFormatter.parseToCents(amountText)
    val canSave = cents != null && cents > 0L
    val originalTime = Instant.ofEpochMilli(transaction.occurredAt)
        .atZone(ZoneId.systemDefault())
        .toLocalTime()
    val selectedCategory = kindCategories.firstOrNull { it.id == categoryId }
    val selectedAccount = accounts.firstOrNull { it.id == accountId }

    // 编辑弹窗必须完全不透明：默认 surfaceContainerHigh 带 0.80 透明度，会让后方流水透出来
    val editFieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
    )

    AlertDialog(
        modifier = Modifier.tapFeedback(),
        onDismissRequest = onDismiss,
        title = { Text(text = "编辑流水") },
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SegmentedTabs(
                    options = listOf("支出", "收入"),
                    selectedIndex = if (kind == TransactionKind.EXPENSE) 0 else 1,
                    onSelect = { index ->
                        kind = if (index == 0) TransactionKind.EXPENSE else TransactionKind.INCOME
                        categoryId = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    dense = true,
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    label = { Text("金额（元）") },
                    prefix = { Text("¥") },
                    textStyle = MaterialTheme.typography.headlineSmall,
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = editFieldColors,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                CategorySelector(
                    category = selectedCategory,
                    categories = kindCategories,
                    onSelect = { categoryId = it },
                )
                AccountSelector(
                    account = selectedAccount,
                    accounts = accounts,
                    onSelect = { id -> if (id != null) accountId = id },
                )
                SelectionRow(
                    label = "日期",
                    value = date.atDisplay(),
                    onClick = { showDatePicker = true },
                    leading = {
                        Icon(
                            imageVector = Icons.Filled.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    },
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("备注") },
                    placeholder = { Text("可选") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = editFieldColors,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val amount = cents ?: return@TextButton
                    onSave(
                        transaction.copy(
                            kind = kind,
                            amount = amount,
                            categoryId = categoryId,
                            accountId = accountId,
                            occurredAt = date.toEpochMillis(originalTime),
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

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = date.toEpochDay() * MILLIS_PER_DAY,
        )
        DatePickerDialog(
            modifier = Modifier.tapFeedback(),
            onDismissRequest = { showDatePicker = false },
            colors = DatePickerDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surface,
            ),
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let {
                            date = LocalDate.ofEpochDay(it / MILLIS_PER_DAY)
                        }
                        showDatePicker = false
                    },
                ) {
                    Text("确定")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("取消") }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

/** 分类选择：行内点击展开菜单，菜单项带分类色点，当前项打勾。 */
@Composable
private fun CategorySelector(
    category: CategoryEntity?,
    categories: List<CategoryEntity>,
    onSelect: (Long?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        SelectionRow(
            label = "分类",
            value = category?.name ?: "未分类",
            onClick = { expanded = true },
            leading = {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(
                            color = category?.let { Color(normalizeCategoryColor(it.color)) }
                                ?: MaterialTheme.colorScheme.outline,
                            shape = CircleShape,
                        ),
                )
            },
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.tapFeedback(),
        ) {
            DropdownMenuItem(
                text = { Text("未分类") },
                trailingIcon = {
                    if (category == null) Icon(Icons.Filled.Check, contentDescription = null)
                },
                onClick = {
                    expanded = false
                    onSelect(null)
                },
            )
            categories.forEach { item ->
                DropdownMenuItem(
                    text = { Text(item.name) },
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(Color(normalizeCategoryColor(item.color)), CircleShape),
                        )
                    },
                    trailingIcon = {
                        if (item.id == category?.id) {
                            Icon(Icons.Filled.Check, contentDescription = null)
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelect(item.id)
                    },
                )
            }
        }
    }
}

/** 统一样式的可点击选择行：左侧说明/图标 + 当前值 + 下拉箭头。 */
@Composable
private fun AccountSelector(
    account: AccountEntity?,
    accounts: List<AccountEntity>,
    onSelect: (Long?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        SelectionRow(
            label = "账户",
            value = account?.name ?: "选择账户",
            onClick = { expanded = true },
            leading = {
                Icon(
                    imageVector = Icons.Filled.AccountBalanceWallet,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.tapFeedback(),
        ) {
            accounts.forEach { item ->
                DropdownMenuItem(
                    text = { Text(item.name) },
                    trailingIcon = {
                        if (item.id == account?.id) {
                            Icon(Icons.Filled.Check, contentDescription = null)
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelect(item.id)
                    },
                )
            }
        }
    }
}

@Composable
private fun SelectionRow(
    label: String,
    value: String,
    onClick: () -> Unit,
    leading: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leading()
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.weight(1f))
            Icon(
                imageVector = Icons.Filled.ArrowDropDown,
                contentDescription = "${label}选择",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private const val MILLIS_PER_DAY = 86_400_000L

private val DatePattern: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy年M月d日 E", Locale.CHINA)

private fun LocalDate.atDisplay(): String = format(DatePattern)
