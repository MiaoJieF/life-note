package com.local.lifebook.feature.weight

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.local.lifebook.core.database.entity.WeightRecordEntity
import com.local.lifebook.core.designsystem.theme.GlassCard
import com.local.lifebook.core.time.shortText
import com.local.lifebook.feature.weight.domain.DailyWeight
import com.local.lifebook.feature.weight.domain.WeightCalculator
import com.local.lifebook.feature.weight.domain.WeightUnit
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import com.local.lifebook.core.designsystem.feedback.tapFeedback

/**
 * 体重记录：汇总卡（当前体重、较上次、BMI、目标进度）、趋势折线、历史记录。
 * 数据全部本地存储，单位切换只影响展示，底层始终按克保存。
 */
@Composable
fun WeightScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: WeightViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<WeightRecordEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<WeightRecordEntity?>(null) }
    var showSettings by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(onClick = { adding = true }) {
                Icon(Icons.Filled.Add, contentDescription = "记录体重")
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            WeightHeader(
                onBack = onBack,
                onOpenSettings = { showSettings = true },
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!state.loading) {
                    if (state.records.isEmpty()) {
                        item { EmptyWeightCard(onAdd = { adding = true }) }
                    } else {
                        state.latest?.let { latest ->
                            item {
                                WeightSummaryCard(
                                    state = state,
                                    latest = latest,
                                )
                            }
                        }
                        item { WeightTrendCard(points = state.daily, unit = state.unit, targetGram = state.targetGram) }
                        item {
                            Text(
                                text = "历史记录",
                                modifier = Modifier.padding(top = 4.dp),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                        items(state.records, key = { it.id }) { record ->
                            WeightRecordCard(
                                record = record,
                                unit = state.unit,
                                onEdit = { editing = record },
                                onDelete = { deleteTarget = record },
                            )
                        }
                    }
                }
            }
        }
    }

    if (adding || editing != null) {
        WeightEditDialog(
            record = editing,
            unit = state.unit,
            onDismiss = {
                adding = false
                editing = null
            },
            onConfirm = { weightGram, note, recordedAt ->
                val target = editing
                if (target == null) {
                    viewModel.addRecord(weightGram, note, recordedAt)
                } else {
                    viewModel.updateRecord(target, weightGram, note, recordedAt)
                }
                adding = false
                editing = null
            },
        )
    }

    if (showSettings) {
        WeightSettingsDialog(
            state = state,
            onDismiss = { showSettings = false },
            onConfirm = { unit, heightCm, targetGram ->
                viewModel.saveSettings(unit, heightCm, targetGram)
                showSettings = false
            },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            modifier = Modifier.tapFeedback(),
            onDismissRequest = { deleteTarget = null },
            title = { Text("删除这条记录？") },
            text = { Text("删除后无法恢复，趋势与汇总会同步更新。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.delete(target)
                        deleteTarget = null
                    },
                ) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("取消") }
            },
        )
    }
}

/** 二级页统一头部：返回箭头 + 标题 + 设置入口，整体高 48dp。 */
@Composable
private fun WeightHeader(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
        }
        Text(
            text = "体重记录",
            modifier = Modifier
                .weight(1f)
                .padding(start = 4.dp),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        IconButton(onClick = onOpenSettings) {
            Icon(Icons.Filled.Tune, contentDescription = "体重设置")
        }
    }
}

@Composable
private fun WeightSummaryCard(
    state: WeightUiState,
    latest: WeightRecordEntity,
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "当前体重",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.padding(top = 4.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Text(
                            text = WeightCalculator.format(latest.weightGram, state.unit),
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = " ${state.unit.label}",
                            modifier = Modifier.padding(bottom = 6.dp, start = 2.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = recordDateText(latest.recordedAt),
                        modifier = Modifier.padding(top = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                state.changeGram?.let { delta ->
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "较上次",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = WeightCalculator.formatDelta(delta, state.unit),
                            modifier = Modifier.padding(top = 2.dp),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp))

            Row {
                val bmi = state.bmi
                MetricCell(
                    label = "BMI",
                    value = if (bmi == null) "--" else String.format(Locale.US, "%.1f", bmi),
                    hint = if (bmi == null) "未填身高" else WeightCalculator.bmiLabel(bmi),
                    modifier = Modifier.weight(1f),
                )
                MetricCell(
                    label = "目标",
                    value = state.targetGram?.let { WeightCalculator.formatWithUnit(it, state.unit) } ?: "--",
                    hint = if (state.targetGram == null) "未设置" else "目标体重",
                    modifier = Modifier.weight(1f),
                )
                val distance = state.toGoalGram
                MetricCell(
                    label = "距目标",
                    value = when {
                        distance == null -> "--"
                        distance == 0 -> "已达成"
                        distance > 0 -> WeightCalculator.formatWithUnit(distance, state.unit)
                        else -> WeightCalculator.formatWithUnit(-distance, state.unit)
                    },
                    hint = when {
                        distance == null -> "设置目标后显示"
                        distance == 0 -> "保持住"
                        distance > 0 -> "还需减"
                        else -> "还需增"
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            val progress = state.goalProgress
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp)
                        .height(8.dp),
                    trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                    strokeCap = StrokeCap.Round,
                )
                Text(
                    text = "目标进度 ${(progress * 100).roundToInt()}%",
                    modifier = Modifier.padding(top = 6.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    text = "在右上角设置身高与目标体重，可获得 BMI 与目标进度。",
                    modifier = Modifier.padding(top = 14.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MetricCell(
    label: String,
    value: String,
    hint: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            modifier = Modifier.padding(top = 2.dp),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = hint,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 趋势范围：按时间窗取数而非记录条数，稀疏记录也能看出真实间隔 */
private enum class TrendRange(val label: String, val days: Long?) {
    MONTH("1个月", 30),
    QUARTER("3个月", 90),
    YEAR("1年", 365),
    ALL("全部", null),
}

/** 间隔超过该天数视为「未测量区间」，用虚线连接 */
private const val GAP_DASH_DAYS = 30L

@Composable
private fun WeightTrendCard(
    points: List<DailyWeight>,
    unit: WeightUnit,
    targetGram: Int?,
) {
    var range by rememberSaveable { mutableStateOf(TrendRange.ALL) }
    val today = remember { LocalDate.now() }
    val rangeDays = range.days
    val filtered = remember(points, rangeDays, today) {
        if (rangeDays == null) points else points.filter { !it.date.isBefore(today.minusDays(rangeDays - 1)) }
    }
    // 固定范围按「今天往前 N 天」作为横轴，全部范围以首尾记录为界，横轴始终是真实日期
    val axisStart: LocalDate
    val axisEnd: LocalDate
    if (rangeDays == null) {
        axisStart = filtered.first().date
        axisEnd = filtered.last().date.let { if (it == axisStart) it.plusDays(1) else it }
    } else {
        axisStart = today.minusDays(rangeDays - 1)
        axisEnd = today
    }

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "体重趋势",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "按天取最后一次",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                modifier = Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TrendRange.entries.forEach { item ->
                    FilterChip(
                        selected = range == item,
                        onClick = { range = item },
                        label = { Text(item.label, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }
            when {
                points.size < 2 -> TrendHint("至少记录两天后显示趋势线。")
                filtered.size < 2 -> TrendHint("这段时间的记录不足两条，换个范围看看。")
                else -> {
                    val max = filtered.maxOf { it.weightGram }
                    val min = filtered.minOf { it.weightGram }
                    Text(
                        text = "最高 ${WeightCalculator.formatWithUnit(max, unit)} · " +
                            "最低 ${WeightCalculator.formatWithUnit(min, unit)}",
                        modifier = Modifier.padding(top = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    WeightLineChart(
                        points = filtered,
                        unit = unit,
                        axisStart = axisStart,
                        axisEnd = axisEnd,
                        targetGram = targetGram,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                            .height(180.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TrendHint(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(top = 8.dp),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * 折线图：Canvas 自绘。横轴为真实时间轴（按 epochDay 比例定位），
 * 间隔超过 [GAP_DASH_DAYS] 天的相邻点用虚线连接，避免把「未测量」画成趋势；
 * 支持点按/横向拖动查看具体日期与体重。
 */
@Composable
private fun WeightLineChart(
    points: List<DailyWeight>,
    unit: WeightUnit,
    axisStart: LocalDate,
    axisEnd: LocalDate,
    targetGram: Int?,
    modifier: Modifier = Modifier,
) {
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val tooltipBg = MaterialTheme.colorScheme.surfaceContainerHighest
    val tooltipTextColor = MaterialTheme.colorScheme.onSurface
    val density = LocalDensity.current

    val axisPaint = remember(labelColor, density) {
        android.graphics.Paint().apply {
            isAntiAlias = true
            textSize = with(density) { 10.sp.toPx() }
            color = labelColor.toArgb()
        }
    }
    val tooltipPaint = remember(tooltipTextColor, density) {
        android.graphics.Paint().apply {
            isAntiAlias = true
            textSize = with(density) { 11.sp.toPx() }
            color = tooltipTextColor.toArgb()
        }
    }
    // 被点选的数据点，用于十字线气泡；数据或范围变化时重置
    var selectedIndex by remember(points, axisStart, axisEnd) { mutableStateOf<Int?>(null) }

    val values = points.map { WeightCalculator.toDisplay(it.weightGram, unit).toFloat() }
    val minValue = values.min()
    val maxValue = values.max()
    val span = (maxValue - minValue).coerceAtLeast(0.5f)
    val bottom = minValue - span * 0.18f
    val top = maxValue + span * 0.18f
    val rangeSize = (top - bottom).coerceAtLeast(0.1f)
    val target = targetGram?.let { WeightCalculator.toDisplay(it, unit).toFloat() }

    Canvas(
        modifier = modifier
            .pointerInput(points, axisStart, axisEnd) {
                detectTapGestures { offset ->
                    selectedIndex = nearestPointIndex(offset.x, points, axisStart, axisEnd, size.width.toFloat(), 36.dp.toPx(), 8.dp.toPx())
                }
            }
            .pointerInput(points, axisStart, axisEnd) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        selectedIndex = nearestPointIndex(offset.x, points, axisStart, axisEnd, size.width.toFloat(), 36.dp.toPx(), 8.dp.toPx())
                    },
                    onHorizontalDrag = { change, _ ->
                        selectedIndex = nearestPointIndex(change.position.x, points, axisStart, axisEnd, size.width.toFloat(), 36.dp.toPx(), 8.dp.toPx())
                        change.consume()
                    },
                )
            },
    ) {
        val leftPad = 36.dp.toPx()
        val rightPad = 8.dp.toPx()
        val topPad = 10.dp.toPx()
        val bottomPad = 18.dp.toPx()
        val chartLeft = leftPad
        val chartRight = size.width - rightPad
        val chartWidth = (chartRight - chartLeft).coerceAtLeast(1f)
        val chartTop = topPad
        val chartBottom = size.height - bottomPad
        val chartHeight = (chartBottom - chartTop).coerceAtLeast(1f)

        // 横向网格与左侧数值刻度（最高 / 中间 / 最低）
        repeat(3) { index ->
            val y = chartTop + chartHeight * index / 2f
            drawLine(
                color = gridColor,
                start = Offset(chartLeft, y),
                end = Offset(chartRight, y),
                strokeWidth = 1.dp.toPx(),
            )
            val value = top - (top - bottom) * index / 2f
            axisPaint.textAlign = android.graphics.Paint.Align.RIGHT
            drawContext.canvas.nativeCanvas.drawText(
                String.format(Locale.US, "%.1f", value),
                chartLeft - 4.dp.toPx(),
                y + 3.5.dp.toPx(),
                axisPaint,
            )
        }

        // 时间轴刻度与竖向网格，标签按跨度自动切换格式
        val spanDays = (axisEnd.toEpochDay() - axisStart.toEpochDay()).coerceAtLeast(1L)
        tickDates(axisStart, axisEnd).forEach { tick ->
            val x = chartLeft + chartWidth * timeFraction(tick, axisStart, axisEnd)
            drawLine(
                color = gridColor.copy(alpha = 0.12f),
                start = Offset(x, chartTop),
                end = Offset(x, chartBottom),
                strokeWidth = 1.dp.toPx(),
            )
            val label = axisLabel(tick, spanDays)
            val labelWidth = axisPaint.measureText(label)
            val labelX = x.coerceIn(labelWidth / 2f + 2.dp.toPx(), size.width - labelWidth / 2f - 2.dp.toPx())
            axisPaint.textAlign = android.graphics.Paint.Align.CENTER
            drawContext.canvas.nativeCanvas.drawText(
                label,
                labelX,
                size.height - 4.dp.toPx(),
                axisPaint,
            )
        }

        val offsets = points.map { point ->
            Offset(
                x = chartLeft + chartWidth * timeFraction(point.date, axisStart, axisEnd),
                y = chartTop + chartHeight * (1f - (WeightCalculator.toDisplay(point.weightGram, unit).toFloat() - bottom) / rangeSize),
            )
        }

        // 渐变填充
        if (offsets.size >= 2) {
            val fill = Path().apply {
                moveTo(offsets.first().x, chartBottom)
                offsets.forEach { lineTo(it.x, it.y) }
                lineTo(offsets.last().x, chartBottom)
                close()
            }
            drawPath(
                path = fill,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.20f), Color.Transparent),
                    startY = chartTop,
                    endY = chartBottom,
                ),
            )
        }

        // 逐段绘制：间隔过长用虚线，表示期间没有测量数据
        for (index in 1 until points.size) {
            val gap = points[index].date.toEpochDay() - points[index - 1].date.toEpochDay()
            val start = offsets[index - 1]
            val end = offsets[index]
            if (gap > GAP_DASH_DAYS) {
                drawLine(
                    color = lineColor.copy(alpha = 0.55f),
                    start = start,
                    end = end,
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
                )
            } else {
                drawLine(
                    color = lineColor,
                    start = start,
                    end = end,
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }

        // 数据点
        offsets.forEach { center ->
            drawCircle(color = lineColor, radius = 2.5.dp.toPx(), center = center)
        }

        // 目标体重参考线（仅在当前纵轴范围内时绘制）
        if (target != null && target in bottom..top) {
            val y = chartTop + chartHeight * (1f - (target - bottom) / rangeSize)
            drawLine(
                color = lineColor.copy(alpha = 0.45f),
                start = Offset(chartLeft, y),
                end = Offset(chartRight, y),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())),
            )
            axisPaint.textAlign = android.graphics.Paint.Align.LEFT
            axisPaint.alpha = 160
            drawContext.canvas.nativeCanvas.drawText(
                "目标 ${WeightCalculator.format(targetGram, unit)}",
                chartLeft + 2.dp.toPx(),
                y - 3.dp.toPx(),
                axisPaint,
            )
            axisPaint.alpha = 255
        }

        // 点选/拖动后的十字线与气泡
        val index = selectedIndex
        if (index != null && index in offsets.indices) {
            val center = offsets[index]
            drawLine(
                color = lineColor.copy(alpha = 0.30f),
                start = Offset(center.x, chartTop),
                end = Offset(center.x, chartBottom),
                strokeWidth = 1.dp.toPx(),
            )
            drawCircle(color = Color.White, radius = 4.5.dp.toPx(), center = center)
            drawCircle(color = lineColor, radius = 2.8.dp.toPx(), center = center)

            val point = points[index]
            val text = "${point.date.monthValue}月${point.date.dayOfMonth}日 · " +
                WeightCalculator.formatWithUnit(point.weightGram, unit)
            val textWidth = tooltipPaint.measureText(text)
            val boxWidth = textWidth + 16.dp.toPx()
            val boxHeight = 22.dp.toPx()
            val boxX = (center.x - boxWidth / 2f).coerceIn(0f, size.width - boxWidth)
            val boxY = if (center.y - boxHeight - 8.dp.toPx() >= 0f) {
                center.y - boxHeight - 8.dp.toPx()
            } else {
                (center.y + 8.dp.toPx()).coerceAtMost(size.height - boxHeight)
            }
            drawRoundRect(
                color = tooltipBg,
                topLeft = Offset(boxX, boxY),
                size = Size(boxWidth, boxHeight),
                cornerRadius = CornerRadius(8.dp.toPx()),
            )
            tooltipPaint.textAlign = android.graphics.Paint.Align.CENTER
            drawContext.canvas.nativeCanvas.drawText(
                text,
                boxX + boxWidth / 2f,
                boxY + boxHeight / 2f + 4.dp.toPx(),
                tooltipPaint,
            )
        }
    }
}

/** 日期在时间轴上的比例位置 */
private fun timeFraction(date: LocalDate, start: LocalDate, end: LocalDate): Float {
    val total = (end.toEpochDay() - start.toEpochDay()).coerceAtLeast(1L)
    return ((date.toEpochDay() - start.toEpochDay()).toFloat() / total).coerceIn(0f, 1f)
}

/** 按时间等距生成 3 个横轴刻度 */
private fun tickDates(start: LocalDate, end: LocalDate): List<LocalDate> {
    val total = (end.toEpochDay() - start.toEpochDay()).coerceAtLeast(1L)
    return (0..2).map { index -> start.plusDays(total * index / 2) }
}

/** 刻度标签格式随跨度变化，避免长时间轴上全是「月日」 */
private fun axisLabel(date: LocalDate, spanDays: Long): String = when {
    spanDays <= 31 -> "${date.monthValue}月${date.dayOfMonth}日"
    spanDays <= 366 -> "${date.monthValue}月"
    else -> "${date.year}年${date.monthValue}月"
}

/** 找到横坐标最近的数据点，供点按/拖动时吸附 */
private fun nearestPointIndex(
    x: Float,
    points: List<DailyWeight>,
    start: LocalDate,
    end: LocalDate,
    width: Float,
    leftPad: Float,
    rightPad: Float,
): Int? {
    if (points.isEmpty()) return null
    val chartWidth = (width - leftPad - rightPad).coerceAtLeast(1f)
    val fraction = ((x - leftPad) / chartWidth).coerceIn(0f, 1f)
    return points.indices.minByOrNull { index ->
        kotlin.math.abs(timeFraction(points[index].date, start, end) - fraction)
    }
}

@Composable
private fun WeightRecordCard(
    record: WeightRecordEntity,
    unit: WeightUnit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        onClick = onEdit,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 10.dp, end = 4.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = recordDateText(record.recordedAt),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (record.note.isNotBlank()) {
                    Text(
                        text = record.note,
                        modifier = Modifier.padding(top = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                text = WeightCalculator.formatWithUnit(record.weightGram, unit),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "删除记录",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun EmptyWeightCard(onAdd: () -> Unit) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "还没有体重记录",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "记录第一笔体重，之后可以查看趋势、BMI 与目标进度。",
                modifier = Modifier.padding(top = 6.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
                onClick = onAdd,
                modifier = Modifier.padding(top = 12.dp),
            ) {
                Text("记录体重")
            }
        }
    }
}

/**
 * 录入/修改弹层：可改日期做补录，编辑时保留原记录的时分。
 * 新记录的时间取当前时刻，补录日期时只替换日期部分。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeightEditDialog(
    record: WeightRecordEntity?,
    unit: WeightUnit,
    onDismiss: () -> Unit,
    onConfirm: (weightGram: Int, note: String, recordedAt: Long) -> Unit,
) {
    val zone = remember { ZoneId.systemDefault() }
    var weightText by remember(record, unit) {
        mutableStateOf(record?.let { WeightCalculator.format(it.weightGram, unit) } ?: "")
    }
    var note by remember(record) { mutableStateOf(record?.note ?: "") }
    var selectedDate by remember(record) {
        mutableStateOf(
            record?.let { Instant.ofEpochMilli(it.recordedAt).atZone(zone).toLocalDate() }
                ?: LocalDate.now(),
        )
    }
    // 时分沿用原记录；新建时取打开弹层的时刻，保证补录后同一天内排序合理
    val timeOfDay = remember(record) {
        record?.let { Instant.ofEpochMilli(it.recordedAt).atZone(zone).toLocalTime() }
            ?: LocalTime.now()
    }
    var showDatePicker by remember { mutableStateOf(false) }

    val weightGram = weightText.replace(',', '.').toDoubleOrNull()
        ?.let { WeightCalculator.toGram(it, unit) }
    val valid = weightGram != null &&
        weightGram in WeightCalculator.MIN_WEIGHT_GRAM..WeightCalculator.MAX_WEIGHT_GRAM
    val showError = weightText.isNotBlank() && !valid

    AlertDialog(
        modifier = Modifier.tapFeedback(),
        onDismissRequest = onDismiss,
        title = { Text(if (record == null) "记录体重" else "修改记录") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = weightText,
                    onValueChange = { weightText = it },
                    label = { Text("体重（${unit.label}）") },
                    placeholder = {
                        Text(if (unit == WeightUnit.KG) "例如 62.5" else "例如 125.0")
                    },
                    isError = showError,
                    supportingText = {
                        if (showError) {
                            Text(
                                text = "请输入 " +
                                    "${WeightCalculator.format(WeightCalculator.MIN_WEIGHT_GRAM, unit)} ~ " +
                                    "${WeightCalculator.format(WeightCalculator.MAX_WEIGHT_GRAM, unit)}" +
                                    " ${unit.label} 之间的数值",
                            )
                        }
                    },
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Filled.CalendarMonth,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = dialogDateText(selectedDate),
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 8.dp),
                        textAlign = TextAlign.Start,
                    )
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("备注（可选）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val stable = weightGram ?: return@TextButton
                    val recordedAt = selectedDate
                        .atTime(timeOfDay)
                        .atZone(zone)
                        .toInstant()
                        .toEpochMilli()
                    onConfirm(stable, note, recordedAt)
                },
                enabled = valid,
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )

    if (showDatePicker) {
        val todayUtcMillis = LocalDate.now().toEpochDay() * 86_400_000L
        val selectableDates = remember(todayUtcMillis) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    utcTimeMillis <= todayUtcMillis
            }
        }
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedDate.toEpochDay() * 86_400_000L,
            selectableDates = selectableDates,
        )
        DatePickerDialog(
            modifier = Modifier.tapFeedback(),
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            selectedDate = LocalDate.ofEpochDay(millis / 86_400_000L)
                        }
                        showDatePicker = false
                    },
                ) {
                    Text("确定")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("取消") }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun WeightSettingsDialog(
    state: WeightUiState,
    onDismiss: () -> Unit,
    onConfirm: (unit: WeightUnit, heightCm: Int?, targetGram: Int?) -> Unit,
) {
    var unit by remember { mutableStateOf(state.unit) }
    var heightText by remember { mutableStateOf(state.heightCm?.toString() ?: "") }
    var targetText by remember {
        mutableStateOf(
            state.targetGram?.let { WeightCalculator.format(it, state.unit) } ?: "",
        )
    }

    // 切换单位时把已输入的目标换算过去，避免用户重新换算
    fun switchUnit(next: WeightUnit) {
        if (next == unit) return
        targetText.replace(',', '.').toDoubleOrNull()?.let { value ->
            targetText = WeightCalculator.format(
                WeightCalculator.toGram(value, unit),
                next,
            )
        }
        unit = next
    }

    val heightCm = heightText.trim().takeIf { it.isNotEmpty() }?.toIntOrNull()
    val heightValid = heightText.isBlank() ||
        (heightCm != null && heightCm in WeightCalculator.MIN_HEIGHT_CM..WeightCalculator.MAX_HEIGHT_CM)
    val targetGram = targetText.replace(',', '.').toDoubleOrNull()
        ?.let { WeightCalculator.toGram(it, unit) }
    val targetValid = targetText.isBlank() ||
        (targetGram != null &&
            targetGram in WeightCalculator.MIN_WEIGHT_GRAM..WeightCalculator.MAX_WEIGHT_GRAM)
    val valid = heightValid && targetValid

    AlertDialog(
        modifier = Modifier.tapFeedback(),
        onDismissRequest = onDismiss,
        title = { Text("体重设置") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "单位",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WeightUnit.entries.forEach { item ->
                        FilterChip(
                            selected = item == unit,
                            onClick = { switchUnit(item) },
                            label = { Text(item.label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = heightText,
                    onValueChange = { heightText = it },
                    label = { Text("身高（cm，用于 BMI）") },
                    isError = !heightValid,
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it },
                    label = { Text("目标体重（${unit.label}）") },
                    isError = !targetValid,
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "身高与目标均可留空；填写后汇总卡会显示 BMI 与目标进度。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(
                        unit,
                        heightCm.takeIf { heightValid && heightText.isNotBlank() },
                        targetGram.takeIf { targetValid && targetText.isNotBlank() },
                    )
                },
                enabled = valid,
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

private val recordTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val dialogDateFormatter = DateTimeFormatter.ofPattern("yyyy年M月d日")

/** 记录时间：今天只显示「今天」+ 时分，其他日期显示月日 */
private fun recordDateText(recordedAt: Long): String {
    val zoned = Instant.ofEpochMilli(recordedAt).atZone(ZoneId.systemDefault())
    val date = if (zoned.toLocalDate() == LocalDate.now()) "今天" else zoned.toLocalDate().shortText()
    return "$date ${zoned.format(recordTimeFormatter)}"
}

/** 日期选择按钮文案：年月日，今天额外标注 */
private fun dialogDateText(date: LocalDate): String {
    val text = date.format(dialogDateFormatter)
    return if (date == LocalDate.now()) "$text（今天）" else text
}
