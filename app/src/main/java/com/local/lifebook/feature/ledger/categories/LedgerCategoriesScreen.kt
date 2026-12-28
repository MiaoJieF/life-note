package com.local.lifebook.feature.ledger.categories

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import com.local.lifebook.core.designsystem.component.SegmentedTabs
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.local.lifebook.core.database.entity.CategoryEntity
import com.local.lifebook.core.designsystem.theme.GlassCard
import com.local.lifebook.core.model.TransactionKind
import com.local.lifebook.feature.ledger.component.CategoryAvatar
import com.local.lifebook.feature.ledger.component.CategoryPalette
import com.local.lifebook.feature.ledger.component.EmptyHint
import com.local.lifebook.feature.ledger.component.LedgerDropdown
import com.local.lifebook.feature.ledger.component.LedgerScreenHeader
import com.local.lifebook.feature.ledger.component.categoryColorOf
import com.local.lifebook.feature.ledger.component.normalizeCategoryColor
import com.local.lifebook.core.designsystem.feedback.tapFeedback

/** 分类页：支出/收入切换，一级分类下可挂二级分类。 */
@Composable
fun LedgerCategoriesScreen(
    modifier: Modifier = Modifier,
    viewModel: LedgerCategoriesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var dialogVisible by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<CategoryEntity?>(null) }
    var presetParentId by remember { mutableStateOf<Long?>(null) }

    fun openCreate(parentId: Long?) {
        editing = null
        presetParentId = parentId
        dialogVisible = true
    }

    fun openEdit(category: CategoryEntity) {
        editing = category
        presetParentId = category.parentId
        dialogVisible = true
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            LedgerScreenHeader(title = "分类") {
                TextButton(onClick = { openCreate(null) }) { Text("新增") }
            }
        }

        item {
            SegmentedTabs(
                    options = listOf("支出", "收入"),
                    selectedIndex = if (state.kind == TransactionKind.EXPENSE) 0 else 1,
                    onSelect = { index ->
                        viewModel.setKind(
                            if (index == 0) TransactionKind.EXPENSE else TransactionKind.INCOME,
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    dense = true,
                )
        }

        if (state.groups.isEmpty()) {
            item { EmptyHint("当前还没有分类，点击右上角新增") }
        }

        items(state.groups.size) { index ->
            val group = state.groups[index]
            CategoryGroupCard(
                group = group,
                onAddChild = { openCreate(group.parent.id) },
                onEditParent = { openEdit(group.parent) },
                onEditChild = { openEdit(it) },
            )
        }
    }

    if (dialogVisible) {
        CategoryEditDialog(
            initial = editing,
            kind = state.kind,
            parents = state.all.filter { it.parentId == null },
            initialParentId = presetParentId,
            onDismiss = { dialogVisible = false },
            onSave = { category ->
                viewModel.saveCategory(category)
                dialogVisible = false
            },
            onDelete = { category ->
                viewModel.deleteCategory(category)
                dialogVisible = false
            },
        )
    }
}

@Composable
private fun CategoryGroupCard(
    group: CategoryGroup,
    onAddChild: () -> Unit,
    onEditParent: () -> Unit,
    onEditChild: (CategoryEntity) -> Unit,
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CategoryAvatar(
                    name = group.parent.name,
                    color = categoryColorOf(group.parent, group.parent.id),
                    size = 34.dp,
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp),
                ) {
                    Text(text = group.parent.name, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = if (group.children.isEmpty()) "一级分类" else "${group.children.size} 个子分类",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onAddChild) { Text("子类") }
                TextButton(onClick = onEditParent) { Text("编辑") }
            }
            group.children.forEach { child ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 44.dp, top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CategoryAvatar(
                        name = child.name,
                        color = categoryColorOf(child, child.id),
                        size = 26.dp,
                    )
                    Text(
                        text = child.name,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 8.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    TextButton(onClick = { onEditChild(child) }) { Text("编辑") }
                }
            }
        }
    }
}

@Composable
private fun CategoryEditDialog(
    initial: CategoryEntity?,
    kind: TransactionKind,
    parents: List<CategoryEntity>,
    initialParentId: Long?,
    onDismiss: () -> Unit,
    onSave: (CategoryEntity) -> Unit,
    onDelete: (CategoryEntity) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var parentId by remember { mutableStateOf(initialParentId) }
    var color by remember { mutableStateOf(initial?.color?.takeIf { it != 0 }?.let(::normalizeCategoryColor) ?: CategoryPalette.first()) }

    // 一级分类不允许再挂父级，避免出现循环层级
    val parentLocked = initial != null && initial.parentId == null
    val availableParents = parents.filter { it.id != initial?.id }
    val selectedParentName = availableParents.firstOrNull { it.id == parentId }?.name ?: "无（一级分类）"

    AlertDialog(
        modifier = Modifier.tapFeedback(),
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "新增分类" else "编辑分类") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("分类名称") },
                    singleLine = true,
                )
                if (!parentLocked) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "父分类",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        LedgerDropdown(
                            selectedText = selectedParentName,
                            options = listOf<Pair<Long?, String>>(null to "无（一级分类）") +
                                availableParents.map { it.id to it.name },
                            onSelect = { parentId = it },
                        )
                    }
                }
                Text(text = "颜色", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CategoryPalette.forEach { argb ->
                        ColorDot(
                            argb = argb,
                            selected = argb == color,
                            onClick = { color = argb },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        CategoryEntity(
                            id = initial?.id ?: 0L,
                            name = name.trim(),
                            kind = kind,
                            parentId = if (parentLocked) null else parentId,
                            icon = initial?.icon ?: "",
                            color = color,
                            sortOrder = initial?.sortOrder ?: 999,
                        ),
                    )
                },
                enabled = name.isNotBlank(),
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            Row {
                if (initial != null) {
                    TextButton(onClick = { onDelete(initial) }) {
                        Text(text = "删除", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        },
    )
}

@Composable
private fun ColorDot(argb: Int, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(Color(argb))
            .then(
                if (selected) {
                    Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                } else {
                    Modifier
                },
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
