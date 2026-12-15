package com.local.lifebook.feature.reading.book

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.local.lifebook.core.model.BookStatus
import com.local.lifebook.feature.reading.component.BookCover
import com.local.lifebook.feature.reading.component.RatingStars
import com.local.lifebook.feature.reading.component.TagEditor
import com.local.lifebook.feature.reading.domain.label
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import com.local.lifebook.core.designsystem.feedback.tapFeedback

/** 新建/编辑书籍：书名必填，其余字段均可留空。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookEditScreen(
    onBack: () -> Unit,
    onDeleted: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BookEditViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showStartPicker by remember { mutableStateOf(false) }
    var showFinishPicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) viewModel.importCover(uri)
    }

    LaunchedEffect(state.saved) {
        if (state.saved) onBack()
    }
    LaunchedEffect(state.deleted) {
        if (state.deleted) onDeleted()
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
                text = if (state.editing) "编辑书籍" else "新建书籍",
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BookCover(
                    coverPath = state.coverPath,
                    title = state.title.ifBlank { "书" },
                    modifier = Modifier
                        .width(80.dp)
                        .height(108.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(
                        onClick = {
                            coverPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                    ) {
                        Text(if (state.coverPath == null) "从相册选择封面" else "更换封面")
                    }
                    if (state.coverPath != null) {
                        TextButton(onClick = viewModel::removeCover) {
                            Text("移除封面")
                        }
                    }
                }
            }

            OutlinedTextField(
                value = state.title,
                onValueChange = viewModel::setTitle,
                label = { Text("书名（必填）") },
                singleLine = true,
                isError = state.error == "书名不能为空",
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = state.author,
                onValueChange = viewModel::setAuthor,
                label = { Text("作者") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "阅读状态",
                    style = MaterialTheme.typography.titleSmall,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BookStatus.entries.forEach { status ->
                        FilterChip(
                            selected = state.status == status,
                            onClick = { viewModel.setStatus(status) },
                            label = { Text(status.label()) },
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "评分",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                RatingStars(
                    rating = state.rating,
                    editable = true,
                    starSize = 26,
                    onRatingChange = viewModel::setRating,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { showStartPicker = true },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(state.startDate?.let { "开始 ${epochDayText(it)}" } ?: "选择开始日期")
                }
                OutlinedButton(
                    onClick = { showFinishPicker = true },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(state.finishDate?.let { "读完 ${epochDayText(it)}" } ?: "选择读完日期")
                }
            }
            if (state.startDate != null || state.finishDate != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.startDate != null) {
                        TextButton(onClick = { viewModel.setStartDate(null) }) {
                            Text("清除开始日期")
                        }
                    }
                    if (state.finishDate != null) {
                        TextButton(onClick = { viewModel.setFinishDate(null) }) {
                            Text("清除读完日期")
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "标签",
                    style = MaterialTheme.typography.titleSmall,
                )
                TagEditor(
                    tags = state.tags,
                    onAdd = viewModel::addTag,
                    onRemove = viewModel::removeTag,
                )
            }

            OutlinedTextField(
                value = state.summary,
                onValueChange = viewModel::setSummary,
                label = { Text("简介") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth(),
            )

            if (state.error != null && state.error != "书名不能为空") {
                Text(
                    text = state.error.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            if (state.editing) {
                HorizontalDivider()
                OutlinedButton(
                    onClick = { showDeleteConfirm = true },
                    enabled = !state.deleting,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text(if (state.deleting) "删除中…" else "删除书籍")
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            modifier = Modifier.tapFeedback(),
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("删除《${state.title.trim()}》？") },
            text = {
                Text("将同时删除 ${state.excerptCount} 条摘录，删除后无法恢复。")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.delete()
                    },
                ) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("取消") }
            },
        )
    }

    if (showStartPicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.startDate?.let { epochDayToMillis(it) },
        )
        DatePickerDialog(
            modifier = Modifier.tapFeedback(),
            onDismissRequest = { showStartPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            viewModel.setStartDate(millisToEpochDay(millis))
                        }
                        showStartPicker = false
                    },
                ) {
                    Text("确定")
                }
            },
            dismissButton = {
                TextButton(onClick = { showStartPicker = false }) { Text("取消") }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showFinishPicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.finishDate?.let { epochDayToMillis(it) },
        )
        DatePickerDialog(
            modifier = Modifier.tapFeedback(),
            onDismissRequest = { showFinishPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            viewModel.setFinishDate(millisToEpochDay(millis))
                        }
                        showFinishPicker = false
                    },
                ) {
                    Text("确定")
                }
            },
            dismissButton = {
                TextButton(onClick = { showFinishPicker = false }) { Text("取消") }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

private val dateTextFormatter = DateTimeFormatter.ofPattern("yyyy.M.d")

private fun epochDayText(epochDay: Long): String =
    LocalDate.ofEpochDay(epochDay).format(dateTextFormatter)

/** Material3 日期选择器使用 UTC 零点毫秒 */
private fun epochDayToMillis(epochDay: Long): Long =
    LocalDate.ofEpochDay(epochDay).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()

private fun millisToEpochDay(millis: Long): Long =
    Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
