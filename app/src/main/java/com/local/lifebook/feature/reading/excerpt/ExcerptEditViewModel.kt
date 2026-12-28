package com.local.lifebook.feature.reading.excerpt

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.local.lifebook.core.database.entity.BookEntity
import com.local.lifebook.core.database.entity.ExcerptEntity
import com.local.lifebook.feature.reading.data.ReadingRepository
import com.local.lifebook.feature.reading.domain.ExcerptTextSanitizer
import com.local.lifebook.feature.reading.domain.ReadingTags
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ExcerptEditState(
    val loading: Boolean = true,
    val editing: Boolean = false,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val content: String = "",
    val note: String = "",
    val page: String = "",
    val chapter: String = "",
    val tags: List<String> = emptyList(),
    val isFavorite: Boolean = false,
    val error: String? = null,
    /** 已存在的来源，供内联选择 */
    val books: List<BookEntity> = emptyList(),
    val selectedBookId: Long? = null,
    /** 使用「新来源」模式：保存时直接输入书名并新建（或复用同名来源） */
    val newSourceMode: Boolean = false,
    val newSourceTitle: String = "",
)

/** 摘录编辑：原文 + 我的笔记（1:1），原文必填；来源可内联选择或新建。 */
@HiltViewModel
class ExcerptEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: ReadingRepository,
) : ViewModel() {

    private val bookId: Long = savedStateHandle["bookId"] ?: 0L
    private val excerptId: Long = savedStateHandle["excerptId"] ?: 0L

    private val _state = MutableStateFlow(ExcerptEditState())
    val state: StateFlow<ExcerptEditState> = _state.asStateFlow()

    private var createdAt: Long = System.currentTimeMillis()

    init {
        viewModelScope.launch {
            repository.books.collect { books ->
                _state.update { it.copy(books = books) }
            }
        }
        if (excerptId == 0L) {
            _state.update {
                it.copy(
                    loading = false,
                    editing = false,
                    selectedBookId = bookId.takeIf { id -> id > 0L },
                    newSourceMode = bookId <= 0L,
                )
            }
        } else {
            viewModelScope.launch {
                val excerpt = runCatching { repository.excerpt(excerptId) }.getOrNull()
                if (excerpt == null) {
                    _state.update { it.copy(loading = false, error = "摘录不存在") }
                    return@launch
                }
                createdAt = excerpt.createdAt
                _state.update {
                    it.copy(
                        loading = false,
                        editing = true,
                        content = excerpt.content,
                        note = excerpt.note,
                        page = excerpt.page,
                        chapter = excerpt.chapter,
                        tags = ReadingTags.parse(excerpt.tags),
                        isFavorite = excerpt.isFavorite,
                        selectedBookId = excerpt.bookId,
                        newSourceMode = false,
                    )
                }
            }
        }
    }

    fun setContent(value: String) = _state.update { it.copy(content = value, error = null) }

    fun setNote(value: String) = _state.update { it.copy(note = value) }

    fun setPage(value: String) = _state.update { it.copy(page = value) }

    fun setChapter(value: String) = _state.update { it.copy(chapter = value) }

    fun setFavorite(value: Boolean) = _state.update { it.copy(isFavorite = value) }

    fun selectBook(id: Long) = _state.update {
        it.copy(selectedBookId = id, newSourceMode = false, error = null)
    }

    fun useNewSource() = _state.update {
        it.copy(selectedBookId = null, newSourceMode = true, error = null)
    }

    fun setNewSourceTitle(value: String) = _state.update { it.copy(newSourceTitle = value) }

    fun addTag(raw: String) {
        val tag = raw.trim()
        if (tag.isEmpty()) return
        _state.update { current ->
            if (current.tags.contains(tag)) current else current.copy(tags = current.tags + tag)
        }
    }

    fun removeTag(tag: String) = _state.update { it.copy(tags = it.tags - tag) }

    fun save() {
        val current = _state.value
        if (current.saving) return

        val content = ExcerptTextSanitizer.clean(current.content)
        if (content.isEmpty()) {
            _state.update { it.copy(error = "原文不能为空") }
            return
        }
        if (content.length > ExcerptTextSanitizer.MAX_LENGTH) {
            _state.update {
                it.copy(
                    error = "原文 ${content.length} 字，超过 ${ExcerptTextSanitizer.MAX_LENGTH} 字上限，请分段保存",
                )
            }
            return
        }

        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            runCatching {
                val resolvedBookId = resolveBookId(current)
                repository.saveExcerpt(
                    ExcerptEntity(
                        id = if (current.editing) excerptId else 0L,
                        bookId = resolvedBookId,
                        content = content,
                        note = current.note.trim(),
                        page = current.page.trim(),
                        chapter = current.chapter.trim(),
                        tags = ReadingTags.join(current.tags),
                        isFavorite = current.isFavorite,
                        createdAt = createdAt,
                        updatedAt = System.currentTimeMillis(),
                    ),
                )
            }.onSuccess {
                _state.update { it.copy(saving = false, saved = true) }
            }.onFailure {
                _state.update { it.copy(saving = false, error = "保存失败，请重试") }
            }
        }
    }

    /** 解析保存时的来源：已选来源优先，其次按输入书名查找/新建，空书名归入「未分类」。 */
    private suspend fun resolveBookId(current: ExcerptEditState): Long {
        val selected = current.selectedBookId
        if (!current.newSourceMode && selected != null) return selected

        val title = current.newSourceTitle.trim().ifEmpty { DEFAULT_SOURCE_TITLE }
        val existing = current.books.firstOrNull {
            it.title.trim().equals(title, ignoreCase = true)
        }
        if (existing != null) return existing.id

        // 以数据库最新列表兜底，避免并发/刚创建时 StateFlow 尚未刷新导致重复建同名来源
        val latest = repository.booksSnapshotList()
        val existingLatest = latest.firstOrNull {
            it.title.trim().equals(title, ignoreCase = true)
        }
        return existingLatest?.id ?: repository.saveBook(BookEntity(title = title))
    }

    private companion object {
        const val DEFAULT_SOURCE_TITLE = "未分类"
    }
}