package com.example.shortcutpwahelper.export

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.shortcutpwahelper.model.ShortcutEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ExportViewModel(app: Application) : AndroidViewModel(app) {

    private val manager = ExportManager(app)

    sealed class UiState {
        object Idle : UiState()
        object Scanning : UiState()
        data class Loaded(val shortcuts: List<ShortcutEntry>) : UiState()
        object Exporting : UiState()
        object ExportSuccess : UiState()
        data class Error(val message: String) : UiState()
    }

    private val _state = MutableStateFlow<UiState>(UiState.Idle)
    val state: StateFlow<UiState> = _state.asStateFlow()

    // IDs of shortcuts deselected by the user
    private val _deselectedIds = MutableStateFlow<Set<Long>>(emptySet())
    val deselectedIds: StateFlow<Set<Long>> = _deselectedIds.asStateFlow()

    fun scan() {
        _state.value = UiState.Scanning
        viewModelScope.launch {
            val result = runCatching { manager.scan() }
            _state.value = result.fold(
                onSuccess = { UiState.Loaded(it) },
                onFailure = { UiState.Error(it.message ?: "Scan failed") }
            )
            _deselectedIds.value = emptySet()
        }
    }

    fun toggleSelection(id: Long, selected: Boolean) {
        _deselectedIds.value = if (selected) {
            _deselectedIds.value - id
        } else {
            _deselectedIds.value + id
        }
    }

    fun selectAll() {
        _deselectedIds.value = emptySet()
    }

    fun deselectAll() {
        val current = (_state.value as? UiState.Loaded)?.shortcuts?.map { it.id }?.toSet() ?: return
        _deselectedIds.value = current
    }

    fun export(outputUri: Uri) {
        val loaded = _state.value as? UiState.Loaded ?: return
        val toExport = loaded.shortcuts.filter { it.id !in _deselectedIds.value }
        if (toExport.isEmpty()) return
        _state.value = UiState.Exporting
        viewModelScope.launch {
            val result = runCatching { manager.export(toExport, outputUri) }
            _state.value = result.fold(
                onSuccess = { UiState.ExportSuccess },
                onFailure = { UiState.Error(it.message ?: "Export failed") }
            )
        }
    }
}
