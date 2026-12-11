package com.local.lifebook.feature.backup

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.local.lifebook.feature.backup.data.BackupRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class BackupUiState(
    val busy: Boolean = false,
    val message: String? = null,
)

@HiltViewModel
class BackupViewModel @Inject constructor(
    private val repository: BackupRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(BackupUiState())
    val state: StateFlow<BackupUiState> = _state.asStateFlow()

    fun export(uri: Uri) {
        if (_state.value.busy) return
        _state.value = BackupUiState(busy = true)
        viewModelScope.launch {
            val result = runCatching { repository.exportTo(uri) }
            _state.value = result.fold(
                onSuccess = { BackupUiState(message = "已导出 ${it.description()}") },
                onFailure = { BackupUiState(message = "导出失败：${it.message ?: "未知错误"}") },
            )
        }
    }

    fun import(uri: Uri) {
        if (_state.value.busy) return
        _state.value = BackupUiState(busy = true)
        viewModelScope.launch {
            val result = runCatching { repository.importFrom(uri) }
            _state.value = result.fold(
                onSuccess = { BackupUiState(message = "已恢复 ${it.description()}") },
                onFailure = { BackupUiState(message = "恢复失败：${it.message ?: "未知错误"}") },
            )
        }
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null)
    }
}
