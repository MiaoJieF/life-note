package com.local.lifebook.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.local.lifebook.core.designsystem.motion.MotionTokens
import com.local.lifebook.core.designsystem.motion.pressScale
import com.local.lifebook.core.designsystem.feedback.tapFeedback
import com.local.lifebook.core.designsystem.theme.AppBackground
import com.local.lifebook.core.designsystem.theme.LocalGlassTokens
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import com.local.lifebook.feature.anniversary.AnniversaryScreen
import com.local.lifebook.feature.anniversary.edit.AnniversaryEditScreen
import com.local.lifebook.feature.backup.BackupScreen
import com.local.lifebook.feature.capture.QuickCaptureSheet
import com.local.lifebook.feature.diary.DiaryScreen
import com.local.lifebook.feature.diary.edit.DiaryEditScreen
import com.local.lifebook.feature.focus.FocusMiniTimerBar
import com.local.lifebook.feature.focus.FocusMiniViewModel
import com.local.lifebook.feature.focus.FocusScreen
import com.local.lifebook.feature.habit.HabitScreen
import com.local.lifebook.feature.habit.edit.HabitEditScreen
import com.local.lifebook.feature.habit.stats.HabitStatsScreen
import com.local.lifebook.feature.home.HomeScreen
import com.local.lifebook.feature.ledger.LedgerScreen
import com.local.lifebook.feature.me.MeScreen
import com.local.lifebook.feature.reading.ReadingScreen
import com.local.lifebook.feature.reading.book.BookDetailScreen
import com.local.lifebook.feature.reading.book.BookEditScreen
import com.local.lifebook.feature.reading.book.SourceManageScreen
import com.local.lifebook.feature.reading.excerpt.ExcerptEditScreen
import com.local.lifebook.feature.schedule.ScheduleScreen
import com.local.lifebook.feature.schedule.edit.ScheduleEditScreen
import com.local.lifebook.feature.search.GlobalSearchScreen
import com.local.lifebook.feature.search.domain.SearchTarget
import com.local.lifebook.feature.settings.SettingsScreen
import com.local.lifebook.feature.stats.StatsScreen
import com.local.lifebook.feature.weight.WeightScreen
import com.local.lifebook.feature.todo.TodoScreen
import com.local.lifebook.feature.todo.edit.TodoEditScreen

/**
 * 应用骨架：底部 5 个固定 Tab + 一个 NavHost。
 * 一级页面之间切换时保存并恢复各自的滚动位置与状态。
 */
@Composable
fun LifeBookApp(
    startDestination: Any = HomeRoute,
    navController: NavHostController = rememberNavController(),
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    // 只有一级 Tab 显示底部导航；二级页面（搜索、设置、详情、编辑）全屏展示
    val isTopLevel = currentDestination?.hierarchy?.any { destination ->
        TopLevelDestination.entries.any { destination.hasRoute(it.route::class) }
    } == true
    val currentTopLevel = TopLevelDestination.entries.firstOrNull { destination ->
        currentDestination?.hierarchy?.any { it.hasRoute(destination.route::class) } == true
    }
    val isFocus = currentDestination?.hierarchy?.any { it.hasRoute(FocusRoute::class) } == true
    val focusTimer by hiltViewModel<FocusMiniViewModel>().timer.collectAsStateWithLifecycle()
    var quickCaptureVisible by rememberSaveable { mutableStateOf(false) }
    // 全局＋在记账页的「直达记一笔」请求计数，递增一次消费一次
    var ledgerQuickAddRequest by rememberSaveable { mutableIntStateOf(0) }
    val hazeState = rememberHazeState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .tapFeedback(),
    ) {
        // 渐变背景与页面内容共同作为模糊源，底部导航在其上做真实高斯模糊
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(hazeState),
        ) {
            if (isFocus) {
                // 沉浸专注页使用独立深墨底，连状态栏区域一起铺满，避免浅色主题漏白边
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF171B1C)),
                )
            } else {
                AppBackground()
            }
            Scaffold(
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onBackground,
                bottomBar = {
                    if (isTopLevel) {
                        // 悬浮导航栏不占布局空间，这里预留同等高度避免内容被遮挡
                        Spacer(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .height(GlassNavHeight + GlassNavBottomGap),
                        )
                    }
                },
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = startDestination,
                    // 外层已按系统栏留出内边距，消费掉对应 inset，
                    // 避免二级页面的 Scaffold / TopAppBar 再叠加一次导致标题整体偏低
                    modifier = Modifier
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding),
                    // 默认 700ms 转场偏拖沓，改用短促淡入淡出；时长统一走 MotionTokens
                    enterTransition = { fadeIn(animationSpec = tween(MotionTokens.BaseMillis)) },
                    exitTransition = { fadeOut(animationSpec = tween(MotionTokens.FastMillis)) },
                    popEnterTransition = { fadeIn(animationSpec = tween(MotionTokens.BaseMillis)) },
                    popExitTransition = { fadeOut(animationSpec = tween(MotionTokens.FastMillis)) },
                ) {
                    composable<HomeRoute> {
                        HomeScreen(
                            onOpenSearch = { navController.navigate(SearchRoute) },
                            onOpenTodo = { navController.navigate(TodoRoute) },
                            onOpenTodoItem = { id -> navController.navigate(TodoEditRoute(todoId = id)) },
                            onOpenLedger = { navController.navigateToTopLevel(LedgerRoute) },
                            onOpenHabit = { navController.navigateToTopLevel(HabitRoute) },
                            onOpenFocus = { navController.navigate(FocusRoute) },
                            onOpenReading = { navController.navigateToTopLevel(ReadingRoute) },
                            onOpenExcerpt = { bookId, excerptId ->
                                navController.navigate(ReadingExcerptEditRoute(bookId, excerptId))
                            },
                        )
                    }
                    composable<MeRoute> {
                        MeScreen(
                            onOpenTodo = { navController.navigate(TodoRoute) },
                            onOpenSchedule = { navController.navigate(ScheduleRoute) },
                            onOpenAnniversary = { navController.navigate(AnniversaryRoute) },
                            onOpenDiary = { navController.navigate(DiaryRoute) },
                            onOpenWeight = { navController.navigate(WeightRoute) },
                            onOpenFocus = { navController.navigate(FocusRoute) },
                            onOpenStats = { navController.navigate(StatsRoute) },
                            onOpenBackup = { navController.navigate(BackupRoute) },
                            onOpenSettings = { navController.navigate(SettingsRoute) },
                        )
                    }
                    composable<SearchRoute> {
                        GlobalSearchScreen(
                            onBack = { navController.navigateUp() },
                            onOpenTarget = { target -> navController.navigateToSearchTarget(target) },
                        )
                    }
                    composable<SettingsRoute> {
                        SettingsScreen(
                            onBack = { navController.navigateUp() },
                            onOpenBackup = { navController.navigate(BackupRoute) },
                            onOpenStats = { navController.navigate(StatsRoute) },
                        )
                    }
                    composable<BackupRoute> {
                        BackupScreen(onBack = { navController.navigateUp() })
                    }
                    composable<StatsRoute> {
                        StatsScreen(onBack = { navController.navigateUp() })
                    }
                    composable<WeightRoute> {
                        WeightScreen(onBack = { navController.navigateUp() })
                    }
                    composable<LedgerRoute> { LedgerScreen(quickAddRequest = ledgerQuickAddRequest) }
                    composable<HabitRoute> {
                        HabitScreen(
                            onAdd = { navController.navigate(HabitEditRoute()) },
                            onEdit = { id -> navController.navigate(HabitEditRoute(id)) },
                            onStats = { id -> navController.navigate(HabitStatsRoute(id)) },
                        )
                    }
                    composable<FocusRoute> {
                        FocusScreen(onBack = { navController.navigateUp() })
                    }
                    composable<ReadingRoute> {
                        ReadingScreen(
                            onOpenBook = { bookId -> navController.navigate(ReadingBookRoute(bookId)) },
                            onAddExcerpt = { navController.navigate(ReadingExcerptEditRoute()) },
                            onEditExcerpt = { excerptId ->
                                navController.navigate(ReadingExcerptEditRoute(excerptId = excerptId))
                            },
                            onOpenSearch = { navController.navigate(SearchRoute) },
                            onManageSources = { navController.navigate(ReadingSourcesRoute) },
                        )
                    }
                    composable<ReadingSourcesRoute> {
                        SourceManageScreen(onBack = { navController.navigateUp() })
                    }
                    composable<ReadingBookRoute> { entry ->
                        val route = entry.toRoute<ReadingBookRoute>()
                        BookDetailScreen(
                            onBack = { navController.navigateUp() },
                            onEditBook = { navController.navigate(ReadingBookEditRoute(route.bookId)) },
                            onAddExcerpt = { navController.navigate(ReadingExcerptEditRoute(route.bookId)) },
                            onEditExcerpt = { excerptId ->
                                navController.navigate(ReadingExcerptEditRoute(route.bookId, excerptId))
                            },
                        )
                    }
                    composable<ReadingBookEditRoute> {
                        BookEditScreen(
                            onBack = { navController.navigateUp() },
                            onDeleted = { navController.popBackStack(ReadingRoute, inclusive = false) },
                        )
                    }
                    composable<ReadingExcerptEditRoute> {
                        ExcerptEditScreen(onBack = { navController.navigateUp() })
                    }
                    composable<AnniversaryRoute> {
                        AnniversaryScreen(
                            onBack = { navController.navigateUp() },
                            onAdd = { navController.navigate(AnniversaryEditRoute()) },
                            onEdit = { id -> navController.navigate(AnniversaryEditRoute(id)) },
                        )
                    }
                    composable<AnniversaryEditRoute> {
                        AnniversaryEditScreen(onBack = { navController.navigateUp() })
                    }
                    composable<HabitEditRoute> {
                        HabitEditScreen(onBack = { navController.navigateUp() })
                    }
                    composable<HabitStatsRoute> {
                        HabitStatsScreen(onBack = { navController.navigateUp() })
                    }
                    composable<TodoRoute> {
                        TodoScreen(
                            onBack = { navController.navigateUp() },
                            onAdd = { listId -> navController.navigate(TodoEditRoute(listId = listId)) },
                            onEdit = { id -> navController.navigate(TodoEditRoute(todoId = id)) },
                        )
                    }
                    composable<TodoEditRoute> {
                        TodoEditScreen(onBack = { navController.navigateUp() })
                    }
                    composable<ScheduleRoute> {
                        ScheduleScreen(
                            onBack = { navController.navigateUp() },
                            onAdd = { date -> navController.navigate(ScheduleEditRoute(dateEpochDay = date)) },
                            onEdit = { id -> navController.navigate(ScheduleEditRoute(scheduleId = id)) },
                        )
                    }
                    composable<ScheduleEditRoute> {
                        ScheduleEditScreen(onBack = { navController.navigateUp() })
                    }
                    composable<DiaryRoute> {
                        DiaryScreen(
                            onBack = { navController.navigateUp() },
                            onAdd = { date -> navController.navigate(DiaryEditRoute(dateEpochDay = date)) },
                            onEdit = { id -> navController.navigate(DiaryEditRoute(diaryId = id)) },
                        )
                    }
                    composable<DiaryEditRoute> {
                        DiaryEditScreen(onBack = { navController.navigateUp() })
                    }
                }
            }
        }
        if (isTopLevel) {
            GlassNavigationBar(
                currentDestination = currentDestination,
                onSelect = { destination -> navController.navigateToTopLevel(destination.route) },
                hazeState = hazeState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp)
                    .padding(bottom = GlassNavBottomGap),
            )
        }
        // 全局＋：所有一级页同一位置同一造型（底栏上方 54dp 墨色圆），行为按页面上下文变化
        if (isTopLevel && currentTopLevel != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 16.dp, bottom = GlassNavHeight + GlassNavBottomGap + 12.dp)
                    .size(54.dp)
                    .shadow(elevation = 8.dp, shape = CircleShape, clip = false)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable {
                        when (currentTopLevel) {
                            TopLevelDestination.HOME, TopLevelDestination.ME -> quickCaptureVisible = true
                            TopLevelDestination.LEDGER -> ledgerQuickAddRequest += 1
                            TopLevelDestination.HABIT -> navController.navigate(HabitEditRoute())
                            TopLevelDestination.READING -> navController.navigate(ReadingExcerptEditRoute())
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "快速记录",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(27.dp),
                )
            }
        }
        // 专注计时运行中：在底栏上方 / 二级页底部显示迷你计时条，点击回到专注页
        if (!isFocus && focusTimer.isActive) {
            FocusMiniTimerBar(
                timer = focusTimer,
                onClick = {
                    navController.navigate(FocusRoute) {
                        launchSingleTop = true
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(
                        start = 16.dp,
                        end = if (isTopLevel) 82.dp else 16.dp,
                        bottom = if (isTopLevel) GlassNavHeight + GlassNavBottomGap + 12.dp else 16.dp,
                    ),
            )
        }
    }

    if (quickCaptureVisible) {
        QuickCaptureSheet(
            onDismiss = { quickCaptureVisible = false },
            onLedger = {
                quickCaptureVisible = false
                navController.navigateToTopLevel(LedgerRoute)
                ledgerQuickAddRequest += 1
            },
            onTodo = {
                quickCaptureVisible = false
                navController.navigate(TodoEditRoute())
            },
            onHabit = {
                quickCaptureVisible = false
                navController.navigateToTopLevel(HabitRoute)
            },
            onExcerpt = {
                quickCaptureVisible = false
                navController.navigate(ReadingExcerptEditRoute())
            },
        )
    }
}

/** 悬浮导航栏的高度与离屏间距，Scaffold 底部预留与其保持一致。 */
private val GlassNavHeight = 64.dp
private val GlassNavBottomGap = 10.dp

/** 4.0 毛玻璃底部导航：白色高透底 + 模糊背景 + 细描边，选中项是墨色药丸 + 白图标。 */
@Composable
private fun GlassNavigationBar(
    currentDestination: NavDestination?,
    onSelect: (TopLevelDestination) -> Unit,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalGlassTokens.current
    val shape = RoundedCornerShape(30.dp)
    val hazeStyle = remember(tokens) {
        HazeStyle(
            backgroundColor = tokens.navContainer,
            tints = listOf(HazeTint(tokens.navContainer)),
            blurRadius = tokens.blurRadius,
            noiseFactor = 0.04f,
            fallbackTint = HazeTint(tokens.navContainer),
        )
    }
    Row(
        modifier = modifier
            .height(GlassNavHeight)
            .shadow(elevation = 10.dp, shape = shape, clip = false)
            .clip(shape)
            .hazeEffect(state = hazeState, style = hazeStyle)
            .border(BorderStroke(1.dp, tokens.navBorder), shape)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TopLevelDestination.entries.forEach { destination ->
            val selected = currentDestination
                ?.hierarchy
                ?.any { it.hasRoute(destination.route::class) } == true
            GlassNavigationItem(
                destination = destination,
                selected = selected,
                onClick = { onSelect(destination) },
            )
        }
    }
}

@Composable
private fun RowScope.GlassNavigationItem(
    destination: TopLevelDestination,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val indication = LocalIndication.current
    val pillColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(MotionTokens.FastMillis),
        label = "navPillColor",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(MotionTokens.FastMillis),
        label = "navContentColor",
    )
    val labelColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(MotionTokens.FastMillis),
        label = "navLabelColor",
    )
    Column(
        modifier = Modifier
            .weight(1f)
            .pressScale(interactionSource)
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = indication,
                onClick = onClick,
            )
            .padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(
            modifier = Modifier
                .width(42.dp)
                .height(28.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(pillColor),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                contentDescription = destination.label,
                tint = contentColor,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            text = destination.label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = labelColor,
            maxLines = 1,
        )
    }
}

/**
 * 一级 Tab 跳转：只保留起始页在栈底，避免返回栈无限叠高。
 */
private fun NavHostController.navigateToTopLevel(route: Any) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}

/** 全局搜索结果跳转：每条结果都落到对应模块的详情/编辑页。 */
private fun NavHostController.navigateToSearchTarget(target: SearchTarget) {
    when (target) {
        is SearchTarget.Todo -> navigate(TodoEditRoute(todoId = target.id))
        is SearchTarget.Schedule -> navigate(ScheduleEditRoute(scheduleId = target.id))
        is SearchTarget.Diary -> navigate(DiaryEditRoute(diaryId = target.id))
        is SearchTarget.Anniversary -> navigate(AnniversaryEditRoute(anniversaryId = target.id))
        is SearchTarget.Book -> navigate(ReadingBookRoute(target.id))
        is SearchTarget.Excerpt -> navigate(ReadingExcerptEditRoute(target.bookId, target.excerptId))
    }
}
