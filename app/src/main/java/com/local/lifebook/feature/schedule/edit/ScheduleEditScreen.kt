package com.local.lifebook.feature.schedule.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.local.lifebook.core.model.RepeatType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import com.local.lifebook.core.designsystem.feedback.tapFeedback

/** 日程新建/编辑：时间、全天、地点、颜色、提醒与重复。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleEditScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ScheduleEditViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showStartDate by remember { mutableStateOf(false) }
    var showEndDate by remember { mutableStateOf(false) }
    var showStartTime by remember { mutableStateOf(false) }
    var showEndTime by remember { mutableStateOf(false) }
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
                text = if (state.isEditing) "编辑日程" else "新建日程",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
            )
            TextButton(onClick = viewModel::save, enabled = !state.saving) {
                if (state.saving) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text("保存")
                }
            }
        }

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
                placeholder = { Text("例如：项目周会") },
                singleLine = true,
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "全天",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Switch(
                    checked = state.allDay,
                    onCheckedChange = { checked ->
                        viewModel.update { it.copy(allDay = checked) }
                    },
                )
            }

            FormSection("开始") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showStartDate = true },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("${state.startDate.year}年${state.startDate.monthValue}月${state.startDate.dayOfMonth}日")
                    }
                    if (!state.allDay) {
                        OutlinedButton(onClick = { showStartTime = true }) {
                            Text("%02d:%02d".format(state.startTime / 60, state.startTime % 60))
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "设置结束时间",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Switch(
                    checked = state.endEnabled,
                    onCheckedChange = { checked ->
                        viewModel.update {
                            it.copy(
                                endEnabled = checked,
                                endDate = if (checked) it.startDate else it.endDate,
                            )
                        }
                    },
                )
            }

            if (state.endEnabled) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showEndDate = true },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("${state.endDate.year}年${state.endDate.monthValue}月${state.endDate.dayOfMonth}日")
                    }
                    if (!state.allDay) {
                        OutlinedButton(onClick = { showEndTime = true }) {
                            Text("%02d:%02d".format(state.endTime / 60, state.endTime % 60))
                        }
                    }
                }
            }

            OutlinedTextField(
                value = state.location,
                onValueChange = { value -> viewModel.update { it.copy(location = value) } },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("地点") },
                singleLine = true,
            )

            FormSection("提醒") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    scheduleReminderOptions.forEach { (value, label) ->
                        FilterChip(
                            selected = state.remindMinutes == value,
                            onClick = { viewModel.update { it.copy(remindMinutes = value) } },
                            label = { Text(label) },
                        )
                    }
                }
            }

            FormSection("重复") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RepeatType.entries.forEach { type ->
                        FilterChip(
                            selected = state.repeatType == type,
                            onClick = { viewModel.setRepeatType(type) },
                            label = { Text(type.label()) },
                        )
                    }
                }
                when (state.repeatType) {
                    RepeatType.WEEKLY -> Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        weekdayLabels.forEachIndexed { index, label ->
                            val bit = 1 shl index
                            FilterChip(
                                selected = state.weekdaysMask and bit != 0,
                                onClick = {
                                    viewModel.update {
                                        it.copy(weekdaysMask = it.weekdaysMask xor bit)
                                    }
                                },
                                label = { Text(label) },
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

            FormSection("颜色") {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    schedulePalette.forEach { value ->
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(value))
                                .clickable { viewModel.update { it.copy(color = value) } },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (state.color == value) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(Color.White),
                                )
                            }
                        }
                    }
                }
            }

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
                    Text("删除日程")
                }
            }

            Spacer(modifier = Modifier.size(16.dp))
        }
    }

    if (showStartDate) {
        PickDateDialog(
            initial = state.startDate,
            onDismiss = { showStartDate = false },
            onPick = { date -> viewModel.update { it.copy(startDate = date) } },
        )
    }
    if (showEndDate) {
        PickDateDialog(
            initial = state.endDate,
            onDismiss = { showEndDate = false },
            onPick = { date -> viewModel.update { it.copy(endDate = date) } },
        )
    }
    if (showStartTime) {
        PickTimeDialog(
            title = "开始时间",
            initialMinuteOfDay = state.startTime,
            onDismiss = { showStartTime = false },
            onPick = { value -> viewModel.update { it.copy(startTime = value) } },
        )
    }
    if (showEndTime) {
        PickTimeDialog(
            title = "结束时间",
            initialMinuteOfDay = state.endTime,
            onDismiss = { showEndTime = false },
            onPick = { value -> viewModel.update { it.copy(endTime = value) } },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            modifier = Modifier.tapFeedback(),
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("删除日程") },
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickDateDialog(
    initial: LocalDate,
    onDismiss: () -> Unit,
    onPick: (LocalDate) -> Unit,
) {
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initial
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli(),
    )
    DatePickerDialog(
        modifier = Modifier.tapFeedback(),
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        onPick(
                            Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate(),
                        )
                    }
                    onDismiss()
                },
            ) { Text("确定") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    ) {
        DatePicker(state = pickerState)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickTimeDialog(
    title: String,
    initialMinuteOfDay: Int,
    onDismiss: () -> Unit,
    onPick: (Int) -> Unit,
) {
    val timeState = rememberTimePickerState(
        initialHour = initialMinuteOfDay / 60,
        initialMinute = initialMinuteOfDay % 60,
        is24Hour = true,
    )
    AlertDialog(
        modifier = Modifier.tapFeedback(),
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { TimePicker(state = timeState) },
        confirmButton = {
            TextButton(
                onClick = {
                    onPick(timeState.hour * 60 + timeState.minute)
                    onDismiss()
                },
            ) { Text("确定") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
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

private fun RepeatType.label(): String = when (this) {
    RepeatType.NONE -> "不重复"
    RepeatType.DAILY -> "每天"
    RepeatType.WEEKLY -> "每周"
    RepeatType.MONTHLY -> "每月"
    RepeatType.YEARLY -> "每年"
    RepeatType.EVERY_N_DAYS -> "每 N 天"
}

private val scheduleReminderOptions = listOf(
    -1 to "不提醒",
    0 to "准时",
    5 to "提前 5 分钟",
    15 to "提前 15 分钟",
    30 to "提前 30 分钟",
    60 to "提前 1 小时",
)

private val weekdayLabels = listOf("一", "二", "三", "四", "五", "六", "日")

private val schedulePalette = listOf(
    0xFF2E6F63.toInt(),
    0xFFB4602D.toInt(),
    0xFFC62828.toInt(),
    0xFF1565C0.toInt(),
    0xFF6A1B9A.toInt(),
    0xFF00838F.toInt(),
)
