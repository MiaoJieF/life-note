package com.local.lifebook.feature.ledger.accounts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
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
import com.local.lifebook.core.designsystem.theme.GlassCard
import com.local.lifebook.core.model.AccountType
import com.local.lifebook.core.util.MoneyFormatter
import com.local.lifebook.feature.ledger.component.CategoryAvatar
import com.local.lifebook.feature.ledger.component.EmptyHint
import com.local.lifebook.feature.ledger.component.LedgerScreenHeader
import com.local.lifebook.feature.ledger.component.TextDropdown
import com.local.lifebook.core.designsystem.feedback.tapFeedback

private val accountTypeLabels = mapOf(
    AccountType.CASH to "现金",
    AccountType.DEBIT_CARD to "储蓄卡",
    AccountType.CREDIT_CARD to "信用卡",
    AccountType.ALIPAY to "支付宝",
    AccountType.WECHAT to "微信",
    AccountType.OTHER to "其他",
)

/** 账户页：总资产、余额、新增/编辑与归档。归档只隐藏，不删历史流水。 */
@Composable
fun LedgerAccountsScreen(
    modifier: Modifier = Modifier,
    viewModel: LedgerAccountsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<AccountEntity?>(null) }
    var showCreate by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        // 外层 Scaffold 已处理系统栏内边距，这里不再重复叠加，保证各标签页顶部高度一致
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            FloatingActionButton(onClick = { showCreate = true }) {
                Icon(Icons.Filled.Add, contentDescription = "新增账户")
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
            item { LedgerScreenHeader(title = "账户") }

            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "总资产",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = MoneyFormatter.format(state.totalAssets),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            val active = state.rows.filter { !it.account.isArchived }
            val archived = state.rows.filter { it.account.isArchived }

            if (active.isEmpty()) {
                item { EmptyHint("还没有账户，点击右下角新增") }
            }
            items(active.size) { index ->
                val row = active[index]
                AccountItem(
                    row = row,
                    onEdit = { editing = row.account },
                    onToggleArchive = { viewModel.toggleArchive(row.account) },
                )
            }

            if (archived.isNotEmpty()) {
                item {
                    Text(
                        text = "已归档",
                        modifier = Modifier.padding(top = 8.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(archived.size) { index ->
                    val row = archived[index]
                    AccountItem(
                        row = row,
                        onEdit = { editing = row.account },
                        onToggleArchive = { viewModel.toggleArchive(row.account) },
                    )
                }
            }
        }
    }

    if (showCreate || editing != null) {
        AccountEditDialog(
            initial = editing,
            onDismiss = {
                showCreate = false
                editing = null
            },
            onSave = { name, type, initialBalance ->
                val existing = editing
                viewModel.saveAccount(
                    existing?.copy(
                        name = name,
                        type = type,
                        initialBalance = initialBalance,
                    ) ?: AccountEntity(
                        name = name,
                        type = type,
                        initialBalance = initialBalance,
                    ),
                )
                showCreate = false
                editing = null
            },
        )
    }
}

@Composable
private fun AccountItem(
    row: AccountRow,
    onEdit: () -> Unit,
    onToggleArchive: () -> Unit,
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CategoryAvatar(
                    name = row.account.name,
                    color = MaterialTheme.colorScheme.primary,
                    size = 36.dp,
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp),
                ) {
                    Text(
                        text = row.account.name,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (row.account.isArchived) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                    Text(
                        text = accountTypeLabels[row.account.type] ?: "其他",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = MoneyFormatter.format(row.balance),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onEdit) { Text("编辑") }
                TextButton(onClick = onToggleArchive) {
                    Text(if (row.account.isArchived) "恢复" else "归档")
                }
            }
        }
    }
}

@Composable
private fun AccountEditDialog(
    initial: AccountEntity?,
    onDismiss: () -> Unit,
    onSave: (name: String, type: AccountType, initialBalance: Long) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var type by remember { mutableStateOf(initial?.type ?: AccountType.CASH) }
    var balanceText by remember {
        mutableStateOf(initial?.let { MoneyFormatter.plain(it.initialBalance) } ?: "")
    }

    val cents = MoneyFormatter.parseToCents(balanceText.ifBlank { "0" })
    val canSave = name.isNotBlank() && cents != null

    AlertDialog(
        modifier = Modifier.tapFeedback(),
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "新增账户" else "编辑账户") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("账户名称") },
                    singleLine = true,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "类型",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    TextDropdown(
                        selectedText = accountTypeLabels[type] ?: "其他",
                        options = accountTypeLabels.values.toList(),
                        onSelect = { label ->
                            accountTypeLabels.entries.firstOrNull { it.value == label }?.let {
                                type = it.key
                            }
                        },
                    )
                }
                OutlinedTextField(
                    value = balanceText,
                    onValueChange = { balanceText = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("初始余额（元）") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = cents == null,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { cents?.let { onSave(name.trim(), type, it) } },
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
