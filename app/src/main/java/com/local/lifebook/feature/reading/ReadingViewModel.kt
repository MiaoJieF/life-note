package com.local.lifebook.feature.reading

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.local.lifebook.core.database.entity.ExcerptEntity
import com.local.lifebook.core.database.entity.BookEntity
import com.local.lifebook.core.settings.SettingsRepository
import com.local.lifebook.feature.reading.data.ReadingRepository
import com.local.lifebook.feature.reading.domain.ReadingBookItem
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ExcerptFilter(val label: String) {
    ALL("全部"),
    FAVORITE("收藏"),
    NOTED("有笔记"),
}

enum class ExcerptSort(val label: String) {
    NEWEST("最近添加"),
    OLDEST("最早添加"),
}

/** 摘录时间线里的一条：带上来源书名，避免界面层反复查表 */
data class ExcerptFeedItem(
    val excerpt: ExcerptEntity,
    val bookTitle: String,
)

data class ExcerptViewState(
    val byBook: Boolean = false,
    val filter: ExcerptFilter = ExcerptFilter.ALL,
    val sort: ExcerptSort = ExcerptSort.NEWEST,
    val featuredCursor: Int = 0,
)

/**
 * 「重温一句」轮换池：收藏摘录权重约为普通摘录的 2 倍，
 * 同时去掉相邻重复，避免下一次刷新出现同一句。
 */
internal fun buildFeaturedDeck(feed: List<ExcerptFeedItem>): List<ExcerptFeedItem> {
    if (feed.isEmpty()) return emptyList()
    val favorites = feed.filter { it.excerpt.isFavorite }
        .sortedByDescending { it.excerpt.createdAt }
    val others = feed.filterNot { it.excerpt.isFavorite }
        .sortedByDescending { it.excerpt.createdAt }
    if (favorites.isEmpty()) return others

    val raw = mutableListOf<ExcerptFeedItem>()
    var otherIndex = 0
    favorites.forEach { favorite ->
        raw += favorite
        if (otherIndex < others.size) raw += others[otherIndex++]
    }
    favorites.forEach { raw += it }
    while (otherIndex < others.size) raw += others[otherIndex++]

    val deduped = mutableListOf<ExcerptFeedItem>()
    raw.forEach { item ->
        if (deduped.lastOrNull()?.excerpt?.id != item.excerpt.id) deduped += item
    }
    if (deduped.size > 1 && deduped.first().excerpt.id == deduped.last().excerpt.id) {
        deduped.removeAt(deduped.lastIndex)
    }
    return deduped
}

data class ReadingUiState(
    val loading: Boolean = true,
    val view: ExcerptViewState = ExcerptViewState(),
    val totalCount: Int = 0,
    val favoriteCount: Int = 0,
    val notedCount: Int = 0,
    /** 重温一句：优先最近一条收藏，否则最近一条摘录 */
    val featured: ExcerptFeedItem? = null,
    /** 「按时间」视图筛选排序后的摘录流 */
    val items: List<ExcerptFeedItem> = emptyList(),
    /** 「按书籍」视图中有摘录的来源，按条数降序 */
    val sources: List<ReadingBookItem> = emptyList(),
    val sourceTotalCount: Int = 0,
    /** 包含 0 条摘录的来源，供来源管理页使用 */
    val allSources: List<ReadingBookItem> = emptyList(),
)

@HiltViewModel
class ReadingViewModel @Inject constructor(
    private val repository: ReadingRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val controls = MutableStateFlow(ExcerptViewState())

    val state: StateFlow<ReadingUiState> = combine(
        repository.books,
        repository.excerptCounts,
        repository.allExcerpts,
        controls,
        settingsRepository.settings,
    ) { books, counts, excerpts, view, settings ->
        val titleById = books.associate { it.id to it.title.ifBlank { "未分类" } }
        val feed = excerpts.map { excerpt ->
            ExcerptFeedItem(
                excerpt = excerpt,
                bookTitle = titleById[excerpt.bookId] ?: "未分类",
            )
        }
        val favoriteCount = excerpts.count { it.isFavorite }
        val notedCount = excerpts.count { it.note.isNotBlank() }
        val featuredCandidates = buildFeaturedDeck(feed)
        val featured = if (featuredCandidates.isEmpty()) {
            null
        } else {
            featuredCandidates[view.featuredCursor % featuredCandidates.size]
        }

        val filtered = feed.filter { item ->
            when (view.filter) {
                ExcerptFilter.ALL -> true
                ExcerptFilter.FAVORITE -> item.excerpt.isFavorite
                ExcerptFilter.NOTED -> item.excerpt.note.isNotBlank()
            }
        }.let { list ->
            when (view.sort) {
                ExcerptSort.NEWEST -> list.sortedByDescending { it.excerpt.createdAt }
                ExcerptSort.OLDEST -> list.sortedBy { it.excerpt.createdAt }
            }
        }

        val allSources = books
            .map { book -> ReadingBookItem(book, counts[book.id] ?: 0) }
            .sortedWith(
                compareByDescending<ReadingBookItem> { it.excerptCount }
                    .thenBy { it.book.title },
            )
        val sources = allSources.filter { it.excerptCount > 0 }

        ReadingUiState(
            loading = false,
            view = view.copy(byBook = settings.excerptByBook),
            totalCount = excerpts.size,
            favoriteCount = favoriteCount,
            notedCount = notedCount,
            featured = featured,
            items = filtered,
            sources = sources,
            sourceTotalCount = excerpts.map { it.bookId }.distinct().size,
            allSources = allSources,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReadingUiState(),
    )

    /** 切换「按时间 / 按书籍」并持久化，下次打开保持上次选择 */
    fun setByBook(byBook: Boolean) {
        controls.update { it.copy(byBook = byBook) }
        viewModelScope.launch { settingsRepository.setExcerptByBook(byBook) }
    }

    fun setFilter(filter: ExcerptFilter) = controls.update { it.copy(filter = filter) }

    fun toggleSort() = controls.update {
        it.copy(sort = if (it.sort == ExcerptSort.NEWEST) ExcerptSort.OLDEST else ExcerptSort.NEWEST)
    }

    /** 「重温一句」换一句 */
    fun rotateFeatured() = controls.update {
        it.copy(featuredCursor = it.featuredCursor + 1)
    }

    fun toggleFavorite(excerpt: ExcerptEntity) {
        viewModelScope.launch {
            repository.saveExcerpt(
                excerpt.copy(
                    isFavorite = !excerpt.isFavorite,
                    updatedAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    fun deleteExcerpt(excerpt: ExcerptEntity) {
        viewModelScope.launch { repository.deleteExcerpt(excerpt) }
    }
}

/** 来源管理：全部来源（含 0 条摘录）、改名、删除（同时删除其摘录）。 */
@HiltViewModel
class SourceManageViewModel @Inject constructor(
    private val repository: ReadingRepository,
) : ViewModel() {

    val sources: StateFlow<List<ReadingBookItem>> = combine(
        repository.books,
        repository.excerptCounts,
    ) { books, counts ->
        books.map { book -> ReadingBookItem(book, counts[book.id] ?: 0) }
            .sortedWith(
                compareByDescending<ReadingBookItem> { it.excerptCount }
                    .thenBy { it.book.title },
            )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    fun rename(book: BookEntity, newTitle: String) {
        val title = newTitle.trim()
        if (title.isEmpty()) return
        viewModelScope.launch {
            repository.saveBook(book.copy(title = title))
        }
    }

    fun mergeInto(source: BookEntity, target: BookEntity) {
        if (source.id == target.id) return
        viewModelScope.launch { repository.mergeBookInto(source.id, target.id) }
    }

    /** 只删除来源，摘录归入「未分类」 */
    fun deleteKeepingExcerpts(book: BookEntity) {
        viewModelScope.launch { repository.deleteBookKeepingExcerpts(book) }
    }

    fun delete(book: BookEntity) {
        viewModelScope.launch { repository.deleteBookWithExcerpts(book) }
    }
}