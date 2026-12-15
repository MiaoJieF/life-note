package com.local.lifebook.feature.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.local.lifebook.core.designsystem.theme.GlassCard
import com.local.lifebook.core.time.dayTitleText
import com.local.lifebook.core.time.shortText
import com.local.lifebook.core.util.MoneyFormatter
import com.local.lifebook.feature.home.domain.HomeAnniversaryItem
import com.local.lifebook.feature.home.domain.HomeHabitItem
import com.local.lifebook.feature.home.domain.HomeLedgerSummary
import com.local.lifebook.feature.home.domain.HomeReadingSummary
import com.local.lifebook.feature.home.domain.HomeTodoItem
import com.local.lifebook.feature.reading.component.BookCover
import com.local.lifebook.feature.todo.domain.TodoTimeRules
import com.local.lifebook.core.designsystem.feedback.tapFeedback

/**
 * 首页：问候与日期、六张聚合卡片、功能宫格。
 * 所有数字均来自本地数据库的实时 Flow，空模块展示引导文案而不是假数据。
 */
@Composable
fun HomeScreen(
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAnniversary: () -> Unit,
    onOpenTodo: () -> Unit,
    onOpenTodoItem: (Long) -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenDiary: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenWeight: () -> Unit,
    onOpenLedger: () -> Unit,
    onOpenHabit: () -> Unit,
    onOpenFocus: () -> Unit,
    onOpenReading: () -> Unit,
    onOpenBook: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (state.loading) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator()
        }
        return
    }
    val snapshot = state.snapshot
    var habitDetail by remember { mutableStateOf<HomeHabitItem?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            HomeHeader(
                greeting = state.greeting,
                dateText = state.today.dayTitleText() + (state.lunarText?.let { " · $it" } ?: ""),
                onOpenSearch = onOpenSearch,
                onOpenSettings = onOpenSettings,
            )
        }

        item { SectionTitle("今日概览") }

        item {
            TodoCard(
                todos = snapshot.todos,
                onToggle = viewModel::toggleTodo,
                onOpenTodo = onOpenTodo,
                onOpenTodoItem = onOpenTodoItem,
            )
        }

        item {
            HabitCard(
                habits = snapshot.habits,
                onToggle = viewModel::toggleHabit,
                onShowDetail = { habitDetail = it },
                onOpenHabit = onOpenHabit,
            )
        }

        item {
            Row(
                modifier = Modifier.height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AnniversaryCard(
                    item = snapshot.anniversary,
                    onOpen = onOpenAnniversary,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
                FocusCard(
                    minutes = snapshot.focus.minutes,
                    pomodoros = snapshot.focus.pomodoros,
                    onOpen = onOpenFocus,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }
        }

        item {
            LedgerCard(
                ledger = snapshot.ledger,
                todayEpochDay = state.today.toEpochDay(),
                onOpen = onOpenLedger,
            )
        }

        item {
            ReadingCard(
                reading = snapshot.reading,
                onOpenReading = onOpenReading,
                onOpenBook = onOpenBook,
            )
        }

        if (snapshot.isEmpty) {
            item {
                GuideCard(
                    onOpenTodo = onOpenTodo,
                    onOpenDiary = onOpenDiary,
                )
            }
        }

        item { SectionTitle("功能入口") }

        item {
            FeatureGrid(
                onOpenAnniversary = onOpenAnniversary,
                onOpenTodo = onOpenTodo,
                onOpenSchedule = onOpenSchedule,
                onOpenDiary = onOpenDiary,
                onOpenStats = onOpenStats,
                onOpenBackup = onOpenBackup,
                onOpenWeight = onOpenWeight,
            )
        }

        item { Spacer(modifier = Modifier.height(4.dp)) }
    }

    habitDetail?.let { item ->
        AlertDialog(
            modifier = Modifier.tapFeedback(),
            onDismissRequest = { habitDetail = null },
            title = { Text(item.habit.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("当前连续 ${item.currentStreak} 天")
                    Text("今日进度 ${item.todayCount} / ${item.dailyTarget}")
                }
            },
            confirmButton = {
                TextButton(onClick = { habitDetail = null }) { Text("知道了") }
            },
        )
    }
}

@Composable
private fun HomeHeader(
    greeting: String,
    dateText: String,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val tertiaryContainer = MaterialTheme.colorScheme.tertiaryContainer
    val headerBrush = remember(primaryContainer, tertiaryContainer) {
        Brush.linearGradient(listOf(primaryContainer, tertiaryContainer))
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(headerBrush)
            .padding(start = 20.dp, top = 18.dp, end = 10.dp, bottom = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "生活簿",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = greeting,
                modifier = Modifier.padding(top = 2.dp),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                text = dateText,
                modifier = Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f),
            )
        }
        IconButton(onClick = onOpenSearch) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = "全局搜索",
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        IconButton(onClick = onOpenSettings) {
            Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = "设置",
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
    )
}

/** 统一的首页卡片外壳：图标 + 标题 + 可选「查看全部」+ 内容。 */
@Composable
private fun HomeSectionCard(
    title: String,
    icon: ImageVector? = null,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val body: @Composable () -> Unit = {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (icon != null) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                }
                Text(
                    text = title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (actionText != null && onAction != null) {
                    TextButton(onClick = onAction) {
                        Text(actionText, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            content()
        }
    }
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        onClick = onClick,
    ) { body() }
}

@Composable
private fun EmptyHint(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun TodoCard(
    todos: List<HomeTodoItem>,
    onToggle: (HomeTodoItem) -> Unit,
    onOpenTodo: () -> Unit,
    onOpenTodoItem: (Long) -> Unit,
) {
    HomeSectionCard(
        title = "今日待办",
        icon = Icons.Filled.Checklist,
        actionText = "查看全部",
        onAction = onOpenTodo,
    ) {
        if (todos.isEmpty()) {
            EmptyHint("今天没有到期任务，点击「查看全部」添加一条。")
        } else {
            Column(modifier = Modifier.padding(top = 4.dp)) {
                todos.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenTodoItem(item.entity.id) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = false,
                            onCheckedChange = { onToggle(item) },
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.entity.title,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = (if (item.overdue) "已逾期 · " else "") +
                                    TodoTimeRules.dueText(item.entity.dueAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (item.overdue) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HabitCard(
    habits: List<HomeHabitItem>,
    onToggle: (HomeHabitItem) -> Unit,
    onShowDetail: (HomeHabitItem) -> Unit,
    onOpenHabit: () -> Unit,
) {
    HomeSectionCard(
        title = "今日习惯",
        icon = Icons.Filled.TrackChanges,
        actionText = "查看全部",
        onAction = onOpenHabit,
    ) {
        if (habits.isEmpty()) {
            EmptyHint("今天没有安排习惯，去习惯页新建一个吧。")
        } else {
            Column(modifier = Modifier.padding(top = 6.dp)) {
                habits.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = { onToggle(item) },
                                onLongClick = { onShowDetail(item) },
                            )
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    if (item.completedToday) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (item.completedToday) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "已完成",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp),
                                )
                            } else {
                                Text(
                                    text = "${item.todayCount}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 12.dp),
                        ) {
                            Text(
                                text = item.habit.name,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "今日 ${item.todayCount}/${item.dailyTarget} · 连续 ${item.currentStreak} 天",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = if (item.completedToday) "已完成" else "点击打卡",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (item.completedToday) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnniversaryCard(
    item: HomeAnniversaryItem?,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    HomeSectionCard(
        title = "纪念日",
        actionText = "全部",
        onAction = onOpen,
        modifier = modifier,
    ) {
        if (item == null) {
            EmptyHint("添加第一个纪念日，让重要日子被记住。")
        } else {
            Text(
                text = item.entity.title,
                modifier = Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (item.isToday) {
                Text(
                    text = "今天",
                    modifier = Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                Row(
                    modifier = Modifier.padding(top = 4.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    if (item.countUp) {
                        Text(
                            text = "已",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }
                    Text(
                        text = "${item.days}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = " 天",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                    if (!item.countUp) {
                        Text(
                            text = "后",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 6.dp, start = 2.dp),
                        )
                    }
                }
            }
            Text(
                text = item.date.shortText() + (item.lunarText?.let { " · $it" } ?: ""),
                modifier = Modifier.padding(top = 2.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FocusCard(
    minutes: Int,
    pomodoros: Int,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    HomeSectionCard(
        title = "今日专注",
        actionText = "去专注",
        onAction = onOpen,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(top = 8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = "$minutes",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = " 分钟",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        Text(
            text = if (pomodoros == 0) "还没有完成的番茄钟" else "完成 $pomodoros 个番茄钟",
            modifier = Modifier.padding(top = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LedgerCard(
    ledger: HomeLedgerSummary,
    todayEpochDay: Long,
    onOpen: () -> Unit,
) {
    HomeSectionCard(
        title = "今日收支",
        icon = Icons.Filled.AccountBalanceWallet,
        actionText = "去记账",
        onAction = onOpen,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            LedgerAmount(
                label = "支出",
                cents = ledger.expenseToday,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.weight(1f),
            )
            LedgerAmount(
                label = "收入",
                cents = ledger.incomeToday,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
        }

        val maxExpense = ledger.days.maxOfOrNull { it.expense } ?: 0L
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .padding(top = 12.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ledger.days.forEach { day ->
                val ratio = if (maxExpense <= 0L) 0f else day.expense.toFloat() / maxExpense
                val barHeight = (6 + 30 * ratio).dp
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(barHeight)
                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                        .background(
                            if (day.date.toEpochDay() == todayEpochDay) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                            },
                        ),
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ledger.days.forEach { day ->
                Text(
                    text = if (day.date.toEpochDay() == todayEpochDay) "今天" else "${day.date.dayOfMonth}",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun LedgerAmount(
    label: String,
    cents: Long,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = MoneyFormatter.format(cents),
            modifier = Modifier.padding(top = 2.dp),
            style = MaterialTheme.typography.titleMedium,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ReadingCard(
    reading: HomeReadingSummary?,
    onOpenReading: () -> Unit,
    onOpenBook: (Long) -> Unit,
) {
    HomeSectionCard(
        title = "在读的书",
        icon = Icons.Filled.AutoStories,
        actionText = "书架",
        onAction = onOpenReading,
        onClick = reading?.let { { onOpenBook(it.book.id) } },
    ) {
        if (reading == null) {
            EmptyHint("书架里还没有「在读」的书，去挑一本开始吧。")
        } else {
            Row(
                modifier = Modifier.padding(top = 10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                BookCover(
                    coverPath = reading.book.coverPath,
                    title = reading.book.title,
                    modifier = Modifier
                        .width(52.dp)
                        .height(72.dp),
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = reading.book.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (reading.book.author.isNotBlank()) {
                        Text(
                            text = reading.book.author,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val excerpt = reading.latestExcerpt
                    Text(
                        text = if (excerpt == null) {
                            "还没有摘录，读到喜欢的句子就记下来。"
                        } else {
                            excerpt.content.replace('\n', ' ').trim()
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun GuideCard(
    onOpenTodo: () -> Unit,
    onOpenDiary: () -> Unit,
) {
    HomeSectionCard(
        title = "从今天开始记录",
        icon = Icons.Filled.Celebration,
    ) {
        Text(
            text = "添加一条待办、一个习惯或一个纪念日，首页会自动汇总今天的安排。",
            modifier = Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(onClick = onOpenTodo) { Text("添加待办") }
            OutlinedButton(onClick = onOpenDiary) { Text("写日记") }
        }
    }
}

@Composable
private fun FeatureGrid(
    onOpenAnniversary: () -> Unit,
    onOpenTodo: () -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenDiary: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenWeight: () -> Unit,
) {
    // 四个入口一行，共两行；第八格留空保持栅格整齐，避免单个入口被拉宽
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HomeEntryCard(
                label = "纪念日",
                icon = Icons.Filled.Celebration,
                onClick = onOpenAnniversary,
                modifier = Modifier.weight(1f),
            )
            HomeEntryCard(
                label = "待办",
                icon = Icons.Filled.Checklist,
                onClick = onOpenTodo,
                modifier = Modifier.weight(1f),
            )
            HomeEntryCard(
                label = "日程",
                icon = Icons.Filled.CalendarMonth,
                onClick = onOpenSchedule,
                modifier = Modifier.weight(1f),
            )
            HomeEntryCard(
                label = "日记",
                icon = Icons.AutoMirrored.Filled.MenuBook,
                onClick = onOpenDiary,
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HomeEntryCard(
                label = "体重",
                icon = Icons.Filled.MonitorWeight,
                onClick = onOpenWeight,
                modifier = Modifier.weight(1f),
            )
            HomeEntryCard(
                label = "统计",
                icon = Icons.Filled.Insights,
                onClick = onOpenStats,
                modifier = Modifier.weight(1f),
            )
            HomeEntryCard(
                label = "备份",
                icon = Icons.Filled.CloudUpload,
                onClick = onOpenBackup,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun HomeEntryCard(
    label: String,
    icon: ImageVector,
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
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    modifier = Modifier.size(22.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
