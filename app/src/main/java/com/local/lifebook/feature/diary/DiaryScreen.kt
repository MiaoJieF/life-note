package com.local.lifebook.feature.diary

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.local.lifebook.core.database.entity.DiaryEntity
import com.local.lifebook.core.designsystem.component.MonthCalendar
import com.local.lifebook.core.designsystem.theme.GlassCard
import com.local.lifebook.core.time.dayTitleText
import com.local.lifebook.core.time.titleText
import com.local.lifebook.feature.diary.component.DiaryThumbSize
import com.local.lifebook.feature.diary.component.LocalImageThumb
import com.local.lifebook.feature.diary.domain.DiaryExporter
import com.local.lifebook.feature.diary.domain.DiaryMeta
import kotlinx.coroutines.launch
import com.local.lifebook.core.designsystem.feedback.tapFeedback

/** 日记：日历选日期、一天多篇、全文搜索与按月导出。 */
@Composable
fun DiaryScreen(
    onBack: () -> Unit,
    onAdd: (Long) -> Unit,
    onEdit: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DiaryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var pendingDelete by remember { mutableStateOf<DiaryEntity?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val markdown = DiaryExporter.buildMonthly(state.month, state.monthEntries)
        scope.launch {
            val written = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { output ->
                    output.write(markdown.toByteArray())
                }
            }.getOrNull() != null
            snackbar.showSnackbar(if (written) "已导出本月日记" else "导出失败，请重试")
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            FloatingActionButton(onClick = { onAdd(state.selectedDate.toEpochDay()) }) {
                Icon(Icons.Filled.Add, contentDescription = "写日记")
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
                    text = "日记",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                )
                TextButton(
                    onClick = {
                        if (state.monthEntries.isEmpty()) {
                            scope.launch { snackbar.showSnackbar("本月还没有日记") }
                        } else {
                            exportLauncher.launch(DiaryExporter.fileName(state.month))
                        }
                    },
                ) { Text("导出本月") }
            }

            if (state.loading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::setQuery,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                placeholder = { Text("搜索标题或正文") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.query.isNotEmpty()) {
                        TextButton(onClick = { viewModel.setQuery("") }) { Text("清空") }
                    }
                },
                singleLine = true,
            )

            if (state.query.isBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = viewModel::previousMonth) { Text("‹") }
                    Text(
                        text = state.month.titleText(),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    TextButton(onClick = viewModel::goToday) { Text("今天") }
                    TextButton(onClick = viewModel::nextMonth) { Text("›") }
                }

                MonthCalendar(
                    month = state.month,
                    selectedDate = state.selectedDate,
                    markedDates = state.markedDates,
                    onSelectDate = viewModel::selectDate,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            }

            if (state.query.isNotBlank()) {
                SectionTitle(
                    title = "搜索结果",
                    count = state.searchResults.size,
                )
                if (state.searchResults.isEmpty()) {
                    EmptyHint("没有找到包含「${state.query.trim()}」的日记")
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(state.searchResults, key = { it.id }) { diary ->
                            DiaryCard(
                                diary = diary,
                                subtitle = DiaryMeta.dateText(diary.date),
                                onClick = { onEdit(diary.id) },
                                onDelete = { pendingDelete = diary },
                            )
                        }
                    }
                }
            } else {
                SectionTitle(
                    title = state.selectedDate.dayTitleText(),
                    count = state.dayEntries.size,
                )
                if (state.dayEntries.isEmpty()) {
                    EmptyHint("这一天还没有日记，点右下角写一篇")
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(state.dayEntries, key = { it.id }) { diary ->
                            DiaryCard(
                                diary = diary,
                                subtitle = DiaryMeta.summary(diary),
                                onClick = { onEdit(diary.id) },
                                onDelete = { pendingDelete = diary },
                            )
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { diary ->
        AlertDialog(
            modifier = Modifier.tapFeedback(),
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除日记") },
            text = { Text("确定删除「${diary.title.ifBlank { "无标题日记" }}」吗？图片也会一并删除。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.delete(diary)
                        pendingDelete = null
                    },
                ) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun SectionTitle(title: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall,
        )
        Text(
            text = "$count 篇",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun EmptyHint(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DiaryCard(
    diary: DiaryEntity,
    subtitle: String,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    GlassCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            diary.imagePaths.firstOrNull()?.let { path ->
                LocalImageThumb(
                    path = path,
                    contentDescription = "日记图片",
                    modifier = Modifier
                        .size(DiaryThumbSize)
                        .padding(end = 4.dp),
                )
                Spacer(modifier = Modifier.size(8.dp))
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = diary.title.ifBlank { "无标题日记" },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (diary.content.isNotBlank()) {
                    Text(
                        text = diary.content,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (diary.imagePaths.isNotEmpty()) {
                    Text(
                        text = "${diary.imagePaths.size} 张图片",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = "删除日记",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
