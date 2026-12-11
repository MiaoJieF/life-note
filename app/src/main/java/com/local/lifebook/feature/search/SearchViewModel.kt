package com.local.lifebook.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.local.lifebook.feature.anniversary.data.AnniversaryRepository
import com.local.lifebook.feature.diary.data.DiaryRepository
import com.local.lifebook.feature.reading.data.ReadingRepository
import com.local.lifebook.feature.schedule.data.ScheduleRepository
import com.local.lifebook.feature.search.domain.GlobalSearch
import com.local.lifebook.feature.search.domain.SearchGroup
import com.local.lifebook.feature.search.domain.SearchInput
import com.local.lifebook.feature.todo.data.TodoRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class SearchUiState(
    val query: String = "",
    val groups: List<SearchGroup> = emptyList(),
) {
    val total: Int get() = groups.sumOf { it.hits.size }
    val hasQuery: Boolean get() = query.isNotBlank()
}

/** 全局搜索：汇总五个模块的数据，在内存中即时匹配，输入即出结果。 */
@HiltViewModel
class SearchViewModel @Inject constructor(
    todoRepository: TodoRepository,
    scheduleRepository: ScheduleRepository,
    diaryRepository: DiaryRepository,
    anniversaryRepository: AnniversaryRepository,
    readingRepository: ReadingRepository,
) : ViewModel() {

    private val query = MutableStateFlow("")

    private val data = combine(
        todoRepository.allTodos,
        todoRepository.allSubtasks,
        scheduleRepository.allSchedules,
        diaryRepository.allDiaries,
        combine(
            anniversaryRepository.anniversaries,
            readingRepository.books,
            readingRepository.allExcerpts,
        ) { anniversaries, books, excerpts -> Triple(anniversaries, books, excerpts) },
    ) { todos, subtasks, schedules, diaries, extra ->
        SearchInput(
            todos = todos + subtasks,
            schedules = schedules,
            diaries = diaries,
            anniversaries = extra.first,
            books = extra.second,
            excerpts = extra.third,
        )
    }

    val state: StateFlow<SearchUiState> = combine(query, data) { keyword, input ->
        SearchUiState(query = keyword, groups = GlobalSearch.search(keyword, input))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SearchUiState(),
    )

    fun setQuery(value: String) {
        query.value = value
    }
}
