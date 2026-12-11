package com.local.lifebook.feature.diary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.local.lifebook.core.database.entity.DiaryEntity
import com.local.lifebook.feature.diary.data.DiaryImageStore
import com.local.lifebook.feature.diary.data.DiaryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DiaryUiState(
    val loading: Boolean = true,
    val month: YearMonth = YearMonth.now(),
    val selectedDate: LocalDate = LocalDate.now(),
    val query: String = "",
    val monthEntries: List<DiaryEntity> = emptyList(),
    val dayEntries: List<DiaryEntity> = emptyList(),
    val searchResults: List<DiaryEntity> = emptyList(),
    val markedDates: Set<LocalDate> = emptySet(),
)

@HiltViewModel
class DiaryViewModel @Inject constructor(
    private val repository: DiaryRepository,
    private val imageStore: DiaryImageStore,
) : ViewModel() {

    private data class Filter(
        val month: YearMonth,
        val date: LocalDate,
        val query: String,
    )

    private val filter = MutableStateFlow(
        Filter(YearMonth.now(), LocalDate.now(), ""),
    )

    val state: StateFlow<DiaryUiState> = combine(
        repository.allDiaries,
        filter,
    ) { all, current ->
        buildState(all, current)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DiaryUiState(),
    )

    fun previousMonth() {
        changeMonth(filter.value.month.minusMonths(1))
    }

    fun nextMonth() {
        changeMonth(filter.value.month.plusMonths(1))
    }

    fun goToday() {
        filter.value = filter.value.copy(
            month = YearMonth.now(),
            date = LocalDate.now(),
        )
    }

    fun selectDate(date: LocalDate) {
        filter.value = filter.value.copy(month = YearMonth.from(date), date = date)
    }

    fun setQuery(query: String) {
        filter.value = filter.value.copy(query = query)
    }

    fun delete(diary: DiaryEntity) {
        viewModelScope.launch {
            repository.delete(diary)
            diary.imagePaths.forEach { imageStore.delete(it) }
        }
    }

    private fun changeMonth(target: YearMonth) {
        val today = LocalDate.now()
        filter.value = filter.value.copy(
            month = target,
            date = if (YearMonth.from(today) == target) today else target.atDay(1),
        )
    }

    private fun buildState(all: List<DiaryEntity>, filter: Filter): DiaryUiState {
        val monthEntries = all
            .filter { YearMonth.from(LocalDate.ofEpochDay(it.date)) == filter.month }
            .sortedWith(compareBy<DiaryEntity> { it.date }.thenBy { it.id })
        val dayEntries = monthEntries.filter { it.date == filter.date.toEpochDay() }
        val keyword = filter.query.trim()
        val searchResults = if (keyword.isEmpty()) {
            emptyList()
        } else {
            all.filter {
                it.title.contains(keyword, ignoreCase = true) ||
                    it.content.contains(keyword, ignoreCase = true)
            }.sortedWith(compareByDescending<DiaryEntity> { it.date }.thenByDescending { it.id })
                .take(MAX_SEARCH_RESULTS)
        }

        return DiaryUiState(
            loading = false,
            month = filter.month,
            selectedDate = filter.date,
            query = filter.query,
            monthEntries = monthEntries,
            dayEntries = dayEntries,
            searchResults = searchResults,
            markedDates = monthEntries.map { LocalDate.ofEpochDay(it.date) }.toSet(),
        )
    }

    private companion object {
        const val MAX_SEARCH_RESULTS = 200
    }
}
