package com.local.lifebook.feature.reading

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.local.lifebook.core.model.BookStatus
import com.local.lifebook.core.settings.SettingsRepository
import com.local.lifebook.feature.reading.data.ReadingRepository
import com.local.lifebook.feature.reading.domain.ReadingBookItem
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ReadingShelfState(
    val loading: Boolean = true,
    val books: List<ReadingBookItem> = emptyList(),
    val filter: BookStatus? = null,
)

@HiltViewModel
class ReadingViewModel @Inject constructor(
    repository: ReadingRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val filter = MutableStateFlow<BookStatus?>(null)

    val state: StateFlow<ReadingShelfState> = combine(
        repository.books,
        repository.excerptCounts,
        filter,
    ) { books, counts, currentFilter ->
        val items = books
            .filter { currentFilter == null || it.status == currentFilter }
            .map { book -> ReadingBookItem(book, counts[book.id] ?: 0) }
        ReadingShelfState(loading = false, books = items, filter = currentFilter)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReadingShelfState(),
    )

    /** 书架展示模式（网格 / 列表）持久化，应用重启后保持上次选择 */
    val gridMode: StateFlow<Boolean> = settingsRepository.settings
        .map { it.readingGridMode }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = true,
        )

    fun setFilter(value: BookStatus?) {
        filter.value = value
    }

    fun setGridMode(grid: Boolean) {
        viewModelScope.launch { settingsRepository.setReadingGridMode(grid) }
    }
}
