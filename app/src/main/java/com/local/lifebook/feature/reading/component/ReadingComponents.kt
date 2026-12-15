package com.local.lifebook.feature.reading.component

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.lifebook.core.database.entity.ExcerptEntity
import com.local.lifebook.core.designsystem.theme.GlassCard
import com.local.lifebook.feature.reading.domain.HighlightRanges
import com.local.lifebook.feature.reading.domain.toShareText
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.local.lifebook.core.designsystem.feedback.tapFeedback

private val coverPalette = listOf(
    Color(0xFF7C8FA6),
    Color(0xFF9A7B7B),
    Color(0xFF7F9A82),
    Color(0xFF8C7FA6),
    Color(0xFFA68F6B),
    Color(0xFF6B8F9A),
)

private val excerptTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

/** 本地封面：优先读取压缩后的封面文件，缺失时用书名色块占位。 */
@Composable
fun BookCover(
    coverPath: String?,
    title: String,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 10.dp,
) {
    val bitmap = rememberCoverBitmap(coverPath)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(coverColor(title)),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            androidx.compose.foundation.Image(
                bitmap = bitmap,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            CoverPlaceholder(title = title, cornerRadius = cornerRadius)
        }
    }
}

/**
 * 默认封面：竖向渐变 + 左侧书脊 + 书名全文。
 * 字号、留白与书脊宽度随封面尺寸缩放，保证网格大图和列表小缩略图都可读。
 */
@Composable
private fun CoverPlaceholder(title: String, cornerRadius: Dp) {
    val paletteColor = coverColor(title)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(lerp(paletteColor, Color.White, 0.14f), paletteColor),
                ),
            )
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.14f),
                shape = RoundedCornerShape(cornerRadius),
            ),
    ) {
        val coverWidth = maxWidth
        val compact = coverWidth < 80.dp
        val spineWidth = (coverWidth * 0.05f).coerceIn(3.dp, 6.dp)
        val charSize = (coverWidth.value * 0.34f).coerceIn(18f, 42f).sp
        val horizontalPadding = if (compact) 6.dp else 12.dp

        // 书脊：深色窄条 + 一条细高光，给纯色占位一点装帧感
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(spineWidth)
                .background(lerp(paletteColor, Color.Black, 0.24f)),
        )
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .padding(start = spineWidth)
                .width(1.dp)
                .background(Color.White.copy(alpha = 0.16f)),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = spineWidth + horizontalPadding,
                    end = horizontalPadding,
                    top = if (compact) 6.dp else 12.dp,
                    bottom = if (compact) 6.dp else 12.dp,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = title.firstOrNull()?.toString() ?: "书",
                style = TextStyle(
                    fontSize = charSize,
                    lineHeight = charSize * 1.1f,
                    fontWeight = FontWeight.Medium,
                ),
                color = Color.White.copy(alpha = 0.95f),
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.height(if (compact) 8.dp else 12.dp))
            Box(
                modifier = Modifier
                    .width((coverWidth * 0.16f).coerceIn(14.dp, 32.dp))
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.38f)),
            )
        }
    }
}

@Composable
private fun rememberCoverBitmap(path: String?): ImageBitmap? {
    var bitmap by remember(path) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(path) {
        bitmap = if (path.isNullOrBlank() || !File(path).exists()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(path, bounds)
                    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
                    var sample = 1
                    while (bounds.outWidth / (sample * 2) >= 512 && bounds.outHeight / (sample * 2) >= 512) {
                        sample *= 2
                    }
                    val options = BitmapFactory.Options().apply { inSampleSize = sample }
                    BitmapFactory.decodeFile(path, options)?.asImageBitmap()
                }.getOrNull()
            }
        }
    }
    return bitmap
}

private fun coverColor(title: String): Color =
    coverPalette[(title.hashCode() and Int.MAX_VALUE) % coverPalette.size]

/** 只读或可点的星级 */
@Composable
fun RatingStars(
    rating: Int,
    modifier: Modifier = Modifier,
    editable: Boolean = false,
    starSize: Int = 22,
    onRatingChange: (Int) -> Unit = {},
) {
    Row(modifier = modifier) {
        (1..5).forEach { star ->
            val active = star <= rating
            Text(
                text = if (active) "★" else "☆",
                fontSize = starSize.sp,
                color = if (active) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = if (editable) {
                    Modifier
                        .clickable { onRatingChange(if (star == rating) 0 else star) }
                        .padding(horizontal = 3.dp)
                } else {
                    Modifier.padding(horizontal = 1.dp)
                },
            )
        }
    }
}

/** 关键词高亮文本，query 为空时等价于普通 Text */
@Composable
fun HighlightedText(
    text: String,
    query: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
) {
    val highlightColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
    val annotated = remember(text, query, highlightColor) {
        buildAnnotatedString {
            append(text)
            HighlightRanges.find(text, query).forEach { range ->
                addStyle(SpanStyle(background = highlightColor), range.first, range.last + 1)
            }
        }
    }
    Text(text = annotated, style = style, modifier = modifier)
}

/** 标签编辑器：现场新建、点标签删除 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagEditor(
    tags: List<String>,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var input by remember { mutableStateOf("") }

    fun submit() {
        if (input.isNotBlank()) {
            onAdd(input)
            input = ""
        }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (tags.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                tags.forEach { tag ->
                    InputChip(
                        selected = false,
                        onClick = { onRemove(tag) },
                        label = { Text(tag) },
                        trailingIcon = { Text("×") },
                    )
                }
            }
        }
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            label = { Text("添加标签") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            trailingIcon = {
                TextButton(onClick = { submit() }, enabled = input.isNotBlank()) {
                    Text("添加")
                }
            },
        )
    }
}

/** 摘录卡片：左侧竖线引用块 + 缩进的我的笔记 + 页码/标签/时间 */
@Composable
fun ExcerptCard(
    excerpt: ExcerptEntity,
    query: String,
    onToggleFavorite: () -> Unit,
    onEdit: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(onClick = onOpen, modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            QuoteBlock(text = excerpt.content, query = query)

            if (excerpt.note.isNotBlank()) {
                Column(
                    modifier = Modifier.padding(start = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "我的笔记",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    HighlightedText(
                        text = excerpt.note,
                        query = query,
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = excerptFooter(excerpt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onToggleFavorite) {
                    Text(
                        text = if (excerpt.isFavorite) "★" else "☆",
                        fontSize = 20.sp,
                        color = if (excerpt.isFavorite) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Filled.Edit, contentDescription = "编辑摘录")
                }
            }
        }
    }
}

/** 长原文详情：可滚动，可复制原文、分享纯文本 */
@Composable
fun ExcerptDetailDialog(
    excerpt: ExcerptEntity,
    query: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    AlertDialog(
        modifier = Modifier.tapFeedback(),
        onDismissRequest = onDismiss,
        title = { Text("摘录详情") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                QuoteBlock(text = excerpt.content, query = query)
                if (excerpt.note.isNotBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "我的笔记",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        HighlightedText(
                            text = excerpt.note,
                            query = query,
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                        )
                    }
                }
                Text(
                    text = excerptFooter(excerpt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { sharePlainText(context, excerpt.toShareText()) }) {
                Text("分享")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { copyPlainText(context, excerpt.content) }) {
                    Text("复制原文")
                }
                TextButton(onClick = onDismiss) { Text("关闭") }
            }
        },
    )
}

@Composable
private fun QuoteBlock(text: String, query: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.primary),
        )
        HighlightedText(
            text = text,
            query = query,
            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 26.sp),
            modifier = Modifier.padding(12.dp),
        )
    }
}

private fun excerptFooter(excerpt: ExcerptEntity): String {
    val location = listOf(excerpt.page.trim(), excerpt.chapter.trim())
        .filter { it.isNotEmpty() }
        .joinToString(" · ")
    val time = Instant.ofEpochMilli(excerpt.createdAt)
        .atZone(ZoneId.systemDefault())
        .format(excerptTimeFormatter)
    return when {
        location.isEmpty() && excerpt.tags.isBlank() -> time
        location.isEmpty() -> "${tagsLabel(excerpt.tags)} · $time"
        excerpt.tags.isBlank() -> "$location · $time"
        else -> "$location · ${tagsLabel(excerpt.tags)} · $time"
    }
}

private fun tagsLabel(tags: String): String =
    tags.split(',').map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" ") { "#$it" }

private fun copyPlainText(context: Context, text: String) {
    val manager = context.getSystemService(ClipboardManager::class.java) ?: return
    manager.setPrimaryClip(ClipData.newPlainText("摘录原文", text))
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(context, "已复制原文", Toast.LENGTH_SHORT).show()
    }
}

private fun sharePlainText(context: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "分享摘录"))
}
