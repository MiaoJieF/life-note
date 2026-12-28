package com.local.lifebook.feature.reading.excerpt

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.local.lifebook.core.designsystem.component.SecondaryTopBar
import com.local.lifebook.core.designsystem.component.TonalChip
import com.local.lifebook.feature.reading.component.TagEditor
import com.local.lifebook.feature.reading.domain.ExcerptTextSanitizer

/** 记摘录 / 编辑摘录：原文必填，来源可内联选书或直接输入书名新建。 */
@Composable
fun ExcerptEditScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ExcerptEditViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.saved) {
        if (state.saved) onBack()
    }

    if (state.loading) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val fieldShape = RoundedCornerShape(16.dp)
    val contentError = state.error == "原文不能为空" || state.error?.contains("超过") == true

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        SecondaryTopBar(
            title = if (state.editing) "编辑摘录" else "记摘录",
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

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            OutlinedTextField(
                value = state.content,
                onValueChange = viewModel::setContent,
                label = { Text("原文（必填）") },
                placeholder = { Text("粘贴或输入让你停留的那段话") },
                shape = fieldShape,
                minLines = 7,
                maxLines = 12,
                isError = contentError,
                supportingText = {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = state.error ?: "保存时只去掉首尾空行与行尾空格",
                            modifier = Modifier.weight(1f),
                            color = if (state.error != null) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        Text(
                            text = "${state.content.length} / ${ExcerptTextSanitizer.MAX_LENGTH}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "来源",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    state.books.forEach { book ->
                        TonalChip(
                            label = book.title.ifBlank { "未分类" },
                            selected = !state.newSourceMode && state.selectedBookId == book.id,
                            onClick = { viewModel.selectBook(book.id) },
                        )
                    }
                    TonalChip(
                        label = "＋ 新来源",
                        selected = state.newSourceMode,
                        onClick = viewModel::useNewSource,
                    )
                }
                if (state.newSourceMode) {
                    OutlinedTextField(
                        value = state.newSourceTitle,
                        onValueChange = viewModel::setNewSourceTitle,
                        label = { Text("书名 / 来源") },
                        placeholder = { Text("输入书名；留空归入「未分类」") },
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = state.page,
                    onValueChange = viewModel::setPage,
                    label = { Text("页码 / 位置") },
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = state.chapter,
                    onValueChange = viewModel::setChapter,
                    label = { Text("章节") },
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }

            OutlinedTextField(
                value = state.note,
                onValueChange = viewModel::setNote,
                label = { Text("我的笔记（选填）") },
                placeholder = { Text("写下这段话带给你的想法、疑问或联想") },
                shape = fieldShape,
                minLines = 3,
                maxLines = 8,
                supportingText = {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = "${state.note.length} 字",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "标签",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                TagEditor(
                    tags = state.tags,
                    onAdd = viewModel::addTag,
                    onRemove = viewModel::removeTag,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "收藏",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "收藏的摘录可在摘录页「收藏」里单独筛选",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = state.isFavorite, onCheckedChange = viewModel::setFavorite)
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}