package com.local.lifebook.feature.reading.book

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.local.lifebook.core.database.entity.BookEntity
import com.local.lifebook.core.database.entity.ExcerptEntity
import com.local.lifebook.core.designsystem.theme.GlassCard
import com.local.lifebook.feature.reading.component.BookCover
import com.local.lifebook.feature.reading.component.ExcerptCard
import com.local.lifebook.feature.reading.component.ExcerptDetailDialog
import com.local.lifebook.feature.reading.component.RatingStars
import com.local.lifebook.feature.reading.domain.label
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

/** 书籍详情：信息卡、摘录搜索、摘录流与 Markdown 导出。 */
@Composable
fun BookDetailScreen(
    onBack: () -> Unit,
    onEditBook: () -> Unit,
    onAddExcerpt: () -> Unit,
    onEditExcerpt: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BookDetailViewModel = hiltViewModel(),
) {
    val book by viewModel.book.collectAsStateWithLifecycle()
    val excerpts by viewModel.excerpts.collectAsStateWithLifecycle()
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()
    val onlyFavorites by viewModel.onlyFavorites.collectAsStateWithLifecycle()
    val excerptCount by viewModel.excerptCount.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var detailExcerpt by remember { mutableStateOf<ExcerptEntity?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val markdown = viewModel.buildMarkdown()
            val written = markdown != null && runCatching {
                context.contentResolver.openOutputStream(uri)?.use { output ->
                    output.write(markdown.toByteArray())
                }
            }.getOrNull() != null
            snackbarHostState.showSnackbar(if (written) "已导出 Markdown" else "导出失败，请重试")
        }
    }

    val current = book
    if (current == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddExcerpt) {
                Icon(Icons.Filled.Add, contentDescription = "添加摘录")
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
                    text = "书籍详情",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                )
                TextButton(onClick = onEditBook) { Text("编辑") }
                TextButton(onClick = { exportLauncher.launch(exportFileName(current.title)) }) {
                    Text("导出")
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { BookInfoCard(book = current, excerptCount = excerptCount) }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = viewModel::setQuery,
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("搜索原文或笔记") },
                            leadingIcon = {
                                Icon(Icons.Filled.Search, contentDescription = null)
                            },
                            trailingIcon = {
                                if (query.isNotEmpty()) {
                                    TextButton(onClick = { viewModel.setQuery("") }) {
                                        Text("清空")
                                    }
                                }
                            },
                            singleLine = true,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FilterChip(
                                selected = onlyFavorites,
                                onClick = { viewModel.setFavoritesOnly(!onlyFavorites) },
                                label = { Text("只看星标") },
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            Text(
                                text = "${excerpts.size} 条",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                if (excerpts.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = if (query.isBlank()) "还没有摘录" else "没有找到包含「${query.trim()}」的摘录",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = if (query.isBlank()) {
                                    "点右下角 +，粘贴一段原文并写下你的笔记"
                                } else {
                                    "换个关键词，或者清空搜索"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                items(excerpts, key = { it.id }) { excerpt ->
                    ExcerptCard(
                        excerpt = excerpt,
                        query = query,
                        onToggleFavorite = { viewModel.toggleFavorite(excerpt) },
                        onEdit = { onEditExcerpt(excerpt.id) },
                        onOpen = { detailExcerpt = excerpt },
                    )
                }
            }
        }
    }

    detailExcerpt?.let { excerpt ->
        ExcerptDetailDialog(
            excerpt = excerpt,
            query = query,
            onDismiss = { detailExcerpt = null },
        )
    }
}

@Composable
private fun BookInfoCard(book: BookEntity, excerptCount: Int) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            BookCover(
                coverPath = book.coverPath,
                title = book.title,
                modifier = Modifier
                    .width(76.dp)
                    .height(104.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (book.author.isNotBlank()) {
                    Text(
                        text = book.author,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = book.status.label(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (book.rating > 0) {
                        RatingStars(rating = book.rating, starSize = 14)
                    }
                }
                Text(
                    text = "$excerptCount 条摘录",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                datesText(book)?.let { dates ->
                    Text(
                        text = dates,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (book.summary.isNotBlank()) {
                    Text(
                        text = book.summary,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private fun datesText(book: BookEntity): String? {
    val parts = buildList {
        book.startDate?.let { add("开始 ${epochDayText(it)}") }
        book.finishDate?.let { add("读完 ${epochDayText(it)}") }
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

private fun epochDayText(epochDay: Long): String =
    LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofPattern("yyyy.M.d"))

private fun exportFileName(title: String): String {
    val safe = title
        .replace(Regex("[\\\\/:*?\"<>|\\n\\r]"), "_")
        .trim()
        .ifBlank { "读书笔记" }
    return "$safe.md"
}
