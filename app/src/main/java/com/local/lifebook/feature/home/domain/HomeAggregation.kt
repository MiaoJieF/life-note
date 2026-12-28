package com.local.lifebook.feature.home.domain

import com.local.lifebook.core.database.entity.AnniversaryEntity
import com.local.lifebook.core.database.entity.BookEntity
import com.local.lifebook.core.database.entity.ExcerptEntity
import com.local.lifebook.core.database.entity.FocusSessionEntity
import com.local.lifebook.core.database.entity.HabitEntity
import com.local.lifebook.core.database.entity.HabitRecordEntity
import com.local.lifebook.core.database.entity.TodoEntity
import com.local.lifebook.core.database.entity.TransactionEntity
import com.local.lifebook.core.model.AnniversaryDirection
import com.local.lifebook.core.model.BookStatus
import com.local.lifebook.core.model.FocusMode
import com.local.lifebook.core.model.TransactionKind
import com.local.lifebook.core.time.endExclusiveMillis
import com.local.lifebook.core.time.startOfDayMillis
import com.local.lifebook.core.time.toLocalDate
import com.local.lifebook.feature.anniversary.domain.AnniversaryDateCalculator
import com.local.lifebook.feature.anniversary.domain.AnniversaryOccurrence
import com.local.lifebook.feature.habit.domain.HabitSchedule
import com.local.lifebook.feature.habit.domain.HabitStatsCalculator
import com.local.lifebook.feature.todo.domain.TodoTimeRules
import java.time.LocalDate

/** 首页问候语，按小时切换，避免直接暴露时间相关的 UI 判断。 */
object HomeGreeting {

    fun forHour(hour: Int): String = when {
        hour < 5 -> "夜深了"
        hour < 9 -> "早上好"
        hour < 12 -> "上午好"
        hour < 14 -> "中午好"
        hour < 18 -> "下午好"
        hour < 23 -> "晚上好"
        else -> "夜深了"
    }
}

/** 首页今日待办的一行，overdue 用于红色提示。 */
data class HomeTodoItem(
    val entity: TodoEntity,
    val overdue: Boolean,
)

/** 首页习惯横条：今日进度与连续天数。 */
data class HomeHabitItem(
    val habit: HabitEntity,
    val todayCount: Int,
    val dailyTarget: Int,
    val completedToday: Boolean,
    val currentStreak: Int,
)

/** 首页纪念日卡片：最近一次发生日与倒计时。 */
data class HomeAnniversaryItem(
    val entity: AnniversaryEntity,
    val date: LocalDate,
    val days: Long,
    val isToday: Boolean,
    val lunarText: String?,
    val leapSkipped: Boolean,
) {
    val countUp: Boolean get() = entity.direction == AnniversaryDirection.COUNT_UP
}

/** 首页近 7 天支出柱状图的一根柱子。 */
data class HomeLedgerDay(
    val date: LocalDate,
    val expense: Long,
)

data class HomeLedgerSummary(
    val expenseToday: Long = 0,
    val incomeToday: Long = 0,
    val days: List<HomeLedgerDay> = emptyList(),
    val monthExpense: Long = 0,
    val monthIncome: Long = 0,
) {
    val hasTodayRecord: Boolean get() = expenseToday > 0 || incomeToday > 0
    val monthBalance: Long get() = monthIncome - monthExpense
    val hasMonthRecord: Boolean get() = monthExpense > 0 || monthIncome > 0
}

/** 今日待办进度：done 为今天完成的数量，total 为今天到期/逾期且未过期放弃的任务总数。 */
data class HomeTodoCounts(
    val done: Int = 0,
    val total: Int = 0,
) {
    val remaining: Int get() = (total - done).coerceAtLeast(0)
}

data class HomeFocusSummary(
    val minutes: Int = 0,
    val pomodoros: Int = 0,
)

data class HomeReadingSummary(
    val book: BookEntity,
    val latestExcerpt: ExcerptEntity?,
)

/** 今日页「最近摘录」卡：任意书籍的最新一条摘录 + 来源书名。 */
data class HomeExcerptSummary(
    val excerpt: ExcerptEntity,
    val bookTitle: String,
)

/**
 * 首页六张卡片的纯计算逻辑。ViewModel 只负责把各 Repository 的数据流拼起来，
 * 排序、筛选与空态判断全部收敛在这里，便于单元测试覆盖。
 */
object HomeAggregator {

    /**
     * 今日待办：优先展示截止时间在今天的任务，过期任务排在最前；
     * 没有截止时间的任务不进入首页，避免卡片被「无期限任务」占满。
     */
    fun todayTodos(
        todos: List<TodoEntity>,
        today: LocalDate,
        now: Long,
        limit: Int = 3,
    ): List<HomeTodoItem> {
        val endOfToday = today.endExclusiveMillis()
        return todos.asSequence()
            .filter { it.parentId == null && it.completedAt == null && it.dueAt != null }
            .filter { (it.dueAt ?: Long.MAX_VALUE) < endOfToday }
            .sortedWith(
                compareBy<TodoEntity> { it.dueAt ?: Long.MAX_VALUE }
                    .thenByDescending { it.priority.ordinal },
            )
            .take(limit)
            .map { HomeTodoItem(entity = it, overdue = TodoTimeRules.isOverdue(it.dueAt, it.completedAt, now)) }
            .toList()
    }

    /** 今日待办数量：今天到期/逾期且未放弃的任务里，已完成与待处理各有多少。 */
    fun todayTodoCounts(
        todos: List<TodoEntity>,
        today: LocalDate,
    ): HomeTodoCounts {
        val endOfToday = today.endExclusiveMillis()
        val startOfToday = today.startOfDayMillis()
        val due = todos.asSequence()
            .filter { it.parentId == null && it.dueAt != null && (it.dueAt ?: Long.MAX_VALUE) < endOfToday }
            .toList()
        val done = due.count { todo ->
            val completedAt = todo.completedAt
            completedAt != null && completedAt >= startOfToday && completedAt < endOfToday
        }
        val remaining = due.count { it.completedAt == null }
        return HomeTodoCounts(done = done, total = done + remaining)
    }

    /** 今日习惯：只展示今天被排期到的活跃习惯，并按习惯原始顺序排列。 */
    fun todayHabits(
        habits: List<HabitEntity>,
        records: List<HabitRecordEntity>,
        today: LocalDate,
    ): List<HomeHabitItem> {
        val byHabit = records.groupBy { it.habitId }
        val todayEpoch = today.toEpochDay()
        return habits
            .filter { HabitSchedule.isScheduled(it, today) }
            .map { habit ->
                val habitRecords = byHabit[habit.id].orEmpty()
                val target = HabitSchedule.dailyTarget(habit)
                val count = habitRecords.firstOrNull { it.date == todayEpoch }?.count ?: 0
                HomeHabitItem(
                    habit = habit,
                    todayCount = count,
                    dailyTarget = target,
                    completedToday = count >= target,
                    currentStreak = HabitStatsCalculator.calculate(habit, habitRecords, today).currentStreak,
                )
            }
    }

    /**
     * 最近纪念日：优先在倒数类型中取最近一次未发生的事件；
     * 全部过期或只有正数类型时，退化为天数最小的条目。
     */
    fun nearestAnniversary(
        anniversaries: List<AnniversaryEntity>,
        today: LocalDate,
    ): HomeAnniversaryItem? {
        if (anniversaries.isEmpty()) return null
        val countdowns = anniversaries
            .filter { it.direction == AnniversaryDirection.COUNTDOWN }
            .map { it to AnniversaryDateCalculator.occurrenceOf(it, today) }
            .filter { it.second.days >= 0 }
        val pool = countdowns.ifEmpty {
            anniversaries.map { it to AnniversaryDateCalculator.occurrenceOf(it, today) }
        }
        val (entity, occurrence) = pool.minWithOrNull(
            compareBy<Pair<AnniversaryEntity, AnniversaryOccurrence>> { it.second.days }
                .thenByDescending { it.first.pinned }
                .thenBy { it.first.id },
        ) ?: return null
        return HomeAnniversaryItem(
            entity = entity,
            date = occurrence.date,
            days = occurrence.days,
            isToday = occurrence.isToday,
            lunarText = occurrence.lunarText,
            leapSkipped = occurrence.leapSkipped,
        )
    }

    /** 今日收支 + 近 [days] 天支出序列（含今天，按日期升序）。 */
    fun ledgerSummary(
        transactions: List<TransactionEntity>,
        today: LocalDate,
        days: Int = 7,
    ): HomeLedgerSummary {
        val window = (days - 1 downTo 0).map { today.minusDays(it.toLong()) }
        val expenseByDay = transactions
            .asSequence()
            .filter { it.kind == TransactionKind.EXPENSE }
            .groupBy { it.occurredAt.toLocalDate() }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
        val monthTransactions = transactions.filter {
            val date = it.occurredAt.toLocalDate()
            date.year == today.year && date.monthValue == today.monthValue
        }
        return HomeLedgerSummary(
            expenseToday = expenseByDay[today] ?: 0,
            incomeToday = transactions
                .filter { it.kind == TransactionKind.INCOME && it.occurredAt.toLocalDate() == today }
                .sumOf { it.amount },
            days = window.map { HomeLedgerDay(it, expenseByDay[it] ?: 0) },
            monthExpense = monthTransactions
                .filter { it.kind == TransactionKind.EXPENSE }
                .sumOf { it.amount },
            monthIncome = monthTransactions
                .filter { it.kind == TransactionKind.INCOME }
                .sumOf { it.amount },
        )
    }

    /** 今日专注：只统计已完成且时长大于 0 的专注会话，休息不计入。 */
    fun focusSummary(sessions: List<FocusSessionEntity>): HomeFocusSummary {
        val completed = sessions.filter {
            it.mode == FocusMode.FOCUS && it.completed && it.actualSeconds > 0
        }
        return HomeFocusSummary(
            minutes = completed.sumOf { it.actualSeconds } / 60,
            pomodoros = completed.size,
        )
    }

    /** 在读的书：取最新加入的在读书籍，并带上它最近的一条摘录。 */
    fun readingSummary(
        books: List<BookEntity>,
        excerpts: List<ExcerptEntity>,
    ): HomeReadingSummary? {
        val current = books.filter { it.status == BookStatus.READING }.maxByOrNull { it.id } ?: return null
        return HomeReadingSummary(
            book = current,
            latestExcerpt = excerpts.filter { it.bookId == current.id }.maxByOrNull { it.createdAt },
        )
    }

    /** 最近摘录：取任意书籍里最新的一条摘录（不再要求书在「在读」状态），附上来源书名。 */
    fun recentExcerpt(
        books: List<BookEntity>,
        excerpts: List<ExcerptEntity>,
    ): HomeExcerptSummary? {
        val latest = excerpts.maxWithOrNull(
            compareBy<ExcerptEntity> { it.createdAt }.thenBy { it.id },
        ) ?: return null
        val title = books.firstOrNull { it.id == latest.bookId }?.title?.takeIf { it.isNotBlank() }
            ?: "未分类"
        return HomeExcerptSummary(excerpt = latest, bookTitle = title)
    }

    /** 首页是否完全空白：用于决定是否展示引导卡片。 */
    fun isEmpty(state: HomeSnapshot): Boolean =
        state.todos.isEmpty() &&
            state.habits.isEmpty() &&
            state.anniversary == null &&
            !state.ledger.hasTodayRecord &&
            !state.ledger.hasMonthRecord &&
            state.ledger.days.all { it.expense == 0L } &&
            state.focus.minutes == 0 &&
            state.focus.pomodoros == 0 &&
            state.reading == null &&
            state.recentExcerpt == null
}

/**
 * 首页一次性算好的数据快照。UI 与空态判断共用，避免在 Composable 里重复推导。
 */
data class HomeSnapshot(
    val todos: List<HomeTodoItem> = emptyList(),
    val habits: List<HomeHabitItem> = emptyList(),
    val anniversary: HomeAnniversaryItem? = null,
    val ledger: HomeLedgerSummary = HomeLedgerSummary(),
    val focus: HomeFocusSummary = HomeFocusSummary(),
    val reading: HomeReadingSummary? = null,
    val todoDone: Int = 0,
    val todoTotal: Int = 0,
    val recentExcerpt: HomeExcerptSummary? = null,
) {
    val isEmpty: Boolean get() = HomeAggregator.isEmpty(this)
}
