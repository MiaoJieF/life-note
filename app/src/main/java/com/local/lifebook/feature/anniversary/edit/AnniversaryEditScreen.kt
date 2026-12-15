package com.local.lifebook.feature.anniversary.edit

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import com.local.lifebook.core.model.AnniversaryDirection
import com.local.lifebook.core.model.RepeatType
import com.local.lifebook.core.time.LunarCalendar
import com.local.lifebook.core.time.dayNameOf
import com.local.lifebook.core.time.monthNameOf
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import com.local.lifebook.core.designsystem.feedback.tapFeedback

/** 纪念日新建/编辑页：日期、农历、重复、提醒、置顶、颜色与图标。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnniversaryEditScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AnniversaryEditViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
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
                text = if (state.isEditing) "编辑纪念日" else "新建纪念日",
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
                placeholder = { Text("例如：结婚纪念日") },
                singleLine = true,
            )

            FormSection(title = "类型") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AnniversaryDirection.entries.forEach { direction ->
                        FilterChip(
                            selected = state.direction == direction,
                            onClick = { viewModel.update { it.copy(direction = direction) } },
                            label = {
                                Text(
                                    when (direction) {
                                        AnniversaryDirection.COUNTDOWN -> "倒数"
                                        AnniversaryDirection.COUNT_UP -> "正数"
                                    },
                                )
                            },
                        )
                    }
                }
            }

            FormSection(title = "日期") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !state.isLunar,
                        onClick = { viewModel.update { it.copy(isLunar = false, isLeapMonth = false) } },
                        label = { Text("公历") },
                    )
                    FilterChip(
                        selected = state.isLunar,
                        onClick = {
                            viewModel.update {
                                it.copy(
                                    isLunar = true,
                                    repeatType = if (it.repeatType == RepeatType.WEEKLY ||
                                        it.repeatType == RepeatType.MONTHLY
                                    ) {
                                        RepeatType.YEARLY
                                    } else {
                                        it.repeatType
                                    },
                                )
                            }
                        },
                        label = { Text("农历") },
                    )
                }

                if (!state.isLunar) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "${state.solarDate.year}年" +
                                "${state.solarDate.monthValue}月${state.solarDate.dayOfMonth}日",
                        )
                    }
                } else {
                    val referenceYear = lunarReferenceYear(state)
                    val leap = LunarCalendar.leapMonth(referenceYear)
                    val monthOptions = remember(referenceYear) {
                        buildList {
                            for (month in 1..12) {
                                add(LunarMonthOption(month, false, monthNameOf(month)))
                                if (month == leap) {
                                    add(LunarMonthOption(month, true, "闰" + monthNameOf(month)))
                                }
                            }
                        }
                    }
                    val selectedMonth = monthOptions.firstOrNull {
                        it.month == state.lunarMonth && it.isLeap == state.isLeapMonth
                    } ?: monthOptions.first()
                    val dayOptions = (1..30).map { it to dayNameOf(it) }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GenericDropdown(
                            selectedText = selectedMonth.label,
                            options = monthOptions,
                            optionText = { it.label },
                            onSelect = { option ->
                                viewModel.update {
                                    it.copy(lunarMonth = option.month, isLeapMonth = option.isLeap)
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                        GenericDropdown(
                            selectedText = dayNameOf(state.lunarDay),
                            options = dayOptions,
                            optionText = { it.second },
                            onSelect = { option ->
                                viewModel.update { it.copy(lunarDay = option.first) }
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    if (state.direction == AnniversaryDirection.COUNT_UP) {
                        OutlinedTextField(
                            value = state.lunarStartYearText,
                            onValueChange = { value ->
                                val digits = value.filter(Char::isDigit).take(4)
                                viewModel.update { it.copy(lunarStartYearText = digits) }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("起始农历年") },
                            supportingText = { Text("正数类型从这一年的农历日期开始计算天数") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        )
                    }

                    val preview = LunarCalendar.lunarToSolar(
                        year = referenceYear,
                        month = state.lunarMonth,
                        day = state.lunarDay,
                        isLeapMonth = state.isLeapMonth,
                    )
                    Text(
                        text = if (preview != null) {
                            "对应公历：${preview.year}年${preview.monthValue}月${preview.dayOfMonth}日"
                        } else if (state.isLeapMonth) {
                            "当前农历年没有闰${monthNameOf(state.lunarMonth)}，保存时会顺延到有闰月的年份"
                        } else {
                            "农历日期无效，请调整月份或日期"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            FormSection(title = "重复") {
                val repeatOptions = if (state.isLunar) {
                    listOf(RepeatType.NONE to "不重复", RepeatType.YEARLY to "每年")
                } else {
                    listOf(
                        RepeatType.NONE to "不重复",
                        RepeatType.WEEKLY to "每周",
                        RepeatType.MONTHLY to "每月",
                        RepeatType.YEARLY to "每年",
                    )
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    repeatOptions.forEach { (type, label) ->
                        FilterChip(
                            selected = state.repeatType == type,
                            onClick = { viewModel.update { it.copy(repeatType = type) } },
                            label = { Text(label) },
                        )
                    }
                }
                if (state.isLunar) {
                    Text(
                        text = "农历事件按农历月日逐年重复",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            FormSection(title = "提醒") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(0, 1, 3, 7).forEach { offset ->
                        val selected = offset in state.remindDays
                        FilterChip(
                            selected = selected,
                            onClick = {
                                viewModel.update {
                                    val days = if (selected) {
                                        it.remindDays - offset
                                    } else {
                                        it.remindDays + offset
                                    }
                                    it.copy(
                                        remindDays = days,
                                        remindTime = if (days.isEmpty()) null else it.remindTime ?: 540,
                                    )
                                }
                            },
                            label = { Text(if (offset == 0) "当天" else "提前${offset}天") },
                        )
                    }
                }
                if (state.remindDays.isNotEmpty()) {
                    OutlinedButton(onClick = { showTimePicker = true }) {
                        val minuteOfDay = state.remindTime ?: 540
                        Text("提醒时间 %02d:%02d".format(minuteOfDay / 60, minuteOfDay % 60))
                    }
                }
            }

            FormSection(title = "外观") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    anniversaryPalette.forEach { colorValue ->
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
                    anniversaryIcons.forEach { icon ->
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "置顶显示",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Switch(
                    checked = state.pinned,
                    onCheckedChange = { checked -> viewModel.update { it.copy(pinned = checked) } },
                )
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
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text("删除纪念日")
                }
            }

            Spacer(modifier = Modifier.size(16.dp))
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.solarDate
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
                            viewModel.update { it.copy(solarDate = date) }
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
        val initial = state.remindTime ?: 540
        val timeState = rememberTimePickerState(
            initialHour = initial / 60,
            initialMinute = initial % 60,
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

    if (showDeleteConfirm) {
        AlertDialog(
            modifier = Modifier.tapFeedback(),
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("删除纪念日") },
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
private fun FormSection(
    title: String,
    content: @Composable () -> Unit,
) {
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
private fun <T> GenericDropdown(
    selectedText: String,
    options: List<T>,
    optionText: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = selectedText, modifier = Modifier.weight(1f))
            Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.tapFeedback(),
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(optionText(option)) },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                )
            }
        }
    }
}

private data class LunarMonthOption(
    val month: Int,
    val isLeap: Boolean,
    val label: String,
)

private fun lunarReferenceYear(state: AnniversaryFormState): Int {
    if (state.direction == AnniversaryDirection.COUNT_UP) {
        state.lunarStartYearText.toIntOrNull()?.takeIf { it in LunarCalendar.MIN_YEAR..LunarCalendar.MAX_YEAR }
            ?.let { return it }
    }
    val today = LocalDate.now()
    return LunarCalendar.solarToLunar(today)?.year ?: today.year
}

private val anniversaryPalette = listOf(
    0xFF2E6F63.toInt(),
    0xFFB4602D.toInt(),
    0xFFC62828.toInt(),
    0xFF1565C0.toInt(),
    0xFF6A1B9A.toInt(),
    0xFF00838F.toInt(),
)

private val anniversaryIcons = listOf("🎂", "💍", "🎉", "✈️", "🏠", "📚", "❤️", "⭐")
