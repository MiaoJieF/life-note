package com.local.lifebook.feature.reading.book

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.local.lifebook.core.database.entity.BookEntity
import com.local.lifebook.core.database.entity.ExcerptEntity
import com.local.lifebook.feature.reading.data.ReadingRepository
import com.local.lifebook.feature.reading.domain.MarkdownExporter
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 书籍详情：书籍信息、摘录流、关键词搜索与星标筛选。 */
@HiltViewModel
class BookDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: ReadingRepository,
) : ViewModel() {

    val bookId: Long = checkNotNull(savedStateHandle["bookId"])

    val book: StateFlow<BookEntity?> = repository.book(bookId).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
    )

    val excerptCount: StateFlow<Int> = repository.excerptCount(bookId).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = 0,
    )

    private val query = MutableStateFlow("")
    val searchQuery: StateFlow<String> = query.asStateFlow()

    private val favoritesOnly = MutableStateFlow(false)
    val onlyFavorites: StateFlow<Boolean> = favoritesOnly.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val excerpts: StateFlow<List<ExcerptEntity>> =
        combine(query, favoritesOnly) { keyword, onlyFav -> keyword.trim() to onlyFav }
            .flatMapLatest { (keyword, onlyFav) ->
                val source: Flow<List<ExcerptEntity>> = if (keyword.isEmpty()) {
                    repository.excerptsOfBook(bookId)
                } else {
                    flow { emit(repository.search(keyword, bookId)) }
                }
                source.map { list -> if (onlyFav) list.filter { it.isFavorite } else list }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList(),
            )

    fun setQuery(value: String) {
        query.value = value
    }

    fun setFavoritesOnly(value: Boolean) {
        favoritesOnly.value = value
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

    /** 导出用 Markdown 文本，由界面层写入用户选择的文件 */
    suspend fun buildMarkdown(): String? {
        val current = repository.bookSnapshot(bookId) ?: return null
        return MarkdownExporter.build(current, repository.excerptsForExport(bookId))
    }

    fun deleteExcerpt(excerpt: ExcerptEntity) {
        viewModelScope.launch { repository.deleteExcerpt(excerpt) }
    }
}
