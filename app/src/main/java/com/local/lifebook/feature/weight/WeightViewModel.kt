package com.local.lifebook.feature.weight

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.local.lifebook.core.database.entity.WeightRecordEntity
import com.local.lifebook.core.settings.SettingsRepository
import com.local.lifebook.feature.weight.data.WeightRepository
import com.local.lifebook.feature.weight.domain.DailyWeight
import com.local.lifebook.feature.weight.domain.WeightCalculator
import com.local.lifebook.feature.weight.domain.WeightUnit
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 体重页状态。records 为按时间倒序的全部记录，daily 为按天聚合的升序点，
 * 汇总数字全部由这两个列表推导，避免重复查询数据库。
 */
data class WeightUiState(
    val loading: Boolean = true,
    val records: List<WeightRecordEntity> = emptyList(),
    val daily: List<DailyWeight> = emptyList(),
    val unit: WeightUnit = WeightUnit.KG,
    val heightCm: Int? = null,
    val targetGram: Int? = null,
) {
    val latest: WeightRecordEntity? get() = records.firstOrNull()

    val changeGram: Int? get() =
        if (records.size >= 2) records[0].weightGram - records[1].weightGram else null

    val bmi: Double? get() = latest?.let { WeightCalculator.bmi(it.weightGram, heightCm) }

    /** 距离目标还差多少克，正数表示还需减重 */
    val toGoalGram: Int?
        get() {
            val current = latest ?: return null
            val target = targetGram ?: return null
            return current.weightGram - target
        }

    /** 以最早记录为起点的目标进度，未设置目标或没有记录时为 null */
    val goalProgress: Float?
        get() {
            val target = targetGram ?: return null
            val start = daily.firstOrNull()?.weightGram ?: return null
            val current = latest?.weightGram ?: return null
            return WeightCalculator.goalProgress(start, current, target)
        }
}

@HiltViewModel
class WeightViewModel @Inject constructor(
    private val repository: WeightRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    val uiState: StateFlow<WeightUiState> =
        combine(repository.records, settingsRepository.settings) { records, settings ->
            WeightUiState(
                loading = false,
                records = records,
                daily = WeightCalculator.dailyLatest(records),
                unit = WeightUnit.fromStorage(settings.weightUnit),
                heightCm = settings.heightCm,
                targetGram = settings.targetWeightGram,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = WeightUiState(),
        )

    fun addRecord(weightGram: Int, note: String, recordedAt: Long) {
        viewModelScope.launch {
            repository.save(
                WeightRecordEntity(
                    recordedAt = recordedAt,
                    weightGram = weightGram,
                    note = note.trim(),
                ),
            )
        }
    }

    fun updateRecord(record: WeightRecordEntity, weightGram: Int, note: String, recordedAt: Long) {
        viewModelScope.launch {
            repository.save(
                record.copy(
                    weightGram = weightGram,
                    note = note.trim(),
                    recordedAt = recordedAt,
                ),
            )
        }
    }

    fun delete(record: WeightRecordEntity) {
        viewModelScope.launch { repository.delete(record) }
    }

    fun saveSettings(unit: WeightUnit, heightCm: Int?, targetGram: Int?) {
        viewModelScope.launch {
            settingsRepository.setWeightUnit(unit.storageValue)
            settingsRepository.setHeightCm(heightCm)
            settingsRepository.setTargetWeightGram(targetGram)
        }
    }
}
