package com.local.lifebook.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * 列表卡片通用的「左滑删除」外壳。
 *
 * 只在向左滑动时露出红色删除底；松手后触发 [onDelete]（由调用方决定是否弹确认框），
 * 卡片自身始终回弹到原位，不直接移除，避免误删。
 */
@Composable
fun SwipeToDelete(
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    content: @Composable () -> Unit,
) {
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onDelete()
            }
            // 永远不接受停靠状态：是否真正删除交给确认弹窗，卡片先回弹
            false
        },
    )
    val revealed = state.dismissDirection == SwipeToDismissBoxValue.EndToStart
    val progress = if (revealed) state.progress.coerceIn(0f, 1f) else 0f
    val deleteColor = MaterialTheme.colorScheme.error

    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Spacer(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawBehind {
                            val offset = runCatching { state.requireOffset() }.getOrDefault(0f)
                            val revealedWidth = (-offset).coerceIn(0f, size.width)
                            if (revealedWidth > 0f) {
                                // 只绘制已经露出的右侧条带，半透明毛玻璃卡片不会被底下的红色染粉
                                drawRect(
                                    color = deleteColor,
                                    topLeft = Offset(size.width - revealedWidth, 0f),
                                    size = Size(revealedWidth, size.height),
                                )
                            }
                        },
                )
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "删除",
                    tint = Color.White.copy(alpha = (progress / 0.35f).coerceIn(0f, 1f)),
                    modifier = Modifier.padding(end = 22.dp),
                )
            }
        },
        content = { content() },
    )
}