package com.local.lifebook.feature.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.local.lifebook.core.designsystem.component.LifeCircleIconButton
import com.local.lifebook.core.designsystem.component.LifeSectionHeader
import com.local.lifebook.core.designsystem.icon.LifeBookIcons
import com.local.lifebook.core.designsystem.theme.GlassCard
import com.local.lifebook.core.designsystem.theme.LifeBookRadius
import com.local.lifebook.core.designsystem.theme.LifeBookSpacing
import com.local.lifebook.core.designsystem.theme.LocalGlassTokens
import com.local.lifebook.core.designsystem.theme.LocalLifeBookTokens
import com.local.lifebook.core.reminder.ReminderBannerCard
import com.local.lifebook.core.reminder.kindLabel
import com.local.lifebook.core.time.weekdayName
import com.local.lifebook.core.util.MoneyFormatter
import com.local.lifebook.feature.home.domain.HomeExcerptSummary
import com.local.lifebook.feature.home.domain.HomeHabitItem
import com.local.lifebook.feature.home.domain.HomeLayout
import com.local.lifebook.feature.home.domain.HomeLedgerSummary
import com.local.lifebook.feature.home.domain.HomeModule
import com.local.lifebook.feature.home.domain.HomeTodoItem
import com.local.lifebook.feature.todo.domain.TodoTimeRules
import kotlin.math.roundToInt

/**
 * 今日：把今天收进一屏。
 * 顶部问候 + 墨色进度主卡 + 今日待办 + 习惯横排 + 本月结余/最近摘录双卡；
 * 纪念日、专注、日程等低频工具收进「我的」。
 */
@Composable
fun HomeScreen(
    onOpenSearch: () -> Unit,
    onOpenTodo: () -> Unit,
    onOpenTodoItem: (Long) -> Unit,
    onOpenLedger: () -> Unit,
    onOpenHabit: () -> Unit,
    onOpenFocus: () -> Unit,
    onOpenReading: () -> Unit,
    onOpenExcerpt: (bookId: Long, excerptId: Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (state.loading) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val snapshot = state.snapshot
    val layout = state.layout
    val visibleModules = layout.visibleOrder
    var showLayoutSheet by remember { mutableStateOf(false) }

    val dateText = "${state.today.monthValue}月${state.today.dayOfMonth}日 · ${state.today.weekdayName()}" +
        (state.lunarText?.let { " · $it" } ?: "")

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = LifeBookSpacing.Screen,
            end = LifeBookSpacing.Screen,
            top = 8.dp,
            bottom = 96.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "today_header") {
            TodayHeader(
                dateText = dateText,
                greeting = state.greeting,
                onOpenSearch = onOpenSearch,
                onEditLayout = { showLayoutSheet = true },
            )
        }

        if (state.missed.isNotEmpty()) {
            item(key = "today_missed_banner") {
                val count = state.missed.size
                val first = state.missed.first()
                ReminderBannerCard(
                    title = if (count == 1) "有 1 条提醒期间未送达" else "有 $count 条提醒期间未送达",
                    description = if (count == 1) {
                        "可能是生活簿被清理或强行停止，之后的提醒已重新安排"
                    } else {
                        "${first.kindLabel}「${first.title}」等；之后的提醒已重新安排"
                    },
                    actionLabel = "知道了",
                    onClick = viewModel::dismissMissedReminders,
                )
            }
        }

        item(key = "today_hero") {
            TodayProgressCard(
                snapshot = snapshot,
                onOpenTodo = onOpenTodo,
                onOpenHabit = onOpenHabit,
                onOpenFocus = onOpenFocus,
            )
        }

        visibleModules.forEach { module ->
            when (module) {
                HomeModule.TODO -> item(key = "home_todo") {
                    TodayTodoSection(
                        todos = snapshot.todos,
                        remaining = (snapshot.todoTotal - snapshot.todoDone).coerceAtLeast(0),
                        onToggle = viewModel::toggleTodo,
                        onOpenTodo = onOpenTodo,
                        onOpenTodoItem = onOpenTodoItem,
                    )
                }

                HomeModule.HABIT -> item(key = "home_habit") {
                    TodayHabitSection(
                        habits = snapshot.habits,
                        onToggle = viewModel::toggleHabit,
                        onOpenHabit = onOpenHabit,
                    )
                }

                HomeModule.LEDGER, HomeModule.READING -> Unit
            }
        }

        // 本月结余与最近摘录并排展示；两者任一被隐藏时另一张占满整行
        val showLedger = HomeModule.LEDGER in visibleModules
        val showReading = HomeModule.READING in visibleModules
        if (showLedger || showReading) {
            item(key = "today_bottom_cards") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (showLedger) {
                        LedgerOverviewCard(
                            ledger = snapshot.ledger,
                            onClick = onOpenLedger,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    }
                    if (showReading) {
                        RecentExcerptCard(
                            recent = snapshot.recentExcerpt,
                            onOpenExcerpt = onOpenExcerpt,
                            onOpenReading = onOpenReading,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        )
                    }
                }
            }
        }

        if (visibleModules.isEmpty()) {
            item(key = "today_all_hidden") {
                Text(
                    text = "模块已全部隐藏，点右上角滑杆重新显示",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }

    if (showLayoutSheet) {
        HomeLayoutSheet(
            layout = layout,
            onMove = viewModel::moveHomeModule,
            onVisibleChange = viewModel::setHomeModuleVisible,
            onReset = viewModel::resetHomeLayout,
            onDismiss = { showLayoutSheet = false },
        )
    }
}

@Composable
private fun TodayHeader(
    dateText: String,
    greeting: String,
    onOpenSearch: () -> Unit,
    onEditLayout: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = dateText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = if (greeting.isNotBlank()) "$greeting，慢慢来" else "慢慢来",
                modifier = Modifier.padding(top = 2.dp),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 26.sp,
                    lineHeight = 34.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LifeCircleIconButton(
                icon = Icons.Filled.Search,
                contentDescription = "搜索",
                onClick = onOpenSearch,
            )
            LifeCircleIconButton(
                icon = Icons.Rounded.Tune,
                contentDescription = "编辑今日页",
                onClick = onEditLayout,
            )
        }
    }
}

@Composable
private fun TodayProgressCard(
    snapshot: com.local.lifebook.feature.home.domain.HomeSnapshot,
    onOpenTodo: () -> Unit,
    onOpenHabit: () -> Unit,
    onOpenFocus: () -> Unit,
) {
    val tokens = LocalLifeBookTokens.current
    val todoDone = snapshot.todoDone
    val todoTotal = snapshot.todoTotal
    val habitDone = snapshot.habits.count { it.completedToday }
    val habitTotal = snapshot.habits.size
    val remainingTodos = (todoTotal - todoDone).coerceAtLeast(0)
    val totalSteps = todoTotal + habitTotal
    val doneSteps = todoDone + habitDone
    val progress = when {
        totalSteps > 0 -> (doneSteps.toFloat() / totalSteps).coerceIn(0f, 1f)
        snapshot.focus.minutes > 0 -> 1f
        else -> 0f
    }
    val percent = (progress * 100).roundToInt()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(LifeBookRadius.Hero))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        tokens.heroSurface,
                        lerp(tokens.heroSurface, Color.Black, 0.24f),
                    ),
                ),
            )
            .padding(20.dp),
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "今日进度",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.heroMuted,
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(LifeBookRadius.Pill))
                        .background(Color.White.copy(alpha = 0.10f))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = if (remainingTodos > 0) "还有 $remainingTodos 件待办" else "待办已清空",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = tokens.onHeroSurface.copy(alpha = 0.82f),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (remainingTodos > 0) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "$remainingTodos",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 38.sp,
                                    lineHeight = 42.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = tokens.onHeroSurface,
                            )
                            Text(
                                text = " 件小事，慢慢完成",
                                modifier = Modifier.padding(bottom = 4.dp, start = 2.dp),
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                color = tokens.heroMuted,
                            )
                        }
                    } else {
                        Text(
                            text = if (totalSteps == 0) "今天，慢慢来" else "今天的小事，都完成了",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = tokens.onHeroSurface,
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        HeroMetric(
                            value = "$todoDone/$todoTotal",
                            label = "待办",
                            onClick = onOpenTodo,
                        )
                        HeroMetric(
                            value = "$habitDone/$habitTotal",
                            label = "习惯",
                            onClick = onOpenHabit,
                        )
                        HeroMetric(
                            value = "${snapshot.focus.minutes}",
                            label = "分钟专注",
                            onClick = onOpenFocus,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                ProgressRing(
                    progress = progress,
                    percent = percent,
                )
            }
        }
    }
}

@Composable
private fun HeroMetric(
    value: String,
    label: String,
    onClick: () -> Unit,
) {
    val tokens = LocalLifeBookTokens.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = tokens.onHeroSurface,
        )
        Text(
            text = " $label",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = tokens.heroMuted,
        )
    }
}

@Composable
private fun ProgressRing(
    progress: Float,
    percent: Int,
) {
    val tokens = LocalLifeBookTokens.current
    Box(
        modifier = Modifier.size(82.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 6.dp.toPx()
            drawArc(
                color = tokens.heroTrack,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
            if (progress > 0f) {
                drawArc(
                    color = tokens.heroAccent,
                    startAngle = -90f,
                    sweepAngle = 360f * progress,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$percent%",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 18.sp,
                    lineHeight = 21.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = tokens.onHeroSurface,
            )
            Text(
                text = "今日",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = tokens.heroMuted,
            )
        }
    }
}

@Composable
private fun TodayTodoSection(
    todos: List<HomeTodoItem>,
    remaining: Int,
    onToggle: (HomeTodoItem) -> Unit,
    onOpenTodo: () -> Unit,
    onOpenTodoItem: (Long) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LifeSectionHeader(
            title = "今日待办",
            actionText = "全部 $remaining",
            onAction = onOpenTodo,
        )
        if (todos.isEmpty()) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(LifeBookRadius.Card),
                onClick = onOpenTodo,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            ) {
                Text(
                    text = "今天没有到期的待办 · 去添加",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(LifeBookRadius.Card),
            ) {
                todos.forEachIndexed { index, item ->
                    TodayTodoRow(
                        item = item,
                        onToggle = { onToggle(item) },
                        onClick = { onOpenTodoItem(item.entity.id) },
                    )
                    if (index != todos.lastIndex) {
                        androidx.compose.material3.HorizontalDivider(
                            modifier = Modifier.padding(start = 50.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayTodoRow(
    item: HomeTodoItem,
    onToggle: () -> Unit,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .clickable(onClick = onToggle),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .border(
                        width = 1.6.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                        shape = CircleShape,
                    ),
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 2.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onClick),
        ) {
            Text(
                text = item.entity.title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val dueText = TodoTimeRules.dueText(item.entity.dueAt)
            Text(
                text = if (item.overdue) "已逾期 · $dueText" else dueText,
                modifier = Modifier.padding(top = 2.dp),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                color = if (item.overdue) Color(0xFFB5684B) else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .padding(start = 8.dp)
                .clip(RoundedCornerShape(LifeBookRadius.Pill))
                .background(
                    if (item.overdue) {
                        Color(0xFFB5684B).copy(alpha = 0.12f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    },
                )
                .padding(horizontal = 9.dp, vertical = 4.dp),
        ) {
            Text(
                text = if (item.overdue) "逾期" else "待办",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = if (item.overdue) Color(0xFFB5684B) else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TodayHabitSection(
    habits: List<HomeHabitItem>,
    onToggle: (HomeHabitItem) -> Unit,
    onOpenHabit: () -> Unit,
) {
    val completed = habits.count { it.completedToday }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LifeSectionHeader(
            title = "习惯打卡",
            actionText = "$completed / ${habits.size} 已完成",
            onAction = onOpenHabit,
        )
        if (habits.isEmpty()) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(LifeBookRadius.Card),
                onClick = onOpenHabit,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            ) {
                Text(
                    text = "今天没有排期的习惯 · 去添加",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(LifeBookRadius.Card),
            ) {
                if (habits.size <= 5) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.Top,
                    ) {
                        habits.forEachIndexed { index, item ->
                            TodayHabitItem(
                                item = item,
                                paletteIndex = index,
                                onToggle = { onToggle(item) },
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        habits.forEachIndexed { index, item ->
                            TodayHabitItem(
                                item = item,
                                paletteIndex = index,
                                onToggle = { onToggle(item) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayHabitItem(
    item: HomeHabitItem,
    paletteIndex: Int,
    onToggle: () -> Unit,
) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val palette = HabitBubblePalette[paletteIndex % HabitBubblePalette.size]
    val bubbleColor = when {
        item.completedToday -> MaterialTheme.colorScheme.primary
        dark -> palette.ink.copy(alpha = 0.24f)
        else -> palette.soft
    }
    val iconTint = when {
        item.completedToday -> MaterialTheme.colorScheme.onPrimary
        dark -> lerp(palette.ink, Color.White, 0.35f)
        else -> palette.ink
    }
    val label = if (item.dailyTarget > 1) {
        "${item.habit.name} ${item.todayCount}/${item.dailyTarget}"
    } else {
        item.habit.name
    }
    Column(
        modifier = Modifier
            .width(60.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onToggle)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(bubbleColor),
            contentAlignment = Alignment.Center,
        ) {
            if (item.completedToday) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "已完成",
                    tint = iconTint,
                    modifier = Modifier.size(21.dp),
                )
            } else {
                val icon = LifeBookIcons.habitIcon(item.habit.icon)
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp),
                    )
                } else {
                    Text(
                        text = item.habit.name.take(1),
                        style = MaterialTheme.typography.labelLarge,
                        color = iconTint,
                    )
                }
            }
        }
        Text(
            text = label,
            modifier = Modifier
                .padding(top = 7.dp)
                .height(28.dp)
                .fillMaxWidth(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                lineHeight = 13.sp,
                fontWeight = if (item.completedToday) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun LedgerOverviewCard(
    ledger: HomeLedgerSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "本月结余",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFF3EADF)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccountBalanceWallet,
                        contentDescription = null,
                        tint = Color(0xFF9A785A),
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
            Text(
                text = MoneyFormatter.formatShort(ledger.monthBalance),
                modifier = Modifier.padding(top = 6.dp),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "支出 ${MoneyFormatter.formatShort(ledger.monthExpense)} · 收入 ${
                    MoneyFormatter.formatShort(ledger.monthIncome)
                }",
                modifier = Modifier.padding(top = 5.dp),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 14.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RecentExcerptCard(
    recent: HomeExcerptSummary?,
    onOpenExcerpt: (bookId: Long, excerptId: Long) -> Unit,
    onOpenReading: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        onClick = {
            if (recent != null) {
                onOpenExcerpt(recent.excerpt.bookId, recent.excerpt.id)
            } else {
                onOpenReading()
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "最近摘录",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "“",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 24.sp,
                        lineHeight = 20.sp,
                        fontFamily = FontFamily.Serif,
                    ),
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
            if (recent == null) {
                Text(
                    text = "还没有摘录",
                    modifier = Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "记下第一句好句子",
                    modifier = Modifier.padding(top = 3.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    text = "“${recent.excerpt.content.take(46)}”",
                    modifier = Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = FontFamily.Serif,
                        lineHeight = 21.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "《${recent.bookTitle}》 · ${
                        RelativeTimeText.format(recent.excerpt.createdAt)
                    }",
                    modifier = Modifier.padding(top = 7.dp),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** 摘录卡片的相对时间：刚刚 / N 分钟前 / N 小时前 / N 天前 / 月-日。 */
object RelativeTimeText {
    fun format(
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
                val date = java.time.Instant.ofEpochMilli(epochMillis)
                    .atZone(java.time.ZoneId.systemDefault())
                    .toLocalDate()
                "${date.monthValue}月${date.dayOfMonth}日"
            }
        }
    }
}

private data class BubbleTone(val soft: Color, val ink: Color)

private val HabitBubblePalette = listOf(
    BubbleTone(Color(0xFFE7F0F4), Color(0xFF4F6F85)),
    BubbleTone(Color(0xFFF5EEE5), Color(0xFF9A785A)),
    BubbleTone(Color(0xFFEAF1EC), Color(0xFF527A64)),
    BubbleTone(Color(0xFFF3ECE7), Color(0xFF8A6A58)),
    BubbleTone(Color(0xFFEDF0EC), Color(0xFF687A68)),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeLayoutSheet(
    layout: HomeLayout,
    onMove: (HomeModule, Int) -> Unit,
    onVisibleChange: (HomeModule, Boolean) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val tokens = LocalGlassTokens.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = tokens.sheetContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
                .navigationBarsPadding(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "编辑今日页",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "上下调整顺序，开关控制是否显示；今日进度卡始终保留",
                        modifier = Modifier.padding(top = 2.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onDismiss) { Text("完成") }
            }

            Spacer(modifier = Modifier.height(8.dp))

            layout.order.forEachIndexed { index, module ->
                val visible = module !in layout.hidden
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f))
                        .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DragHandle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                            alpha = if (visible) 0.8f else 0.35f,
                        ),
                        modifier = Modifier.size(18.dp),
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 8.dp),
                    ) {
                        Text(
                            text = module.title,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = if (visible) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = module.description,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        onClick = { onMove(module, -1) },
                        enabled = index > 0,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowUpward,
                            contentDescription = "上移${module.title}",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = { onMove(module, 1) },
                        enabled = index < layout.order.lastIndex,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowDownward,
                            contentDescription = "下移${module.title}",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Switch(
                        checked = visible,
                        onCheckedChange = { onVisibleChange(module, it) },
                    )
                }
            }

            TextButton(
                onClick = onReset,
                modifier = Modifier.padding(top = 8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("恢复默认布局")
            }
        }
    }
}