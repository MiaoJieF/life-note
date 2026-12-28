package com.local.lifebook.feature.reading.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.lifebook.core.database.entity.ExcerptEntity
import com.local.lifebook.core.designsystem.feedback.tapFeedback
import com.local.lifebook.core.designsystem.theme.GlassCard
import com.local.lifebook.core.designsystem.theme.LifeBookRadius
import com.local.lifebook.feature.reading.domain.ReadingTags
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs

/** 来源字标：书名首字 + 低饱和色块，全 App 摘录/来源统一使用。 */
@Composable
fun SourceBadge(
    title: String,
    modifier: Modifier = Modifier,
    size: Dp = 34.dp,
) {
    val palette = SourceBadgePalette[abs(title.hashCode()) % SourceBadgePalette.size]
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(if (size >= 40.dp) 14.dp else 11.dp))
            .background(palette.first),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = title.trim().take(1).ifBlank { "摘" },
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = (size.value * 0.38f).sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = palette.second,
        )
    }
}

private val SourceBadgePalette = listOf(
    Color(0xFFE7F0F4) to Color(0xFF4F6F85),
    Color(0xFFF5EEE5) to Color(0xFF9A785A),
    Color(0xFFEAF1EC) to Color(0xFF527A64),
    Color(0xFFF3ECE7) to Color(0xFF8A6A58),
    Color(0xFFEDF0EC) to Color(0xFF687A68),
)

/** 摘录流卡片：来源字标 + 宋体原句 + 我的笔记 + 标签/时间，更多菜单提供分享与删除。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExcerptFeedCard(
    excerpt: ExcerptEntity,
    bookTitle: String,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onShare: () -> Unit = {},
    onDelete: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val location = listOf(excerpt.page.trim(), excerpt.chapter.trim())
        .filter { it.isNotEmpty() }
        .joinToString(" · ")
    val tags = ReadingTags.parse(excerpt.tags)
    val dark = MaterialTheme.colorScheme.surface.luminanceCompat() < 0.5f
    var menuExpanded by remember { mutableStateOf(false) }

    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (dark) 0.25f else 0.45f),
                shape = RoundedCornerShape(LifeBookRadius.Card),
            ),
        shape = RoundedCornerShape(LifeBookRadius.Card),
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SourceBadge(title = bookTitle, size = 30.dp)
                Spacer(modifier = Modifier.width(9.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bookTitle,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = listOf(location, excerptRelativeTime(excerpt.createdAt))
                            .filter { it.isNotBlank() }
                            .joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onToggleFavorite) {
                    Text(
                        text = if (excerpt.isFavorite) "★" else "☆",
                        fontSize = 20.sp,
                        color = if (excerpt.isFavorite) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreHoriz,
                            contentDescription = "更多操作",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.tapFeedback(),
                    ) {
                        DropdownMenuItem(
                            text = { Text("分享") },
                            onClick = {
                                menuExpanded = false
                                onShare()
                            },
                        )
                        if (onDelete != null) {
                            DropdownMenuItem(
                                text = {
                                    Text("删除", color = MaterialTheme.colorScheme.error)
                                },
                                onClick = {
                                    menuExpanded = false
                                    onDelete()
                                },
                            )
                        }
                    }
                }
            }

            Text(
                text = "“${excerpt.content}”",
                modifier = Modifier.padding(end = 8.dp),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = FontFamily.Serif,
                    fontSize = 15.5.sp,
                    lineHeight = 26.sp,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )

            if (excerpt.note.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 8.dp)
                        .height(IntrinsicSize.Min)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (dark) {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
                            } else {
                                Color(0xFFFAF7F2)
                            },
                        ),
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.tertiary),
                    )
                    Text(
                        text = excerpt.note,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.5.sp,
                            lineHeight = 19.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (tags.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.padding(end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    tags.take(6).forEach { tag ->
                        Text(
                            text = "#$tag",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (tags.size > 6) {
                        Text(
                            text = "+${tags.size - 6}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/** 摘录时间：刚刚 / N 分钟前 / N 小时前 / N 天前 / M月D日。 */
fun excerptRelativeTime(
    epochMillis: Long,
    now: Long = System.currentTimeMillis(),
): String {
    val diff = (now - epochMillis).coerceAtLeast(0L)
    val minutes = diff / 60_000L
    return when {
        minutes < 1 -> "刚刚"
        minutes < 60 -> "$minutes 分钟前"
        minutes < 24 * 60 -> "${minutes / 60} 小时前"
        minutes < 7 * 24 * 60 -> "${minutes / (24 * 60)} 天前"
        else -> {
            val date = Instant.ofEpochMilli(epochMillis)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
            "${date.monthValue}月${date.dayOfMonth}日"
        }
    }
}

private fun Color.luminanceCompat(): Float = 0.299f * red + 0.587f * green + 0.114f * blue