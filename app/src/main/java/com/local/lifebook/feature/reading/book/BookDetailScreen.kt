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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.local.lifebook.core.database.entity.ExcerptEntity
import com.local.lifebook.core.designsystem.component.LifeCircleIconButton
import com.local.lifebook.core.designsystem.component.SecondaryTopBar
import com.local.lifebook.core.designsystem.component.TonalChip
import com.local.lifebook.feature.reading.component.ExcerptFeedCard
import com.local.lifebook.feature.reading.component.SourceBadge
import com.local.lifebook.feature.reading.domain.ExcerptSharing
import kotlinx.coroutines.launch

/** 来源详情：按来源展示摘录、搜索、星标筛选与 Markdown 导出。 */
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
    var pendingDelete by remember { mutableStateOf<ExcerptEntity?>(null) }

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
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddExcerpt,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = CircleShape,
            ) {
                Icon(Icons.Filled.Add, contentDescription = "添加摘录")
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            SecondaryTopBar(
                title = "来源详情",
                onBack = onBack,
                statusText = "${excerptCount} 条",
                actionText = "编辑",
                onAction = onEditBook,
            ) {
                LifeCircleIconButton(
                    icon = Icons.Filled.IosShare,
                    contentDescription = "导出 Markdown",
                    onClick = { exportLauncher.launch(exportFileName(current.title)) },
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SourceBadge(title = current.title, size = 46.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = current.title.ifBlank { "未分类" },
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = FontFamily.Serif,
                                    fontSize = 21.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = listOf(
                                    current.author.trim(),
                                    "共 $excerptCount 条摘录",
                                ).filter { it.isNotEmpty() }.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = viewModel::setQuery,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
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
                            TonalChip(
                                label = "收藏",
                                selected = onlyFavorites,
                                onClick = { viewModel.setFavoritesOnly(!onlyFavorites) },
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
                                .padding(vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = if (query.isBlank() && !onlyFavorites) {
                                    "还没有摘录"
                                } else {
                                    "没有符合条件的摘录"
                                },
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = if (query.isBlank() && !onlyFavorites) {
                                    "点右下角 +，记下第一条"
                                } else {
                                    "换个关键词，或清空筛选"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                items(excerpts, key = { it.id }) { excerpt ->
                    ExcerptFeedCard(
                        excerpt = excerpt,
                        bookTitle = current.title.ifBlank { "未分类" },
                        onClick = { onEditExcerpt(excerpt.id) },
                        onToggleFavorite = { viewModel.toggleFavorite(excerpt) },
                        onShare = {
                            ExcerptSharing.shareText(
                                context,
                                ExcerptSharing.buildShareText(
                                    excerpt,
                                    current.title.ifBlank { "未分类" },
                                ),
                            )
                        },
                        onDelete = { pendingDelete = excerpt },
                    )
                }
            }
        }
    }

    pendingDelete?.let { excerpt ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("删除这条摘录？") },
            text = {
                Text(
                    text = "“${excerpt.content.take(36)}${if (excerpt.content.length > 36) "…" else ""}”\n\n删除后无法恢复。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteExcerpt(excerpt)
                        pendingDelete = null
                    },
                ) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("取消") }
            },
        )
    }
}

private fun exportFileName(title: String): String {
    val safe = title
        .replace(Regex("[\\\\/:*?\"<>|\\n\\r]"), "_")
        .trim()
        .ifBlank { "读书笔记" }
    return "$safe.md"
}