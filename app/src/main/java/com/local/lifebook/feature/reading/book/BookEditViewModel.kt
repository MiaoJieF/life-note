package com.local.lifebook.feature.reading.book

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.local.lifebook.core.database.entity.BookEntity
import com.local.lifebook.core.model.BookStatus
import com.local.lifebook.feature.reading.data.CoverStore
import com.local.lifebook.feature.reading.data.ReadingRepository
import com.local.lifebook.feature.reading.domain.ReadingTags
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BookEditState(
    val loading: Boolean = true,
    val editing: Boolean = false,
    val saving: Boolean = false,
    val deleting: Boolean = false,
    val saved: Boolean = false,
    val deleted: Boolean = false,
    val title: String = "",
    val author: String = "",
    val coverPath: String? = null,
    val status: BookStatus = BookStatus.WANT_TO_READ,
    val rating: Int = 0,
    val startDate: Long? = null,
    val finishDate: Long? = null,
    val tags: List<String> = emptyList(),
    val summary: String = "",
    val excerptCount: Int = 0,
    val error: String? = null,
)

@HiltViewModel
class BookEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: ReadingRepository,
    private val coverStore: CoverStore,
) : ViewModel() {

    private val bookId: Long = savedStateHandle["bookId"] ?: 0L

    private val _state = MutableStateFlow(BookEditState())
    val state: StateFlow<BookEditState> = _state.asStateFlow()

    /** 原封面路径：换封面并保存后才删除旧文件，取消编辑不会丢图 */
    private var originalCover: String? = null

    init {
        if (bookId == 0L) {
            _state.value = BookEditState(loading = false, editing = false)
        } else {
            viewModelScope.launch {
                val book = runCatching { repository.bookSnapshot(bookId) }.getOrNull()
                if (book == null) {
                    _state.update { it.copy(loading = false, error = "书籍不存在") }
                    return@launch
                }
                originalCover = book.coverPath
                _state.value = BookEditState(
                    loading = false,
                    editing = true,
                    title = book.title,
                    author = book.author,
                    coverPath = book.coverPath,
                    status = book.status,
                    rating = book.rating,
                    startDate = book.startDate,
                    finishDate = book.finishDate,
                    tags = ReadingTags.parse(book.tags),
                    summary = book.summary,
                )
            }
            viewModelScope.launch {
                repository.excerptCount(bookId).collect { count ->
                    _state.update { it.copy(excerptCount = count) }
                }
            }
        }
    }

    fun setTitle(value: String) = _state.update { it.copy(title = value) }

    fun setAuthor(value: String) = _state.update { it.copy(author = value) }

    fun setStatus(value: BookStatus) = _state.update { it.copy(status = value) }

    fun setRating(value: Int) = _state.update { it.copy(rating = value.coerceIn(0, 5)) }

    fun setStartDate(epochDay: Long?) = _state.update { it.copy(startDate = epochDay) }

    fun setFinishDate(epochDay: Long?) = _state.update { it.copy(finishDate = epochDay) }

    fun setSummary(value: String) = _state.update { it.copy(summary = value) }

    fun addTag(raw: String) {
        val tag = raw.trim()
        if (tag.isEmpty()) return
        _state.update { current ->
            if (current.tags.contains(tag)) current else current.copy(tags = current.tags + tag)
        }
    }

    fun removeTag(tag: String) = _state.update { it.copy(tags = it.tags - tag) }

    fun importCover(uri: Uri) {
        viewModelScope.launch {
            val path = coverStore.import(uri)
            if (path == null) {
                _state.update { it.copy(error = "封面读取失败，请换一张图片") }
                return@launch
            }
            val previous = _state.value.coverPath
            if (previous != null && previous != originalCover) {
                coverStore.delete(previous)
            }
            _state.update { it.copy(coverPath = path, error = null) }
        }
    }

    fun removeCover() {
        val current = _state.value.coverPath ?: return
        _state.update { it.copy(coverPath = null) }
        if (current != originalCover) {
            viewModelScope.launch { coverStore.delete(current) }
        }
    }

    fun save() {
        val current = _state.value
        if (current.saving) return
        val title = current.title.trim()
        if (title.isEmpty()) {
            _state.update { it.copy(error = "书名不能为空") }
            return
        }
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            runCatching {
                repository.saveBook(
                    BookEntity(
                        id = if (current.editing) bookId else 0L,
                        title = title,
                        author = current.author.trim(),
                        coverPath = current.coverPath,
                        status = current.status,
                        rating = current.rating.coerceIn(0, 5),
                        startDate = current.startDate,
                        finishDate = current.finishDate,
                        tags = ReadingTags.join(current.tags),
                        summary = current.summary.trim(),
                    ),
                )
            }.onSuccess {
                val previous = originalCover
                if (previous != null && previous != current.coverPath) {
                    coverStore.delete(previous)
                }
                originalCover = current.coverPath
                _state.update { it.copy(saving = false, saved = true) }
            }.onFailure {
                _state.update { it.copy(saving = false, error = "保存失败，请重试") }
            }
        }
    }

    fun delete() {
        val current = _state.value
        if (!current.editing || current.deleting) return
        _state.update { it.copy(deleting = true, error = null) }
        viewModelScope.launch {
            val book = runCatching { repository.bookSnapshot(bookId) }.getOrNull()
            runCatching { book?.let { repository.deleteBookWithExcerpts(it) } }
            coverStore.delete(book?.coverPath ?: originalCover)
            _state.update { it.copy(deleting = false, deleted = true) }
        }
    }
}
