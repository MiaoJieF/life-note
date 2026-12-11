package com.local.lifebook.feature.anniversary

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.local.lifebook.core.database.entity.AnniversaryEntity
import com.local.lifebook.core.model.AnniversaryDirection
import com.local.lifebook.feature.anniversary.data.AnniversaryRepository
import com.local.lifebook.feature.anniversary.domain.AnniversaryDateCalculator
import com.local.lifebook.feature.anniversary.reminder.AnniversaryReminderScheduler
import com.local.lifebook.feature.home.widget.AnniversaryWidget
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 列表筛选：全部 / 倒数 / 正数 */
enum class AnniversaryFilter(val label: String) {
    ALL("全部"),
    COUNTDOWN("倒数"),
    COUNT_UP("正数"),
}

/** 列表条目：实体 + 已计算好的天数与日期。 */
data class AnniversaryItem(
    val entity: AnniversaryEntity,
    val days: Long,
    val occurrenceDate: LocalDate,
    val leapSkipped: Boolean,
    val lunarText: String?,
    val isToday: Boolean,
)

data class AnniversaryUiState(
    val loading: Boolean = true,
    val items: List<AnniversaryItem> = emptyList(),
    val filter: AnniversaryFilter = AnniversaryFilter.ALL,
)

@HiltViewModel
class AnniversaryViewModel @Inject constructor(
    private val repository: AnniversaryRepository,
    private val scheduler: AnniversaryReminderScheduler,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private val filter = MutableStateFlow(AnniversaryFilter.ALL)

    val uiState: StateFlow<AnniversaryUiState> =
        combine(repository.anniversaries, filter) { list, currentFilter ->
            buildState(list, currentFilter)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AnniversaryUiState(),
        )

    init {
        // 数据每次变化都重排提醒：新增/修改会安排新闹钟，删除由 delete() 主动取消；
        // 同时刷新桌面小组件，让最近纪念日天数立即更新
        viewModelScope.launch {
            repository.anniversaries.collect { list ->
                scheduler.scheduleAll(list)
                runCatching { AnniversaryWidget().updateAll(context) }
            }
        }
    }

    fun setFilter(value: AnniversaryFilter) {
        filter.value = value
    }

    fun togglePin(item: AnniversaryItem) {
        viewModelScope.launch {
            repository.setPinned(item.entity.id, !item.entity.pinned)
        }
    }

    fun delete(item: AnniversaryItem) {
        viewModelScope.launch {
            scheduler.cancel(item.entity.id)
            repository.delete(item.entity)
        }
    }

    private fun buildState(
        list: List<AnniversaryEntity>,
        filter: AnniversaryFilter,
    ): AnniversaryUiState {
        val today = LocalDate.now()
        val items = list
            .filter { entity ->
                when (filter) {
                    AnniversaryFilter.ALL -> true
                    AnniversaryFilter.COUNTDOWN -> entity.direction == AnniversaryDirection.COUNTDOWN
                    AnniversaryFilter.COUNT_UP -> entity.direction == AnniversaryDirection.COUNT_UP
                }
            }
            .map { entity ->
                val occurrence = AnniversaryDateCalculator.occurrenceOf(entity, today)
                AnniversaryItem(
                    entity = entity,
                    days = occurrence.days,
                    occurrenceDate = occurrence.date,
                    leapSkipped = occurrence.leapSkipped,
                    lunarText = occurrence.lunarText,
                    isToday = occurrence.isToday,
                )
            }
            .sortedWith(
                compareByDescending<AnniversaryItem> { it.entity.pinned }
                    .thenBy { it.days },
            )
        return AnniversaryUiState(loading = false, items = items, filter = filter)
    }
}
