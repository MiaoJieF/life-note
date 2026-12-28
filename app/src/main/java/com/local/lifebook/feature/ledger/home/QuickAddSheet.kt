package com.local.lifebook.feature.ledger.home

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import com.local.lifebook.core.designsystem.component.SegmentedTabs
import com.local.lifebook.core.designsystem.component.TonalChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.local.lifebook.core.database.entity.AccountEntity
import com.local.lifebook.core.database.entity.CategoryEntity
import com.local.lifebook.core.designsystem.motion.pressScale
import com.local.lifebook.core.model.TransactionKind
import com.local.lifebook.core.time.shortText
import com.local.lifebook.core.time.toEpochMillis
import com.local.lifebook.core.time.weekdayName
import com.local.lifebook.core.util.MoneyFormatter
import com.local.lifebook.feature.ledger.NewTransaction
import com.local.lifebook.feature.ledger.component.CategoryAvatar
import com.local.lifebook.feature.ledger.component.CategoryPalette
import com.local.lifebook.feature.ledger.component.LedgerColors
import com.local.lifebook.feature.ledger.component.LedgerDropdown
import com.local.lifebook.feature.ledger.component.categoryColorOf
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import com.local.lifebook.core.designsystem.feedback.tapFeedback

/**
 * 快捷记账面板：方向 + 金额 + 分类三步即可保存，
 * 日期、账户、备注都有合理默认值，不强制填写。
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickAddSheet(
    accounts: List<AccountEntity>,
    expenseCategories: List<CategoryEntity>,
    incomeCategories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onCreateCategory: (String, Int, TransactionKind, (Long) -> Unit) -> Unit,
    /** 第二个参数为 true 表示保留面板继续记账（再记） */
    onSave: (NewTransaction, Boolean) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var kind by rememberSaveable { mutableStateOf(TransactionKind.EXPENSE) }
    var expression by rememberSaveable { mutableStateOf("") }
    var categoryId by rememberSaveable { mutableStateOf<Long?>(null) }
    var accountId by rememberSaveable { mutableStateOf(accounts.firstOrNull()?.id) }
    // 首次进入时账户可能仍在异步加载，加载完成后自动选中默认账户
    LaunchedEffect(accounts) {
        if (accountId == null) accountId = accounts.firstOrNull()?.id
    }
    var note by rememberSaveable { mutableStateOf("") }
    var dateIso by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showCustomCategory by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(kind) { categoryId = null }

    val categories = if (kind == TransactionKind.EXPENSE) expenseCategories else incomeCategories
    val parents = categories.filter { it.parentId == null }
    // 未选分类时不能匹配子分类，否则会误把全部分类当成子分类展示，选中后该行消失导致面板跳动。
    val children = categoryId?.let { id -> categories.filter { it.parentId == id } }.orEmpty()
    val cents = MoneyFormatter.parseExpressionToCents(expression) ?: 0L
    val canSave = cents > 0L && accountId != null
    val amountColor = if (kind == TransactionKind.EXPENSE) LedgerColors.Expense else LedgerColors.Income

    // 「完成」关闭面板；「再记」保留面板并清空金额与备注，方便连续录入
    val saveTransaction: (Boolean) -> Unit = { keepOpen ->
        val account = accountId
        if (cents > 0L && account != null) {
            onSave(
                NewTransaction(
                    kind = kind,
                    amount = cents,
                    categoryId = categoryId,
                    accountId = account,
                    occurredAt = LocalDate.parse(dateIso).toEpochMillis(),
                    note = note,
                ),
                keepOpen,
            )
            if (keepOpen) {
                expression = ""
                note = ""
            }
        }
    }

    // 记账弹窗使用完全不透明的表面色，避免透出底下的账单列表
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .tapFeedback()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "快捷记账",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                )
                SegmentedTabs(
                    options = listOf("支出", "收入"),
                    selectedIndex = if (kind == TransactionKind.EXPENSE) 0 else 1,
                    onSelect = { index ->
                        kind = if (index == 0) TransactionKind.EXPENSE else TransactionKind.INCOME
                    },
                    modifier = Modifier.width(148.dp),
                    dense = true,
                )
            }

            Text(
                text = "¥ ${expression.ifEmpty { "0" }}",
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.titleLarge,
                color = amountColor,
                textAlign = TextAlign.End,
            )

            // 分类网格不设固定高度，显示全部自定义分类；数量多时随面板整体滚动。
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val cellSpacing = 4.dp
                // 格子宽度按像素向下取整：4 格加 3 个间隙必须严格不超过可用宽度，
                // 否则在 3.5 这类非整数倍密度下，每格取整后的累计宽度会多出 1~2px，FlowRow 会把每行挤成 3 个。
                val density = LocalDensity.current
                val spacingPx = with(density) { cellSpacing.roundToPx() }
                val cellWidthPx = (constraints.maxWidth - spacingPx * 3) / 4
                val cellWidth = with(density) { cellWidthPx.toDp() }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(cellSpacing),
                    verticalArrangement = Arrangement.spacedBy(cellSpacing),
                ) {
                    parents.forEach { category ->
                        CategoryCell(
                            category = category,
                            selected = category.id == categoryId,
                            onClick = { categoryId = category.id },
                            modifier = Modifier.width(cellWidth),
                        )
                    }
                    AddCategoryCell(
                        modifier = Modifier.width(cellWidth),
                        onClick = { showCustomCategory = true },
                    )
                }
            }

            if (children.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(children, key = { it.id }) { child ->
                        TonalChip(
                            label = child.name,
                            selected = child.id == categoryId,
                            onClick = {
                                categoryId = child.id
                            },
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = {
                    showDatePicker = true
                }) {
                    Icon(Icons.Filled.DateRange, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(text = LocalDate.parse(dateIso).let { "${it.shortText()} ${it.weekdayName()}" })
                }
                Spacer(Modifier.width(8.dp))
                LedgerDropdown(
                    selectedText = accounts.firstOrNull { it.id == accountId }?.name ?: "选择账户",
                    options = accounts.map { it.id to it.name },
                    onSelect = { id -> if (id != null) accountId = id },
                )
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("备注（可选）") },
                singleLine = true,
            )

            LedgerKeypad(
                canSave = canSave,
                onKey = { key -> expression = appendAmountKey(expression, key) },
                onSaveAndContinue = { saveTransaction(true) },
                onDone = { saveTransaction(false) },
            )
        }
    }

    if (showCustomCategory) {
        CustomCategoryDialog(
            kind = kind,
            onDismiss = { showCustomCategory = false },
            onCreate = { name, color ->
                onCreateCategory(name, color, kind) { id -> categoryId = id }
                showCustomCategory = false
            },
        )
    }

    if (showDatePicker) {
        val initial = LocalDate.parse(dateIso)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initial)
        DatePickerDialog(
            modifier = Modifier.tapFeedback(),
            onDismissRequest = { showDatePicker = false },
            colors = androidx.compose.material3.DatePickerDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surface,
            ),
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        dateIso = Instant.ofEpochMilli(millis)
                            .atZone(ZoneOffset.UTC)
                            .toLocalDate()
                            .toString()
                    }
                    showDatePicker = false
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDatePicker = false
                }) { Text("取消") }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun CategoryCell(
    category: CategoryEntity,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val color = categoryColorOf(category, category.id)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) color.copy(alpha = 0.16f) else Color.Transparent)
            .clickable {
                onClick()
            }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        CategoryAvatar(name = category.name, color = color, size = 36.dp)
        Text(
            text = category.name,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 分类网格末尾的「自定义」入口，用于快捷新建分类。 */
@Composable
private fun AddCategoryCell(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable {
                onClick()
            }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = "新建分类",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            text = "自定义",
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
        )
    }
}

/** 新建分类对话框：只填名称和颜色，直接作为当前方向的一级分类。 */
@Composable
private fun CustomCategoryDialog(
    kind: TransactionKind,
    onDismiss: () -> Unit,
    onCreate: (String, Int) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var color by remember { mutableStateOf(CategoryPalette.first()) }
    AlertDialog(
        modifier = Modifier.tapFeedback(),
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(if (kind == TransactionKind.EXPENSE) "新建支出分类" else "新建收入分类") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("分类名称") },
                    singleLine = true,
                )
                Text(text = "颜色", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CategoryPalette.forEach { argb ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .then(
                                    if (argb == color) {
                                        Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    } else {
                                        Modifier
                                    },
                                )
                                .clickable {
                                    color = argb
                                },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onCreate(name.trim(), color)
                },
                enabled = name.isNotBlank(),
            ) { Text("创建") }
        },
        dismissButton = {
            TextButton(onClick = {
                onDismiss()
            }) { Text("取消") }
        },
    )
}

/** 金额输入：数字、小数点、加减号与退格；合法算式交给 MoneyFormatter 解析。 */
private fun appendAmountKey(current: String, key: String): String = when (key) {
    "⌫" -> current.dropLast(1)
    "+", "-" -> when {
        current.isEmpty() -> current
        current.last() == '+' || current.last() == '-' -> current.dropLast(1) + key
        else -> current + key
    }

    "." -> {
        val segment = current.takeLastWhile { it.isDigit() || it == '.' }
        when {
            segment.contains('.') -> current
            segment.isEmpty() -> current + "0."
            else -> current + "."
        }
    }

    else -> {
        val segment = current.takeLastWhile { it.isDigit() || it == '.' }
        val decimals = if (segment.contains('.')) segment.substringAfter('.').length else 0
        when {
            decimals >= 2 -> current
            !segment.contains('.') && segment.length >= 8 -> current
            segment == "0" -> current.dropLast(1) + key
            else -> current + key
        }
    }
}

/** 通用键盘键：浅色圆角块，按下轻微缩放，禁用时文字变淡。 */
@Composable
private fun KeypadKey(
    modifier: Modifier = Modifier,
    background: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    enabled: Boolean = true,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .pressScale(interactionSource)
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (enabled) background else MaterialTheme.colorScheme.surfaceContainerHighest,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled,
                onClick = {
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}

/** 数字与运算符键。 */
@Composable
private fun NumberKey(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    KeypadKey(modifier = modifier, onClick = onClick) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/**
 * 记账键盘：4 列布局，最右一列是退格与加减，
 * 最后一行是再记、0、小数点与完成。
 */
@Composable
private fun LedgerKeypad(
    canSave: Boolean,
    onKey: (String) -> Unit,
    onSaveAndContinue: () -> Unit,
    onDone: () -> Unit,
) {
    val keyHeight = 52.dp
    val spacing = 8.dp
    val keyColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing),
        ) {
            NumberKey("1", Modifier.weight(1f).height(keyHeight)) { onKey("1") }
            NumberKey("2", Modifier.weight(1f).height(keyHeight)) { onKey("2") }
            NumberKey("3", Modifier.weight(1f).height(keyHeight)) { onKey("3") }
            KeypadKey(
                modifier = Modifier.weight(1f).height(keyHeight),
                background = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                onClick = { onKey("⌫") },
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                    contentDescription = "退格",
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing),
        ) {
            NumberKey("4", Modifier.weight(1f).height(keyHeight)) { onKey("4") }
            NumberKey("5", Modifier.weight(1f).height(keyHeight)) { onKey("5") }
            NumberKey("6", Modifier.weight(1f).height(keyHeight)) { onKey("6") }
            NumberKey("+", Modifier.weight(1f).height(keyHeight)) { onKey("+") }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing),
        ) {
            NumberKey("7", Modifier.weight(1f).height(keyHeight)) { onKey("7") }
            NumberKey("8", Modifier.weight(1f).height(keyHeight)) { onKey("8") }
            NumberKey("9", Modifier.weight(1f).height(keyHeight)) { onKey("9") }
            NumberKey("-", Modifier.weight(1f).height(keyHeight)) { onKey("-") }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing),
        ) {
            KeypadKey(
                modifier = Modifier.weight(1f).height(keyHeight),
                contentColor = if (canSave) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    mutedColor
                },
                enabled = canSave,
                onClick = onSaveAndContinue,
            ) {
                Text(text = "再记", style = MaterialTheme.typography.titleMedium)
            }
            NumberKey("0", Modifier.weight(1f).height(keyHeight)) { onKey("0") }
            NumberKey(".", Modifier.weight(1f).height(keyHeight)) { onKey(".") }
            KeypadKey(
                modifier = Modifier.weight(1f).height(keyHeight),
                background = if (canSave) MaterialTheme.colorScheme.primary else keyColor,
                contentColor = if (canSave) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    mutedColor
                },
                enabled = canSave,
                onClick = onDone,
            ) {
                Text(text = "完成", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
