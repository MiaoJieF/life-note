package com.local.lifebook.feature.todo.edit

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.local.lifebook.core.database.entity.TodoEntity
import com.local.lifebook.core.designsystem.component.FormOptionGroup
import com.local.lifebook.core.designsystem.component.SecondaryTopBar
import com.local.lifebook.core.designsystem.component.TonalChip
import com.local.lifebook.core.model.RepeatType
import com.local.lifebook.core.model.TodoPriority
import com.local.lifebook.core.reminder.ReminderChannel
import com.local.lifebook.core.reminder.ReminderInlineHint
import com.local.lifebook.core.reminder.rememberReminderHealth
import java.time.Instant
import java.time.ZoneOffset
import com.local.lifebook.core.designsystem.feedback.tapFeedback

/** 任务新建/编辑：清单、优先级、截止与提醒、重复、子任务、标签。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodoEditScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TodoEditViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val health by rememberReminderHealth()
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(state.saved) {
        if (state.saved) onBack()
    }

    if (state.loading) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    Column(modifier = modifier.fillMaxSize()) {
        SecondaryTopBar(
            title = if (state.isEditing) "编辑任务" else "新建任务",
            onBack = onBack,
            actionText = "保存",
            onAction = viewModel::save,
            actionEnabled = !state.saving,
            actionContent = if (state.saving) {
                { CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp) }
            } else {
                null
            },
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedTextField(
                value = state.title,
                onValueChange = { value -> viewModel.update { it.copy(title = value) } },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("标题") },
                placeholder = { Text("例如：交水电费") },
                singleLine = true,
            )

            FormSection("清单") {
                FormOptionGroup {
                    state.lists.forEach { list ->
                        TonalChip(
                            label = list.name,
                            selected = state.listId == list.id,
                            onClick = { viewModel.update { it.copy(listId = list.id) } },
                            grouped = true,
                        )
                    }
                }
            }

            FormSection("优先级") {
                FormOptionGroup {
                    TodoPriority.entries.forEach { priority ->
                        TonalChip(
                            label = priority.label(),
                            selected = state.priority == priority,
                            onClick = { viewModel.update { it.copy(priority = priority) } },
                            grouped = true,
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "设置截止时间",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Switch(
                    checked = state.dueEnabled,
                    onCheckedChange = { checked ->
                        viewModel.update { it.copy(dueEnabled = checked) }
                    },
                )
            }

            if (state.dueEnabled) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("${state.dueDate.year}年${state.dueDate.monthValue}月${state.dueDate.dayOfMonth}日")
                    }
                    OutlinedButton(onClick = { showTimePicker = true }) {
                        Text("%02d:%02d".format(state.dueTime / 60, state.dueTime % 60))
                    }
                }

                FormSection("提醒") {
                    FormOptionGroup {
                        reminderOptions.forEach { (value, label) ->
                            TonalChip(
                                label = label,
                                selected = state.remindMinutes == value,
                                onClick = { viewModel.update { it.copy(remindMinutes = value) } },
                                grouped = true,
                            )
                        }
                    }
                    if (state.remindMinutes != null) {
                        ReminderInlineHint(
                            health = health,
                            notificationsEnabled = state.notificationsEnabled,
                            channel = ReminderChannel.TODO,
                            onEnableNotifications = viewModel::enableNotifications,
                        )
                    }
                }
            }

            FormSection("重复") {
                FormOptionGroup {
                    RepeatType.entries.forEach { type ->
                        TonalChip(
                            label = type.label(),
                            selected = state.repeatType == type,
                            onClick = { viewModel.setRepeatType(type) },
                            grouped = true,
                        )
                    }
                }
                when (state.repeatType) {
                    RepeatType.WEEKLY -> FormOptionGroup {
                        weekdayLabels.forEachIndexed { index, label ->
                            val bit = 1 shl index
                            TonalChip(
                                label = label,
                                selected = state.weekdaysMask and bit != 0,
                                onClick = {
                                    viewModel.update {
                                        it.copy(weekdaysMask = it.weekdaysMask xor bit)
                                    }
                                },
                                grouped = true,
                            )
                        }
                    }

                    RepeatType.MONTHLY -> NumberField(
                        label = "每月几号",
                        value = state.monthlyDay,
                        onValueChange = { value ->
                            viewModel.update { it.copy(monthlyDay = value) }
                        },
                    )

                    RepeatType.YEARLY -> Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        NumberField(
                            label = "月",
                            value = state.yearlyMonth,
                            onValueChange = { value ->
                                viewModel.update { it.copy(yearlyMonth = value) }
                            },
                            modifier = Modifier.weight(1f),
                        )
                        NumberField(
                            label = "日",
                            value = state.yearlyDay,
                            onValueChange = { value ->
                                viewModel.update { it.copy(yearlyDay = value) }
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    RepeatType.EVERY_N_DAYS -> NumberField(
                        label = "间隔天数",
                        value = state.everyNDays,
                        onValueChange = { value ->
                            viewModel.update { it.copy(everyNDays = value) }
                        },
                    )

                    else -> Unit
                }
            }

            FormSection("子任务") {
                state.subtasks.forEach { subtask ->
                    SubtaskRow(
                        subtask = subtask,
                        onToggle = { viewModel.toggleSubtask(subtask) },
                        onDelete = { viewModel.deleteSubtask(subtask) },
                    )
                }
                state.pendingSubtasks.forEachIndexed { index, title ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = title,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        IconButton(onClick = { viewModel.removePendingSubtask(index) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "移除子任务")
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = state.newSubtaskText,
                        onValueChange = { value ->
                            viewModel.update { it.copy(newSubtaskText = value) }
                        },
                        modifier = Modifier.weight(1f),
                        label = { Text("添加子任务") },
                        singleLine = true,
                    )
                    TextButton(
                        onClick = viewModel::addSubtask,
                        enabled = state.newSubtaskText.isNotBlank(),
                    ) { Text("添加") }
                }
            }

            OutlinedTextField(
                value = state.tagsText,
                onValueChange = { value -> viewModel.update { it.copy(tagsText = value) } },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("标签") },
                placeholder = { Text("用逗号分隔，例如：工作,本周") },
                singleLine = true,
            )

            OutlinedTextField(
                value = state.note,
                onValueChange = { value -> viewModel.update { it.copy(note = value) } },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("备注") },
                minLines = 2,
                maxLines = 5,
            )

            state.error?.let { error ->
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            if (state.isEditing) {
                OutlinedButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text("删除任务")
                }
            }

            Spacer(modifier = Modifier.size(16.dp))
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.dueDate
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli(),
        )
        DatePickerDialog(
            modifier = Modifier.tapFeedback(),
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val date = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                            viewModel.update { it.copy(dueDate = date) }
                        }
                        showDatePicker = false
                    },
                ) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("取消") }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showTimePicker) {
        val timeState = rememberTimePickerState(
            initialHour = state.dueTime / 60,
            initialMinute = state.dueTime % 60,
            is24Hour = true,
        )
        AlertDialog(
            modifier = Modifier.tapFeedback(),
            onDismissRequest = { showTimePicker = false },
            title = { Text("截止时间") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.update {
                            it.copy(dueTime = timeState.hour * 60 + timeState.minute)
                        }
                        showTimePicker = false
                    },
                ) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("取消") }
            },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            modifier = Modifier.tapFeedback(),
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("删除任务") },
            text = { Text("确定删除「${state.title}」吗？此操作不可恢复。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.delete()
                    },
                ) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun SubtaskRow(
    subtask: TodoEntity,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    val completed = subtask.completedAt != null
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = completed, onCheckedChange = { onToggle() })
        Text(
            text = subtask.title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            textDecoration = if (completed) TextDecoration.LineThrough else null,
            color = if (completed) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
        IconButton(onClick = onDelete) {
            Icon(Icons.Filled.Delete, contentDescription = "删除子任务")
        }
    }
}

@Composable
private fun FormSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        content()
    }
}

@Composable
private fun NumberField(
    label: String,
    value: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = if (value == 0) "" else value.toString(),
        onValueChange = { text ->
            onValueChange(text.filter(Char::isDigit).take(2).toIntOrNull() ?: 0)
        },
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}

private fun TodoPriority.label(): String = when (this) {
    TodoPriority.NONE -> "无"
    TodoPriority.LOW -> "低"
    TodoPriority.MEDIUM -> "中"
    TodoPriority.HIGH -> "高"
}

private fun RepeatType.label(): String = when (this) {
    RepeatType.NONE -> "不重复"
    RepeatType.DAILY -> "每天"
    RepeatType.WEEKLY -> "每周"
    RepeatType.MONTHLY -> "每月"
    RepeatType.YEARLY -> "每年"
    RepeatType.EVERY_N_DAYS -> "每 N 天"
}

private val reminderOptions = listOf(
    null to "不提醒",
    0 to "准时",
    5 to "提前 5 分钟",
    10 to "提前 10 分钟",
    15 to "提前 15 分钟",
    30 to "提前 30 分钟",
    60 to "提前 1 小时",
)

private val weekdayLabels = listOf("一", "二", "三", "四", "五", "六", "日")
