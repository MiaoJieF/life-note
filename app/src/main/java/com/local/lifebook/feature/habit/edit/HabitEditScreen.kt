package com.local.lifebook.feature.habit.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.local.lifebook.core.model.HabitFrequency
import java.time.Instant
import java.time.ZoneOffset
import com.local.lifebook.core.designsystem.feedback.tapFeedback

/** 习惯新建/编辑页：频率、目标次数、打卡日、开始日期、提醒、外观与备注。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitEditScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HabitEditViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showArchiveConfirm by remember { mutableStateOf(false) }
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
                text = if (state.isEditing) "编辑习惯" else "新建习惯",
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
                value = state.name,
                onValueChange = { value -> viewModel.update { it.copy(name = value) } },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("名称") },
                placeholder = { Text("例如：每天喝八杯水") },
                singleLine = true,
            )

            FormSection(title = "频率") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HabitFrequency.entries.forEach { frequency ->
                        FilterChip(
                            selected = state.frequency == frequency,
                            onClick = {
                                viewModel.update {
                                    it.copy(
                                        frequency = frequency,
                                        weekdaysMask = if (frequency == HabitFrequency.SPECIFIC_WEEKDAYS &&
                                            it.weekdaysMask == 0
                                        ) {
                                            1 shl (it.startDate.dayOfWeek.value - 1)
                                        } else {
                                            it.weekdaysMask
                                        },
                                    )
                                }
                            },
                            label = { Text(frequencyLabel(frequency)) },
                        )
                    }
                }
                Text(
                    text = when (state.frequency) {
                        HabitFrequency.DAILY -> "每天统计；目标次数大于 1 时可记录多次"
                        HabitFrequency.WEEKLY_TIMES -> "任意一天打卡，按本周累计次数计算完成度"
                        HabitFrequency.MONTHLY_TIMES -> "任意一天打卡，按本月累计次数计算完成度"
                        HabitFrequency.SPECIFIC_WEEKDAYS -> "只在选中的星期需要打卡，休息日不打断连续"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            OutlinedTextField(
                value = state.targetCountText,
                onValueChange = { value ->
                    val digits = value.filter(Char::isDigit).take(3)
                    viewModel.update { it.copy(targetCountText = digits) }
                },
                modifier = Modifier.fillMaxWidth(),
                label = {
                    Text(
                        when (state.frequency) {
                            HabitFrequency.WEEKLY_TIMES -> "每周目标次数"
                            HabitFrequency.MONTHLY_TIMES -> "每月目标次数"
                            else -> "每天目标次数"
                        },
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )

            if (state.frequency == HabitFrequency.SPECIFIC_WEEKDAYS) {
                FormSection(title = "打卡日") {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        weekdayOptions.forEach { (bit, label) ->
                            val selected = state.weekdaysMask and (1 shl bit) != 0
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    viewModel.update {
                                        val mask = if (selected) {
                                            it.weekdaysMask and (1 shl bit).inv()
                                        } else {
                                            it.weekdaysMask or (1 shl bit)
                                        }
                                        it.copy(weekdaysMask = mask)
                                    }
                                },
                                label = { Text(label) },
                            )
                        }
                    }
                }
            }

            FormSection(title = "开始日期") {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("${state.startDate.year}年${state.startDate.monthValue}月${state.startDate.dayOfMonth}日")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "提醒",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                )
                if (state.remindEnabled) {
                    TextButton(onClick = { showTimePicker = true }) {
                        Text("%02d:%02d".format(state.remindTime / 60, state.remindTime % 60))
                    }
                }
                Switch(
                    checked = state.remindEnabled,
                    onCheckedChange = { enabled ->
                        viewModel.update { it.copy(remindEnabled = enabled) }
                    },
                )
            }

            FormSection(title = "外观") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    habitPalette.forEach { colorValue ->
                        val selected = state.color == colorValue
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(colorValue))
                                .then(
                                    if (selected) {
                                        Modifier.border(3.dp, MaterialTheme.colorScheme.onBackground, CircleShape)
                                    } else {
                                        Modifier
                                    },
                                )
                                .clickable { viewModel.update { it.copy(color = colorValue) } },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.size(4.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    habitIcons.forEach { icon ->
                        val selected = state.icon == icon
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                )
                                .clickable {
                                    viewModel.update { it.copy(icon = if (selected) "" else icon) }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(text = icon, fontSize = 20.sp)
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
                maxLines = 4,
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
                    onClick = { showArchiveConfirm = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("归档（保留打卡记录）")
                }
                OutlinedButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text("删除并清空记录")
                }
            }

            Spacer(modifier = Modifier.size(16.dp))
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.startDate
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
                            viewModel.update { it.copy(startDate = date) }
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
            initialHour = state.remindTime / 60,
            initialMinute = state.remindTime % 60,
            is24Hour = true,
        )
        AlertDialog(
            modifier = Modifier.tapFeedback(),
            onDismissRequest = { showTimePicker = false },
            title = { Text("提醒时间") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.update {
                            it.copy(remindTime = timeState.hour * 60 + timeState.minute)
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

    if (showArchiveConfirm) {
        AlertDialog(
            modifier = Modifier.tapFeedback(),
            onDismissRequest = { showArchiveConfirm = false },
            title = { Text("归档习惯") },
            text = { Text("归档后不再出现在今日列表，历史打卡记录保留，可随时恢复。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showArchiveConfirm = false
                        viewModel.archive()
                    },
                ) { Text("归档") }
            },
            dismissButton = {
                TextButton(onClick = { showArchiveConfirm = false }) { Text("取消") }
            },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            modifier = Modifier.tapFeedback(),
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("删除习惯") },
            text = { Text("删除后该习惯的全部打卡记录将一并清空，且无法恢复。建议优先选择归档。") },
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

private fun frequencyLabel(frequency: HabitFrequency): String = when (frequency) {
    HabitFrequency.DAILY -> "每天"
    HabitFrequency.WEEKLY_TIMES -> "每周 N 次"
    HabitFrequency.MONTHLY_TIMES -> "每月 N 次"
    HabitFrequency.SPECIFIC_WEEKDAYS -> "指定周几"
}

private val weekdayOptions = listOf(
    0 to "周一",
    1 to "周二",
    2 to "周三",
    3 to "周四",
    4 to "周五",
    5 to "周六",
    6 to "周日",
)

private val habitPalette = listOf(
    0xFF2E6F63.toInt(),
    0xFFB4602D.toInt(),
    0xFFC62828.toInt(),
    0xFF1565C0.toInt(),
    0xFF6A1B9A.toInt(),
    0xFF00838F.toInt(),
)

private val habitIcons = listOf("🏃", "💧", "📖", "🧘", "💪", "🌙", "✅", "🎯")
