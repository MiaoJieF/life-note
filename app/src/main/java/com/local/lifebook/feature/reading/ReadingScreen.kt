package com.local.lifebook.feature.reading

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.local.lifebook.core.designsystem.component.LifeCircleIconButton
import com.local.lifebook.core.designsystem.component.SegmentedTabs
import com.local.lifebook.core.designsystem.component.TonalChip
import com.local.lifebook.core.designsystem.theme.GlassCard
import com.local.lifebook.core.designsystem.theme.LifeBookRadius
import com.local.lifebook.core.designsystem.theme.LifeBookSpacing
import com.local.lifebook.core.designsystem.theme.LocalLifeBookTokens
import com.local.lifebook.feature.reading.component.ExcerptFeedCard
import com.local.lifebook.feature.reading.component.SourceBadge
import com.local.lifebook.feature.reading.component.excerptRelativeTime
import com.local.lifebook.feature.reading.domain.ExcerptSharing
import com.local.lifebook.feature.reading.domain.ReadingBookItem

/**
 * 摘录首页：只做「收集精彩片段」，不再做阅读器/书架。
 * 顶部可切换「按时间 / 按书籍」双视图，选择会持久化。
 */
@Composable
fun ReadingScreen(
    onOpenBook: (Long) -> Unit,
    onAddExcerpt: () -> Unit,
    onEditExcerpt: (Long) -> Unit,
    onOpenSearch: () -> Unit,
    onManageSources: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReadingViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pendingDelete by remember { mutableStateOf<ExcerptFeedItem?>(null) }
    if (state.loading) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicatorCompat()
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = LifeBookSpacing.Screen,
            end = LifeBookSpacing.Screen,
            top = 8.dp,
            bottom = 112.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "摘录",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 30.sp,
                            lineHeight = 38.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "把喜欢的段落留在这里",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LifeCircleIconButton(
                    icon = Icons.Filled.Search,
                    contentDescription = "搜索摘录",
                    onClick = onOpenSearch,
                )
                Spacer(modifier = Modifier.width(8.dp))
                LifeCircleIconButton(
                    icon = Icons.AutoMirrored.Filled.MenuBook,
                    contentDescription = "来源管理",
                    onClick = onManageSources,
                )
            }
        }

        item {
            SegmentedTabs(
                options = listOf("按时间", "按书籍"),
                selectedIndex = if (state.view.byBook) 1 else 0,
                onSelect = { viewModel.setByBook(it == 1) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp),
            )
        }

        if (state.view.byBook) {
            if (state.sources.isEmpty()) {
                item { EmptyExcerptState(onAddExcerpt) }
            } else {
                item {
                    Text(
                        text = "共 ${state.totalCount} 条摘录 · ${state.sourceTotalCount} 个来源",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )
                }
                items(state.sources, key = { it.book.id }) { source ->
                    SourceRow(source = source, onClick = { onOpenBook(source.book.id) })
                }
            }
        } else {
            if (state.totalCount == 0) {
                item { EmptyExcerptState(onAddExcerpt) }
            } else {
                state.featured?.let { featured ->
                    item {
                        FeaturedQuoteCard(
                            quote = featured.excerpt.content,
                            note = featured.excerpt.note,
                            bookTitle = featured.bookTitle,
                            createdAt = featured.excerpt.createdAt,
                            onRefresh = viewModel::rotateFeatured,
                            onClick = { onEditExcerpt(featured.excerpt.id) },
                        )
                    }
                }
                item {
                    ExcerptFilterRow(
                        filter = state.view.filter,
                        sort = state.view.sort,
                        totalCount = state.totalCount,
                        favoriteCount = state.favoriteCount,
                        notedCount = state.notedCount,
                        onFilter = viewModel::setFilter,
                        onToggleSort = viewModel::toggleSort,
                    )
                }
                if (state.items.isEmpty()) {
                    item {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(LifeBookRadius.Card),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "没有符合条件的摘录",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                TextButton(onClick = { viewModel.setFilter(ExcerptFilter.ALL) }) {
                                    Text("查看全部")
                                }
                            }
                        }
                    }
                } else {
                    items(state.items, key = { it.excerpt.id }) { item ->
                        ExcerptFeedCard(
                            excerpt = item.excerpt,
                            bookTitle = item.bookTitle,
                            onClick = { onEditExcerpt(item.excerpt.id) },
                            onToggleFavorite = { viewModel.toggleFavorite(item.excerpt) },
                            onShare = {
                                ExcerptSharing.shareText(
                                    context,
                                    ExcerptSharing.buildShareText(item.excerpt, item.bookTitle),
                                )
                            },
                            onDelete = { pendingDelete = item },
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("删除这条摘录？") },
            text = {
                Text(
                    text = "“${item.excerpt.content.take(36)}${if (item.excerpt.content.length > 36) "…" else ""}”\n\n删除后无法恢复。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteExcerpt(item.excerpt)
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

@Composable
private fun FeaturedQuoteCard(
    quote: String,
    note: String,
    bookTitle: String,
    createdAt: Long,
    onRefresh: () -> Unit,
    onClick: () -> Unit,
) {
    val tokens = LocalLifeBookTokens.current
    val ink = tokens.heroSurface
    val onInk = tokens.onHeroSurface
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(ink)
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "✦ 重温一句",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 11.5.sp,
                        letterSpacing = 1.sp,
                    ),
                    color = onInk.copy(alpha = 0.72f),
                )
                IconButton(onClick = onRefresh) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "换一句",
                        tint = onInk.copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Text(
                text = "“$quote”",
                modifier = Modifier.padding(end = 8.dp),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = FontFamily.Serif,
                    fontSize = 17.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = onInk,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
            if (note.isNotBlank()) {
                Text(
                    text = note,
                    modifier = Modifier.padding(end = 8.dp),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 18.sp),
                    color = onInk.copy(alpha = 0.68f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = "—— 《$bookTitle》 · ${excerptRelativeTime(createdAt)}",
                modifier = Modifier.padding(end = 8.dp),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = onInk.copy(alpha = 0.62f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ExcerptFilterRow(
    filter: ExcerptFilter,
    sort: ExcerptSort,
    totalCount: Int,
    favoriteCount: Int,
    notedCount: Int,
    onFilter: (ExcerptFilter) -> Unit,
    onToggleSort: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TonalChip(
                label = "全部 $totalCount",
                selected = filter == ExcerptFilter.ALL,
                onClick = { onFilter(ExcerptFilter.ALL) },
            )
            TonalChip(
                label = "收藏 $favoriteCount",
                selected = filter == ExcerptFilter.FAVORITE,
                onClick = { onFilter(ExcerptFilter.FAVORITE) },
            )
            TonalChip(
                label = "有笔记 $notedCount",
                selected = filter == ExcerptFilter.NOTED,
                onClick = { onFilter(ExcerptFilter.NOTED) },
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "${sort.label} ⇅",
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onToggleSort)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp),
            color = MaterialTheme.colorScheme.secondary,
        )
    }
}

@Composable
private fun SourceRow(
    source: ReadingBookItem,
    onClick: () -> Unit,
) {
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(LifeBookRadius.Card),
            ),
        shape = RoundedCornerShape(LifeBookRadius.Card),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SourceBadge(title = source.book.title, size = 44.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = source.book.title.ifBlank { "未分类" },
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = FontFamily.Serif,
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = listOf(
                        "${source.excerptCount} 条摘录",
                        source.book.author.trim().takeIf { it.isNotEmpty() } ?: "",
                    ).filter { it.isNotEmpty() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun EmptyExcerptState(onAdd: () -> Unit) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(LifeBookRadius.Card),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 34.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "“",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontFamily = FontFamily.Serif,
                        fontSize = 36.sp,
                        lineHeight = 44.sp,
                    ),
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            Text(
                text = "还没有摘录",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "看到喜欢的句子，点右下角「＋」留下来。\n来源会在保存时自动建立。",
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable(onClick = onAdd)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "记第一条摘录",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            }
        }
    }
}

@Composable
private fun CircularProgressIndicatorCompat() {
    androidx.compose.material3.CircularProgressIndicator()
}