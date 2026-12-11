package com.local.lifebook.feature.diary.edit

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.local.lifebook.core.database.entity.DiaryEntity
import com.local.lifebook.feature.diary.data.DiaryImageStore
import com.local.lifebook.feature.diary.data.DiaryRepository
import com.local.lifebook.navigation.DiaryEditRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DiaryFormState(
    val id: Long = 0L,
    val date: LocalDate = LocalDate.now(),
    val title: String = "",
    val content: String = "",
    val mood: Int? = null,
    val weather: Int? = null,
    val tags: String = "",
    val imagePaths: List<String> = emptyList(),
    val importing: Boolean = false,
    val loading: Boolean = true,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val error: String? = null,
) {
    val isEditing: Boolean get() = id > 0L
}

@HiltViewModel
class DiaryEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: DiaryRepository,
    private val imageStore: DiaryImageStore,
) : ViewModel() {

    private val route: DiaryEditRoute = savedStateHandle.toRoute()

    private val _state = MutableStateFlow(DiaryFormState())
    val state: StateFlow<DiaryFormState> = _state.asStateFlow()

    init {
        viewModelScope.launch { load() }
    }

    fun update(transform: (DiaryFormState) -> DiaryFormState) {
        _state.update(transform)
    }

    fun toggleMood(value: Int) {
        _state.update { it.copy(mood = if (it.mood == value) null else value) }
    }

    fun toggleWeather(value: Int) {
        _state.update { it.copy(weather = if (it.weather == value) null else value) }
    }

    fun importImages(uris: List<Uri>) {
        if (uris.isEmpty()) return
        _state.update { it.copy(importing = true, error = null) }
        viewModelScope.launch {
            val imported = uris.mapIndexedNotNull { index, uri -> imageStore.import(uri, index) }
            _state.update { current ->
                current.copy(
                    imagePaths = current.imagePaths + imported,
                    importing = false,
                    error = if (imported.isEmpty()) "图片导入失败，请换一张试试" else null,
                )
            }
        }
    }

    fun removeImage(path: String) {
        _state.update { it.copy(imagePaths = it.imagePaths - path) }
        viewModelScope.launch { imageStore.delete(path) }
    }

    fun save() {
        val current = _state.value
        if (current.loading || current.saving || current.importing) return
        if (current.title.isBlank() && current.content.isBlank() &&
            current.imagePaths.isEmpty()
        ) {
            _state.update { it.copy(error = "写点什么再保存吧") }
            return
        }

        val entity = DiaryEntity(
            id = current.id,
            date = current.date.toEpochDay(),
            title = current.title.trim(),
            content = current.content.trim(),
            mood = current.mood,
            weather = current.weather,
            imagePaths = current.imagePaths,
            tags = normalizeTags(current.tags),
        )
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            runCatching { repository.save(entity) }
                .onSuccess { _state.update { it.copy(saving = false, saved = true) } }
                .onFailure { throwable ->
                    _state.update {
                        it.copy(saving = false, error = throwable.message ?: "保存失败")
                    }
                }
        }
    }

    fun delete() {
        val current = _state.value
        if (current.id <= 0L) return
        viewModelScope.launch {
            repository.diary(current.id)?.let { repository.delete(it) }
            current.imagePaths.forEach { imageStore.delete(it) }
            _state.update { it.copy(saved = true) }
        }
    }

    private suspend fun load() {
        if (route.diaryId <= 0L) {
            val date = if (route.dateEpochDay > 0L) {
                LocalDate.ofEpochDay(route.dateEpochDay)
            } else {
                LocalDate.now()
            }
            _state.update { it.copy(date = date, loading = false) }
            return
        }

        val entity = repository.diary(route.diaryId)
        if (entity == null) {
            _state.update { it.copy(loading = false, error = "日记不存在") }
            return
        }
        _state.value = DiaryFormState(
            id = entity.id,
            date = LocalDate.ofEpochDay(entity.date),
            title = entity.title,
            content = entity.content,
            mood = entity.mood,
            weather = entity.weather,
            tags = entity.tags,
            imagePaths = entity.imagePaths,
            loading = false,
        )
    }

    private fun normalizeTags(raw: String): String =
        raw.split(',', '，')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(",")
}
