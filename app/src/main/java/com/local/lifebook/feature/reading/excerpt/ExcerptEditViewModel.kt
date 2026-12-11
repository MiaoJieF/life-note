package com.local.lifebook.feature.reading.excerpt

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
)

/** 摘录编辑：一段原文 + 一段我的笔记（1:1），原文必填。 */
@HiltViewModel
class ExcerptEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: ReadingRepository,
) : ViewModel() {

    private val bookId: Long = checkNotNull(savedStateHandle["bookId"])
    private val excerptId: Long = savedStateHandle["excerptId"] ?: 0L

    private val _state = MutableStateFlow(ExcerptEditState())
    val state: StateFlow<ExcerptEditState> = _state.asStateFlow()

    private var createdAt: Long = System.currentTimeMillis()

    init {
        if (excerptId == 0L) {
            _state.value = ExcerptEditState(loading = false, editing = false)
        } else {
            viewModelScope.launch {
                val excerpt = runCatching { repository.excerpt(excerptId) }.getOrNull()
                if (excerpt == null) {
                    _state.update { it.copy(loading = false, error = "摘录不存在") }
                    return@launch
                }
                createdAt = excerpt.createdAt
                _state.value = ExcerptEditState(
                    loading = false,
                    editing = true,
                    content = excerpt.content,
                    note = excerpt.note,
                    page = excerpt.page,
                    chapter = excerpt.chapter,
                    tags = ReadingTags.parse(excerpt.tags),
                    isFavorite = excerpt.isFavorite,
                )
            }
        }
    }

    fun setContent(value: String) = _state.update { it.copy(content = value, error = null) }

    fun setNote(value: String) = _state.update { it.copy(note = value) }

    fun setPage(value: String) = _state.update { it.copy(page = value) }

    fun setChapter(value: String) = _state.update { it.copy(chapter = value) }

    fun setFavorite(value: Boolean) = _state.update { it.copy(isFavorite = value) }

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
                repository.saveExcerpt(
                    ExcerptEntity(
                        id = if (current.editing) excerptId else 0L,
                        bookId = bookId,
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
}
