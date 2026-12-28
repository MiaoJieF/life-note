package com.local.lifebook.feature.reading.book

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.local.lifebook.core.designsystem.component.SecondaryTopBar
import com.local.lifebook.core.designsystem.feedback.tapFeedback
import com.local.lifebook.core.designsystem.theme.GlassCard
import com.local.lifebook.core.designsystem.theme.LifeBookRadius
import com.local.lifebook.feature.reading.SourceManageViewModel
import com.local.lifebook.feature.reading.component.SourceBadge
import com.local.lifebook.feature.reading.domain.ReadingBookItem

/** 来源管理：改名、合并来源、删除来源（可选择保留摘录归入未分类或一并删除）。 */
@Composable
fun SourceManageScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SourceManageViewModel = hiltViewModel(),
) {
    val sources by viewModel.sources.collectAsStateWithLifecycle()
    var renaming by remember { mutableStateOf<ReadingBookItem?>(null) }
    var merging by remember { mutableStateOf<ReadingBookItem?>(null) }
    var deleting by remember { mutableStateOf<ReadingBookItem?>(null) }
    var menuSourceId by remember { mutableStateOf<Long?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        SecondaryTopBar(
            title = "来源管理",
            onBack = onBack,
            statusText = if (sources.isEmpty()) null else "${sources.size} 个",
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (sources.isEmpty()) {
                item {
                    Text(
                        text = "还没有来源。记摘录时输入书名，会自动建立一个来源。",
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 24.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                item {
                    Text(
                        text = "点右侧「⋯」可改名、合并或删除来源",
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(sources, key = { it.book.id }) { source ->
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                RoundedCornerShape(LifeBookRadius.Card),
                            ),
                        shape = RoundedCornerShape(LifeBookRadius.Card),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SourceBadge(title = source.book.title, size = 40.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = source.book.title.ifBlank { "未分类" },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${source.excerptCount} 条摘录" +
                                        source.book.author.trim().let { if (it.isEmpty()) "" else " · $it" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Box {
                                IconButton(onClick = { menuSourceId = source.book.id }) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreHoriz,
                                        contentDescription = "管理来源",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(21.dp),
                                    )
                                }
                                DropdownMenu(
                                    expanded = menuSourceId == source.book.id,
                                    onDismissRequest = { menuSourceId = null },
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.tapFeedback(),
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("重命名") },
                                        onClick = {
                                            menuSourceId = null
                                            renaming = source
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("合并到其他来源") },
                                        onClick = {
                                            menuSourceId = null
                                            merging = source
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text("删除来源", color = MaterialTheme.colorScheme.error)
                                        },
                                        onClick = {
                                            menuSourceId = null
                                            deleting = source
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    renaming?.let { target ->
        var value by remember(target.book.id) { mutableStateOf(target.book.title) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("修改来源名称") },
            text = {
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text("书名 / 来源") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.rename(target.book, value)
                        renaming = null
                    },
                    enabled = value.trim().isNotEmpty(),
                ) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { renaming = null }) { Text("取消") }
            },
        )
    }

    merging?.let { source ->
        val targets = sources.filter { it.book.id != source.book.id }
        var selectedId by remember(source.book.id) { mutableStateOf<Long?>(null) }
        AlertDialog(
            onDismissRequest = { merging = null },
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.tapFeedback(),
            title = {
                Text(
                    text = "合并「${source.book.title.ifBlank { "未分类" }}」",
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 340.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (targets.isEmpty()) {
                        Text(
                            text = "没有其他来源可合并。可以先把其他来源建出来，再回来合并。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            text = "选择合并目标，${source.excerptCount} 条摘录将转移过去，原来源会被删除。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                        targets.forEach { target ->
                            val selected = selectedId == target.book.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedId = target.book.id }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = { selectedId = target.book.id },
                                )
                                SourceBadge(title = target.book.title, size = 28.dp)
                                Spacer(modifier = Modifier.width(9.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = target.book.title.ifBlank { "未分类" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${target.excerptCount} 条摘录",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val target = targets.firstOrNull { it.book.id == selectedId }
                        if (target != null) viewModel.mergeInto(source.book, target.book)
                        merging = null
                    },
                    enabled = selectedId != null,
                ) { Text("合并") }
            },
            dismissButton = {
                TextButton(onClick = { merging = null }) { Text("取消") }
            },
        )
    }

    deleting?.let { target ->
        val isUncategorized = target.book.title.trim() == "未分类"
        val canKeep = target.excerptCount > 0 && !isUncategorized
        AlertDialog(
            onDismissRequest = { deleting = null },
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.tapFeedback(),
            title = { Text("删除来源「${target.book.title.ifBlank { "未分类" }}」？") },
            text = {
                Text(
                    when {
                        target.excerptCount == 0 -> "该来源下没有摘录，删除后不可恢复。"
                        isUncategorized -> "这是「未分类」来源，删除时会同时移除其下 ${target.excerptCount} 条摘录，且无法恢复。"
                        else -> "该来源下有 ${target.excerptCount} 条摘录。可以只删除来源，把摘录归入「未分类」；也可以连同摘录一起删除。"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    if (canKeep) {
                        TextButton(
                            onClick = {
                                viewModel.deleteKeepingExcerpts(target.book)
                                deleting = null
                            },
                        ) { Text("保留摘录，归入未分类") }
                    }
                    TextButton(
                        onClick = {
                            viewModel.delete(target.book)
                            deleting = null
                        },
                    ) {
                        Text(
                            text = if (target.excerptCount > 0) {
                                "同时删除 ${target.excerptCount} 条摘录"
                            } else {
                                "删除来源"
                            },
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text("取消") }
            },
        )
    }
}