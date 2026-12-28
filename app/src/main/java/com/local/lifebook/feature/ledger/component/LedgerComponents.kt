package com.local.lifebook.feature.ledger.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.local.lifebook.core.database.entity.CategoryEntity
import com.local.lifebook.core.designsystem.feedback.tapFeedback
import com.local.lifebook.core.designsystem.motion.MotionTokens
import com.local.lifebook.core.designsystem.theme.GlassCard
import com.local.lifebook.core.designsystem.theme.LocalSemanticColors
import com.local.lifebook.core.util.MoneyFormatter
import kotlin.math.abs

/**
 * 记账模块的语义色：支出绿、收入红，取主题提供的语义色，深浅模式各一套。
 * 首页、记账与全局统计都从这里取色，保证同一概念只有一种颜色。
 */
object LedgerColors {
    val Expense: Color
        @Composable get() = LocalSemanticColors.current.expense

    val Income: Color
        @Composable get() = LocalSemanticColors.current.income

    val Warning: Color
        @Composable get() = LocalSemanticColors.current.warning

    val OverBudget: Color
        @Composable get() = LocalSemanticColors.current.overBudget
}

/**
 * 分类可选色板：8 个低饱和、彼此可区分的莫兰迪色，浅色与深色主题下都保持可读。
 * 建库默认分类、用户自建分类与统计图表共用同一套，避免图表配色杂乱。
 */
val CategoryPalette: List<Int> = listOf(
    0xFFB96A52.toInt(), // 陶土
    0xFFB58A3C.toInt(), // 琥珀
    0xFF6C8F62.toInt(), // 苔绿
    0xFF4F948E.toInt(), // 青瓷
    0xFF5B88B5.toInt(), // 雾蓝
    0xFF7278AE.toInt(), // 靛青
    0xFFB26B80.toInt(), // 豆沙
    0xFF74808C.toInt(), // 石墨
)

/** 旧版高饱和色板与旧种子色到新色板的映射，保证升级后已有分类与图表颜色自动收敛。 */
private val LegacyCategoryColors: Map<Int, Int> = mapOf(
    0xFFEF6C00.toInt() to CategoryPalette[0],
    0xFF1565C0.toInt() to CategoryPalette[4],
    0xFFAD1457.toInt() to CategoryPalette[6],
    0xFF6A1B9A.toInt() to CategoryPalette[5],
    0xFF00838F.toInt() to CategoryPalette[3],
    0xFF2E7D32.toInt() to CategoryPalette[2],
    0xFFD84315.toInt() to CategoryPalette[1],
    0xFF546E7A.toInt() to CategoryPalette[7],
    0xFF00695C.toInt() to CategoryPalette[3],
)

/** 旧版种子分类中二级分类/演示分类用过的颜色，映射到色板里色相最接近的一档。 */
private val LegacyExtraColors: Map<Int, Int> = mapOf(
    0xFFEC407A.toInt() to CategoryPalette[6], // 恋爱 -> 豆沙
    0xFF8D6E63.toInt() to CategoryPalette[0], // 宠物 -> 陶土
    0xFFFB8C00.toInt() to CategoryPalette[1], // 早餐 -> 琥珀
    0xFFF4511E.toInt() to CategoryPalette[0], // 外卖 -> 陶土
    0xFF1E88E5.toInt() to CategoryPalette[4], // 地铁 -> 雾蓝
    0xFF3949AB.toInt() to CategoryPalette[5], // 打车 -> 靛青
)

/**
 * 将旧色值归一化为当前色板：
 * 1. 当前色板 / 已知旧种子色直接映射；
 * 2. 其他高饱和旧自定义色按 HSV 色相就近收敛到 8 色之一；
 * 3. 本身低饱和的颜色（用户有意选的中性色）原样保留。
 */
fun normalizeCategoryColor(argb: Int): Int {
    if (CategoryPalette.contains(argb)) return argb
    LegacyCategoryColors[argb]?.let { return it }
    LegacyExtraColors[argb]?.let { return it }
    val r = ((argb shr 16) and 0xFF) / 255f
    val g = ((argb shr 8) and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val delta = max - min
    val saturation = if (max == 0f) 0f else delta / max
    if (delta == 0f || saturation < 0.30f) return argb
    val rawHue = when (max) {
        r -> 60f * (((g - b) / delta) % 6f)
        g -> 60f * (((b - r) / delta) + 2f)
        else -> 60f * (((r - g) / delta) + 4f)
    }
    val hue = if (rawHue < 0f) rawHue + 360f else rawHue
    val index = when {
        hue < 15f || hue >= 345f -> 0 // 红 -> 陶土
        hue < 50f -> 1 // 橙黄 -> 琥珀
        hue < 165f -> 2 // 黄绿 -> 苔绿
        hue < 205f -> 3 // 青 -> 青瓷
        hue < 238f -> 4 // 蓝 -> 雾蓝
        hue < 290f -> 5 // 蓝紫 -> 靛青
        else -> 6 // 品红/粉 -> 豆沙
    }
    return CategoryPalette[index]
}

fun categoryColorOf(category: CategoryEntity?, fallbackId: Long = 0L): Color {
    val raw = category?.color?.takeIf { it != 0 }
        ?: CategoryPalette[(abs(fallbackId) % CategoryPalette.size).toInt()]
    return Color(normalizeCategoryColor(raw))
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

/** 筛选/表单用的轻量下拉触发器：无描边浅底圆角胶囊，高度 36dp。 */
@Composable
private fun TonalDropdownTrigger(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fillWidth: Boolean = false,
) {
    Row(
        modifier = modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
            .height(36.dp)
            .widthIn(min = 96.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            // 仅填充模式才使用 weight：包裹模式若带 weight 会把触发器撑到最大可用宽度，挤扁同行标签
            modifier = if (fillWidth) Modifier.weight(1f) else Modifier,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(
            imageVector = Icons.Filled.ArrowDropDown,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

/** 以 Long? 为主键的下拉选择器：null 表示「全部」或「总预算」。 */
@Composable
fun LedgerDropdown(
    selectedText: String,
    options: List<Pair<Long?, String>>,
    onSelect: (Long?) -> Unit,
    modifier: Modifier = Modifier,
    fillWidth: Boolean = false,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        TonalDropdownTrigger(
            text = selectedText,
            onClick = { expanded = true },
            fillWidth = fillWidth,
        )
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
    fillWidth: Boolean = false,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        TonalDropdownTrigger(
            text = selectedText,
            onClick = { expanded = true },
            fillWidth = fillWidth,
        )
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
            // 去掉轨道末端的小圆点，避免像滑块手柄
            drawStopIndicator = {},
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
