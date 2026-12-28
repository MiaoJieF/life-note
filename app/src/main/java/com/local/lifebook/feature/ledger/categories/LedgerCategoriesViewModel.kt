package com.local.lifebook.feature.ledger.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.local.lifebook.core.database.entity.CategoryEntity
import com.local.lifebook.core.model.TransactionKind
import com.local.lifebook.feature.ledger.data.LedgerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CategoryGroup(val parent: CategoryEntity, val children: List<CategoryEntity>)

data class CategoriesUiState(
    val kind: TransactionKind = TransactionKind.EXPENSE,
    val groups: List<CategoryGroup> = emptyList(),
    val all: List<CategoryEntity> = emptyList(),
)

/** 分类页：支出/收入两套分类，支持二级分类与颜色自定义。 */
@HiltViewModel
class LedgerCategoriesViewModel @Inject constructor(
    private val repository: LedgerRepository,
) : ViewModel() {

    private val kind = MutableStateFlow(TransactionKind.EXPENSE)

    private val categories = kind.flatMapLatest { repository.categories(it) }

    val uiState: StateFlow<CategoriesUiState> = combine(kind, categories) { currentKind, all ->
        // DAO 已按 sortOrder 排好并把「其他」置于最后，这里不能再按 sortOrder 重排，否则会打乱兜底分类的位置
        val parents = all.filter { it.parentId == null }
        CategoriesUiState(
            kind = currentKind,
            groups = parents.map { parent ->
                CategoryGroup(
                    parent = parent,
                    children = all.filter { it.parentId == parent.id }.sortedBy { it.sortOrder },
                )
            },
            all = all,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CategoriesUiState(),
    )

    fun setKind(value: TransactionKind) {
        kind.value = value
    }

    fun saveCategory(category: CategoryEntity) {
        viewModelScope.launch { repository.saveCategory(category) }
    }

    fun deleteCategory(category: CategoryEntity) {
        viewModelScope.launch {
            val fallback = uiState.value.all.firstOrNull {
                it.kind == category.kind && it.parentId == null && it.name == "其他" && it.id != category.id
            }
            repository.deleteCategory(category, fallback?.id)
        }
    }
}
