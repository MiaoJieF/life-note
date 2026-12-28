package com.local.lifebook.feature.habit.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.local.lifebook.core.designsystem.component.FormOptionGroup
import com.local.lifebook.core.designsystem.component.SecondaryTopBar
import com.local.lifebook.core.designsystem.component.TonalChip
import com.local.lifebook.core.designsystem.feedback.tapFeedback
import com.local.lifebook.core.designsystem.icon.LifeBookIcons
import com.local.lifebook.core.designsystem.theme.GlassCard
import com.local.lifebook.core.model.HabitFrequency
import com.local.lifebook.feature.habit.HabitColors
import java.time.Instant
import java.time.ZoneOffset

/** 习惯新建/编辑页：轻卡片分组表单，顶部实时预览名称与外观。 */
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

    val accent = if (state.color == HabitColors.FOLLOW_THEME) {
        MaterialTheme.colorScheme.primary
    } else {
        Color(HabitColors.normalize(state.color))
    }
    val targetCount = state.targetCountText.toIntOrNull() ?: 1
    val timeText = "%02d:%02d".format(state.remindTime / 60, state.remindTime % 60)
    val dateText = "${state.startDate.year}年${state.startDate.monthValue}月${state.startDate.dayOfMonth}日"

    Column(modifier = modifier.fillMaxSize()) {
        SecondaryTopBar(
            title = if (state.isEditing) "编辑习惯" else "新建习惯",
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

        state.error?.let { message ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = message,
                    modifier = Modifier.padding(start = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 名片：实时预览图标/色调，名称直接编辑
            EditCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val previewIcon = LifeBookIcons.habitIcon(state.icon)
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (previewIcon != null) {
                            Icon(
                                imageVector = previewIcon,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(26.dp),
                            )
                        } else {
                            Text(
                                text = state.name.trim().take(1).ifEmpty { "习" },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = accent,
                            )
                        }
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "习惯名称",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        HabitTextField(
                            value = state.name,
                            onValueChange = { value -> viewModel.update { it.copy(name = value) } },
                            placeholder = "给这个习惯起个名字",
                            singleLine = true,
                            isError = state.error == "请填写习惯名称",
                        )
                    }
                }
            }

            // 节奏：频率、打卡日、目标次数
            EditCard(title = "节奏", subtitle = "什么时候做，每次做多少") {
                FormOptionGroup {
                    HabitFrequency.entries.forEach { frequency ->
                        TonalChip(
                            label = frequencyLabel(frequency),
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
                            grouped = true,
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

                if (state.frequency == HabitFrequency.SPECIFIC_WEEKDAYS) {
                    Text(
                        text = "打卡日",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        weekdayOptions.forEach { (bit, label) ->
                            val selected = state.weekdaysMask and (1 shl bit) != 0
                            val shape = CircleShape
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clip(shape)
                                    .background(
                                        if (selected) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                        },
                                    )
                                    .then(
                                        if (selected) {
                                            Modifier.border(
                                                width = 1.dp,
                                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                                shape = shape,
                                            )
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .clickable {
                                        viewModel.update {
                                            val mask = if (selected) {
                                                it.weekdaysMask and (1 shl bit).inv()
                                            } else {
                                                it.weekdaysMask or (1 shl bit)
                                            }
                                            it.copy(weekdaysMask = mask)
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                    }
                }

                TargetStepper(
                    label = when (state.frequency) {
                        HabitFrequency.WEEKLY_TIMES -> "每周目标次数"
                        HabitFrequency.MONTHLY_TIMES -> "每月目标次数"
                        else -> "每天目标次数"
                    },
                    count = targetCount,
                    onCountChange = { next ->
                        viewModel.update { it.copy(targetCountText = next.coerceIn(1, 999).toString()) }
                    },
                )
            }

            // 计划：开始日期与提醒
            EditCard(title = "计划", subtitle = "从哪天开始，什么时候提醒") {
                SettingRow(
                    icon = Icons.Rounded.CalendarMonth,
                    title = "开始日期",
                    subtitle = "$dateText 起生效",
                    onClick = { showDatePicker = true },
                    trailing = {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
                SettingRow(
                    icon = Icons.Rounded.NotificationsNone,
                    title = "打卡提醒",
                    subtitle = if (state.remindEnabled) {
                        "$timeText 提醒 · 点击修改时间"
                    } else {
                        "关闭后不会收到提醒"
                    },
                    onClick = if (state.remindEnabled) ({ showTimePicker = true }) else null,
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (state.remindEnabled) {
                                Text(
                                    text = timeText,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                            }
                            Switch(
                                checked = state.remindEnabled,
                                onCheckedChange = { enabled ->
                                    viewModel.update { it.copy(remindEnabled = enabled) }
                                },
                            )
                        }
                    },
                )
            }

            // 外观：跟随主题 + 低饱和色板 + 图标网格
            EditCard(
                title = "外观",
                subtitle = "同步到首页与习惯列表",
                trailing = {
                    TonalChip(
                        label = "跟随主题",
                        selected = state.color == HabitColors.FOLLOW_THEME,
                        onClick = { viewModel.update { it.copy(color = HabitColors.FOLLOW_THEME) } },
                        leading = {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                        },
                    )
                },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    HabitColors.swatches.forEach { swatch ->
                        val selected = state.color == swatch.argb
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .semantics {
                                    contentDescription = if (selected) "${swatch.name}，已选" else swatch.name
                                }
                                .clickable { viewModel.update { it.copy(color = swatch.argb) } },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .then(
                                        if (selected) {
                                            Modifier.border(
                                                width = 1.5.dp,
                                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                                                shape = CircleShape,
                                            )
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .clip(CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(Color(swatch.argb)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "图标",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LifeBookIcons.habitChoices.chunked(4).forEach { rowChoices ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowChoices.forEach { choice ->
                                val selected = choice.matches(state.icon)
                                val shape = RoundedCornerShape(14.dp)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                        .clip(shape)
                                        .background(
                                            if (selected) {
                                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                            },
                                        )
                                        .then(
                                            if (selected) {
                                                Modifier.border(
                                                    width = 1.dp,
                                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                                    shape = shape,
                                                )
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .clickable {
                                            viewModel.update {
                                                it.copy(icon = if (selected) "" else choice.key)
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = choice.icon,
                                        contentDescription = choice.label,
                                        tint = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 备注
            EditCard(title = "备注", subtitle = "可选 · 写下想坚持的理由") {
                HabitTextField(
                    value = state.note,
                    onValueChange = { value -> viewModel.update { it.copy(note = value) } },
                    placeholder = "比如：每天先读一章教材",
                    singleLine = false,
                    minLines = 3,
                    maxLines = 5,
                )
            }

            if (state.isEditing) {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                ) {
                    Column {
                        ManageRow(
                            icon = Icons.Rounded.Archive,
                            title = "归档习惯",
                            subtitle = "保留打卡记录，可随时恢复",
                            onClick = { showArchiveConfirm = true },
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        )
                        ManageRow(
                            icon = Icons.Rounded.DeleteOutline,
                            title = "删除并清空记录",
                            subtitle = "删除后无法恢复",
                            tint = MaterialTheme.colorScheme.error,
                            onClick = { showDeleteConfirm = true },
                        )
                    }
                }
            }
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
private fun EditCard(
    title: String? = null,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (title != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (subtitle != null) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (trailing != null) {
                        Spacer(modifier = Modifier.size(8.dp))
                        trailing()
                    }
                }
            }
            content()
        }
    }
}

@Composable
private fun HabitTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 5,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    isError: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = {
            Text(
                text = placeholder,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )
        },
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        isError = isError,
        keyboardOptions = keyboardOptions,
        textStyle = MaterialTheme.typography.bodyLarge,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = Color.Transparent,
            disabledBorderColor = Color.Transparent,
            errorBorderColor = MaterialTheme.colorScheme.error,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
            errorContainerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
            cursorColor = MaterialTheme.colorScheme.primary,
        ),
    )
}

@Composable
private fun TargetStepper(
    label: String,
    count: Int,
    onCountChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f))
            .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "每完成一次记一次进度",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        StepButton(
            icon = Icons.Rounded.Remove,
            contentDescription = "减少目标次数",
            enabled = count > 1,
            onClick = { onCountChange(count - 1) },
        )
        Text(
            text = count.toString(),
            modifier = Modifier.widthIn(min = 36.dp),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        StepButton(
            icon = Icons.Rounded.Add,
            contentDescription = "增加目标次数",
            enabled = count < 999,
            onClick = { onCountChange(count + 1) },
        )
    }
}

@Composable
private fun StepButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(
                if (enabled) {
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                } else {
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.3f)
                },
            )
            .clickable(enabled = enabled, onClickLabel = contentDescription, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
            },
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(start = 12.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.size(8.dp))
        trailing()
    }
}

@Composable
private fun ManageRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = tint,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.size(18.dp),
        )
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