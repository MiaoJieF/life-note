package com.local.lifebook.feature.todo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.local.lifebook.core.database.entity.TodoEntity
import com.local.lifebook.core.database.entity.TodoListEntity
import com.local.lifebook.core.designsystem.theme.GlassCard
import com.local.lifebook.core.model.TodoPriority
import com.local.lifebook.feature.todo.domain.TodoRange
import com.local.lifebook.feature.todo.domain.TodoTimeRules
import com.local.lifebook.core.designsystem.feedback.tapFeedback

/** 待办列表：今天 / 最近 7 天 / 全部 / 按清单，支持完成、删除与清单管理。 */
@Composable
fun TodoScreen(
    onBack: () -> Unit,
    onAdd: (Long) -> Unit,
    onEdit: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TodoViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var pendingDelete by remember { mutableStateOf<TodoEntity?>(null) }
    var pendingDeleteList by remember { mutableStateOf<TodoListEntity?>(null) }
    var showListManager by remember { mutableStateOf(false) }
    var editingList by remember { mutableStateOf<TodoListEntity?>(null) }

    val defaultListId = state.selectedListId ?: state.lists.firstOrNull()?.id

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            if (defaultListId != null) {
                FloatingActionButton(onClick = { onAdd(defaultListId) }) {
                    Icon(Icons.Filled.Add, contentDescription = "新建任务")
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                }
                Text(
                    text = "待办",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                )
                TextButton(onClick = { showListManager = true }) { Text("清单") }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TodoRange.entries.forEach { range ->
                    FilterChip(
                        selected = state.range == range,
                        onClick = { viewModel.setRange(range) },
                        label = { Text(range.label) },
                    )
                }
            }

            if (state.range == TodoRange.LIST) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = state.selectedListId == null,
                        onClick = { viewModel.selectList(null) },
                        label = { Text("全部清单") },
                    )
                    state.lists.forEach { list ->
                        FilterChip(
                            selected = state.selectedListId == list.id,
                            onClick = { viewModel.selectList(list.id) },
                            label = { Text("${list.name} ${list.taskCount}") },
                        )
                    }
                }
            }

            when {
                state.loading -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }

                state.items.isEmpty() -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f)
                        .padding(32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = when (state.range) {
                                TodoRange.TODAY -> "今天没有待办"
                                TodoRange.WEEK -> "最近 7 天没有待办"
                                TodoRange.ALL -> "还没有任务"
                                TodoRange.LIST -> "这个清单下没有任务"
                            },
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = "点右下角 + 新建一个任务，截止时间可以设置提醒",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                else -> LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(state.items, key = { it.entity.id }) { item ->
                        TodoCard(
                            item = item,
                            onClick = { onEdit(item.entity.id) },
                            onToggle = { viewModel.toggleCompleted(item.entity) },
                            onDelete = { pendingDelete = item.entity },
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { todo ->
        AlertDialog(
            modifier = Modifier.tapFeedback(),
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除任务") },
            text = { Text("确定删除「${todo.title}」吗？子任务会一并删除。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.delete(todo)
                        pendingDelete = null
                    },
                ) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("取消") }
            },
        )
    }

    if (showListManager) {
        AlertDialog(
            modifier = Modifier.tapFeedback(),
            onDismissRequest = { showListManager = false },
            title = { Text("清单管理") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (state.lists.isEmpty()) {
                        Text(
                            text = "还没有清单，先新建一个",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    state.lists.forEach { list ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(listColor(list.color)),
                            )
                            Text(
                                text = list.name,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 10.dp),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                text = "${list.taskCount}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            IconButton(
                                onClick = {
                                    showListManager = false
                                    editingList = TodoListEntity(
                                        id = list.id,
                                        name = list.name,
                                        color = list.color,
                                    )
                                },
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = "编辑清单")
                            }
                            IconButton(
                                onClick = {
                                    showListManager = false
                                    pendingDeleteList = TodoListEntity(
                                        id = list.id,
                                        name = list.name,
                                        color = list.color,
                                    )
                                },
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = "删除清单")
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showListManager = false
                        editingList = TodoListEntity(name = "")
                    },
                ) {
                    Text("新建清单")
                }
            },
            dismissButton = {
                TextButton(onClick = { showListManager = false }) { Text("完成") }
            },
        )
    }

    editingList?.let { list ->
        var name by remember(list.id) { mutableStateOf(list.name) }
        var color by remember(list.id) { mutableStateOf(list.color) }
        AlertDialog(
            modifier = Modifier.tapFeedback(),
            onDismissRequest = { editingList = null },
            title = { Text(if (list.id > 0L) "编辑清单" else "新建清单") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("清单名称") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        todoPalette.forEach { value ->
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color(value))
                                    .clickable { color = value },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (color == value) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(Color.White),
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (name.isNotBlank()) {
                            if (list.id > 0L) {
                                viewModel.saveList(list.copy(name = name.trim(), color = color))
                            } else {
                                viewModel.createList(name)
                            }
                        }
                        editingList = null
                    },
                ) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { editingList = null }) { Text("取消") }
            },
        )
    }

    pendingDeleteList?.let { list ->
        AlertDialog(
            modifier = Modifier.tapFeedback(),
            onDismissRequest = { pendingDeleteList = null },
            title = { Text("删除清单") },
            text = {
                val count = state.lists.firstOrNull { it.id == list.id }?.taskCount ?: 0
                Text("确定删除「${list.name}」吗？其中 $count 条未完成任务会一并删除。")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteList(list)
                        pendingDeleteList = null
                    },
                ) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteList = null }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun TodoCard(
    item: TodoTaskItem,
    onClick: () -> Unit,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    val todo = item.entity
    val completed = todo.completedAt != null
    val dueColor = if (item.overdue) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    GlassCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = completed, onCheckedChange = { onToggle() })
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = todo.title,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyLarge,
                        textDecoration = if (completed) TextDecoration.LineThrough else null,
                        color = if (completed) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (todo.priority != TodoPriority.NONE) {
                        Text(
                            text = todo.priority.label(),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (todo.priority == TodoPriority.HIGH) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.secondary
                            },
                        )
                    }
                }
                if (todo.dueAt != null) {
                    Text(
                        text = TodoTimeRules.dueText(todo.dueAt) + if (item.overdue) " · 已过期" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = dueColor,
                    )
                }
                val extra = buildList {
                    if (item.subtaskTotal > 0) add("子任务 ${item.subtaskDone}/${item.subtaskTotal}")
                    if (todo.tags.isNotBlank()) {
                        add(todo.tags.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                            .joinToString(" ") { "#$it" })
                    }
                }
                if (extra.isNotEmpty()) {
                    Text(
                        text = extra.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = "删除任务",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun TodoPriority.label(): String = when (this) {
    TodoPriority.NONE -> "无"
    TodoPriority.LOW -> "低"
    TodoPriority.MEDIUM -> "中"
    TodoPriority.HIGH -> "高"
}

@Composable
private fun listColor(value: Int): Color =
    if (value != 0) Color(value) else MaterialTheme.colorScheme.primary

private val todoPalette = listOf(
    0xFF2E6F63.toInt(),
    0xFFB4602D.toInt(),
    0xFFC62828.toInt(),
    0xFF1565C0.toInt(),
    0xFF6A1B9A.toInt(),
    0xFF00838F.toInt(),
)
