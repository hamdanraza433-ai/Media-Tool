package com.mediaflow.downloader.ui.social

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mediaflow.downloader.util.fakegen.FakeExportFormat
import com.mediaflow.downloader.util.fakegen.UndoRedoHistory
import com.mediaflow.downloader.util.social.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class SocialExportState {
    object Idle : SocialExportState()
    data class Exporting(val format: FakeExportFormat) : SocialExportState()
    data class Success(val outputUri: Uri, val details: String) : SocialExportState()
    data class Error(val message: String) : SocialExportState()
}

class SocialMockupViewModel(application: Application) : AndroidViewModel(application) {

    private val history = UndoRedoHistory<SocialMockupState>()

    private val _state = MutableStateFlow(SocialMockupState())
    val state: StateFlow<SocialMockupState> = _state.asStateFlow()

    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private val _exportState = MutableStateFlow<SocialExportState>(SocialExportState.Idle)
    val exportState: StateFlow<SocialExportState> = _exportState.asStateFlow()

    private fun commit(transform: (SocialMockupState) -> SocialMockupState) {
        val current = _state.value
        val next = transform(current)
        if (next == current) return
        history.recordBeforeMutation(current)
        _state.value = next
        _canUndo.value = history.canUndo
        _canRedo.value = history.canRedo
    }

    fun undo() {
        val prev = history.undo(_state.value) ?: return
        _state.value = prev
        _canUndo.value = history.canUndo
        _canRedo.value = history.canRedo
    }

    fun redo() {
        val next = history.redo(_state.value) ?: return
        _state.value = next
        _canUndo.value = history.canUndo
        _canRedo.value = history.canRedo
    }

    fun reset() {
        commit { SocialMockupState(mode = it.mode, aspectRatio = SocialPresets.defaultAspectFor(it.mode)) }
        _exportState.value = SocialExportState.Idle
    }

    fun switchMode(mode: SocialPlatformMode) {
        commit { it.copy(mode = mode, aspectRatio = SocialPresets.defaultAspectFor(mode)) }
    }

    fun updateState(transform: (SocialMockupState) -> SocialMockupState) {
        commit(transform)
    }

    fun randomizeSample() {
        commit { SocialPresets.randomizeSample(it) }
    }

    fun addDmMessage(text: String, isOutgoing: Boolean) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        commit { it.copy(dmMessages = it.dmMessages + SocialDMMessage(isOutgoing = isOutgoing, text = clean)) }
    }

    fun deleteDmMessage(id: String) {
        commit { it.copy(dmMessages = it.dmMessages.filterNot { m -> m.id == id }) }
    }

    fun exportMockup(format: FakeExportFormat = _state.value.exportFormat) {
        val snapshot = _state.value.copy(exportFormat = format)
        val (w, h) = snapshot.aspectRatio.computeExportDimensions(snapshot.highScaleExport)
        viewModelScope.launch {
            _exportState.value = SocialExportState.Exporting(format)
            val result = SocialMockupRenderer.exportToGallery(getApplication(), snapshot, format)
            _exportState.value = if (result.isSuccess) {
                SocialExportState.Success(
                    outputUri = result.getOrThrow(),
                    details = "Exported ${w}×${h} ${format.name} to Pictures/MediaDownloader"
                )
            } else {
                SocialExportState.Error(result.exceptionOrNull()?.message ?: "Export failed")
            }
        }
    }
}

