package com.local.lifebook.feature.ledger.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.local.lifebook.core.database.entity.CategoryEntity
import com.local.lifebook.core.designsystem.feedback.tapFeedback
import com.local.lifebook.core.designsystem.motion.MotionTokens
import com.local.lifebook.core.designsystem.theme.GlassCard
import com.local.lifebook.core.util.MoneyFormatter
import kotlin.math.abs

/** 记账模块的语义色：按国内习惯支出绿、收入红，均为固定色，避免跟随主题色后难以区分。 */
object LedgerColors {
    val Expense = Color(0xFF2E7D32)
    val Income = Color(0xFFC62828)
    val Warning = Color(0xFFEF6C00)
    val OverBudget = Color(0xFFB71C1C)
}

/** 分类可选色板，建库默认分类与用户自建分类共用。 */
val CategoryPalette: List<Int> = listOf(
    0xFFEF6C00.toInt(),
    0xFF1565C0.toInt(),
    0xFFAD1457.toInt(),
    0xFF6A1B9A.toInt(),
    0xFF00838F.toInt(),
    0xFF2E7D32.toInt(),
    0xFFD84315.toInt(),
    0xFF546E7A.toInt(),
)

fun categoryColorOf(category: CategoryEntity?, fallbackId: Long = 0L): Color {
    val argb = category?.color?.takeIf { it != 0 }
        ?: CategoryPalette[(abs(fallbackId) % CategoryPalette.size).toInt()]
    return Color(argb)
}

/** 预置分类名到 Material 图标的映射，未匹配的分类回退到首字展示。 */
private fun categoryIconOf(name: String): androidx.compose.ui.graphics.vector.ImageVector? =
    when (name) {
        "餐饮" -> Icons.Filled.Restaurant
        "交通" -> Icons.Filled.DirectionsBus
        "购物" -> Icons.Filled.ShoppingBag
        "居住" -> Icons.Filled.Home
        "医疗" -> Icons.Filled.MedicalServices
        "娱乐" -> Icons.Filled.Movie
        "人情" -> Icons.Filled.CardGiftcard
        "学习" -> Icons.AutoMirrored.Filled.MenuBook
        "旅行" -> Icons.Filled.Flight
        "宠物" -> Icons.Filled.Pets
        "通讯" -> Icons.Filled.PhoneAndroid
        "美容" -> Icons.Filled.Spa
        "工资" -> Icons.Filled.Payments
        "理财" -> Icons.AutoMirrored.Filled.TrendingUp
        "其他", "其他收入" -> Icons.Filled.MoreHoriz
        else -> null
    }

/** 圆形分类头像：优先展示分类图标，未匹配时回退到首字。 */
@Composable
fun CategoryAvatar(
    name: String,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        val icon = categoryIconOf(name)
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = name,
                tint = color,
                modifier = Modifier.size(size * 0.55f),
            )
        } else {
            Text(
                text = name.take(1).ifBlank { "?" },
                color = color,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
fun EmptyHint(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Composable
fun LedgerScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        actions()
    }
}

@Composable
fun MonthSwitcher(
    text: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onPrevious) {
            Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = "上一期")
        }
        Text(
            text = text,
            modifier = Modifier.widthIn(min = 120.dp),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        IconButton(onClick = onNext) {
            Icon(Icons.Filled.KeyboardArrowRight, contentDescription = "下一期")
        }
    }
}

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (title != null) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            content()
        }
    }
}

/** 以 Long? 为主键的下拉选择器：null 表示「全部」或「总预算」。 */
@Composable
fun LedgerDropdown(
    selectedText: String,
    options: List<Pair<Long?, String>>,
    onSelect: (Long?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        TextButton(onClick = { expanded = true }) {
            Text(text = selectedText, style = MaterialTheme.typography.bodyMedium)
            Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.tapFeedback(),
        ) {
            options.forEach { (id, label) ->
                DropdownMenuItem(
                    text = { Text(text = label) },
                    onClick = {
                        expanded = false
                        onSelect(id)
                    },
                )
            }
        }
    }
}

/** 字符串选项下拉，用于账户类型、重复规则等枚举选择。 */
@Composable
fun TextDropdown(
    selectedText: String,
    options: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        TextButton(onClick = { expanded = true }) {
            Text(text = selectedText, style = MaterialTheme.typography.bodyMedium)
            Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.tapFeedback(),
        ) {
            options.forEach { label ->
                DropdownMenuItem(
                    text = { Text(text = label) },
                    onClick = {
                        expanded = false
                        onSelect(label)
                    },
                )
            }
        }
    }
}

/**
 * 预算进度：达到提醒线变橙，超支变红。
 * 金额展示统一走 MoneyFormatter，保证分与元转换只有一处实现。
 */
@Composable
fun BudgetProgress(
    label: String,
    spent: Long,
    limit: Long,
    threshold: Int = 80,
    modifier: Modifier = Modifier,
) {
    val fraction = if (limit <= 0L) 0f else spent.toFloat() / limit.toFloat()
    val percent = (fraction * 100).toInt()
    // 预算变化时进度条平滑过渡，避免切换月份/编辑预算时数值跳变
    val animatedFraction by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = tween(MotionTokens.BaseMillis),
        label = "budgetProgress",
    )
    val color = when {
        fraction >= 1f -> LedgerColors.OverBudget
        percent >= threshold -> LedgerColors.Warning
        else -> MaterialTheme.colorScheme.primary
    }
    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "${MoneyFormatter.format(spent)} / ${MoneyFormatter.format(limit)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LinearProgressIndicator(
            progress = { animatedFraction },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .height(8.dp)
                .clip(CircleShape),
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
        val hint = when {
            fraction >= 1f -> "已超支 ${MoneyFormatter.format(spent - limit)}"
            percent >= threshold -> "已用 $percent%，达到 $threshold% 提醒线"
            else -> null
        }
        if (hint != null) {
            Text(
                text = hint,
                modifier = Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.bodySmall,
                color = color,
            )
        }
    }
}
