package com.local.lifebook.feature.ledger.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.lifebook.feature.ledger.component.LedgerColors
import kotlin.math.min

/**
 * 收支柱状图：支出与收入并排，纵轴按当前区间最大值归一化。
 * 柱体与文字全部用 Canvas 绘制，不引入第三方图表库。
 */
@Composable
fun LedgerBarChart(bars: List<BarPoint>, modifier: Modifier = Modifier) {
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    val density = LocalDensity.current
    val paint = remember(labelColor, density) {
        android.graphics.Paint().apply {
            isAntiAlias = true
            textSize = with(density) { 10.sp.toPx() }
            color = labelColor.toArgb()
            textAlign = android.graphics.Paint.Align.CENTER
        }
    }
    val maxValue = bars.maxOfOrNull { maxOf(it.expense, it.income) }?.coerceAtLeast(1L) ?: 1L
    // 语义色在组合作用域取一次，Canvas 绘制 lambda 不是 @Composable 上下文
    val expenseColor = LedgerColors.Expense
    val incomeColor = LedgerColors.Income

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(190.dp),
    ) {
        val labelHeight = 18.dp.toPx()
        val chartHeight = size.height - labelHeight
        val slot = size.width / bars.size.coerceAtLeast(1)
        val barWidth = (slot * 0.26f).coerceIn(2f, 18f)
        val gap = 1.dp.toPx()
        val step = when {
            bars.size > 20 -> 5
            bars.size > 12 -> 3
            bars.size > 7 -> 2
            else -> 1
        }

        drawLine(
            color = gridColor,
            start = Offset(0f, chartHeight),
            end = Offset(size.width, chartHeight),
            strokeWidth = 1.dp.toPx(),
        )

        bars.forEachIndexed { index, bar ->
            val centerX = slot * index + slot / 2f
            val expenseHeight = (bar.expense.toFloat() / maxValue) * chartHeight * 0.92f
            val incomeHeight = (bar.income.toFloat() / maxValue) * chartHeight * 0.92f
            if (expenseHeight > 0f) {
                drawRoundRect(
                    color = expenseColor,
                    topLeft = Offset(centerX - gap / 2f - barWidth, chartHeight - expenseHeight),
                    size = Size(barWidth, expenseHeight),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                )
            }
            if (incomeHeight > 0f) {
                drawRoundRect(
                    color = incomeColor,
                    topLeft = Offset(centerX + gap / 2f, chartHeight - incomeHeight),
                    size = Size(barWidth, incomeHeight),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                )
            }
            if (index % step == 0) {
                drawContext.canvas.nativeCanvas.drawText(
                    bar.label,
                    centerX,
                    size.height - 3.dp.toPx(),
                    paint,
                )
            }
        }
    }
}

/** 分类占比环形图，中心显示总额。 */
@Composable
fun LedgerDonut(
    slices: List<CategorySlice>,
    centerTitle: String,
    centerSubtitle: String,
    modifier: Modifier = Modifier,
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val strokeWidth = 22.dp
    Box(
        modifier = modifier.size(160.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = strokeWidth.toPx()
            val diameter = min(size.width, size.height) - stroke
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)
            val total = slices.sumOf { it.amount }
            if (total <= 0L) {
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
                return@Canvas
            }
            var startAngle = -90f
            slices.forEach { slice ->
                val sweep = slice.amount.toFloat() / total.toFloat() * 360f
                drawArc(
                    color = slice.color,
                    startAngle = startAngle,
                    sweepAngle = (sweep - 1.5f).coerceAtLeast(0.5f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke),
                )
                startAngle += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerTitle,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = centerSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
