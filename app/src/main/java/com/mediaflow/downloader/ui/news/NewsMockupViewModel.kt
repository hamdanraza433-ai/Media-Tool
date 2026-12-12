package com.mediaflow.downloader.ui.news

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mediaflow.downloader.util.fakegen.ExportAspectRatio
import com.mediaflow.downloader.util.fakegen.FakeExportFormat
import com.mediaflow.downloader.util.fakegen.UndoRedoHistory
import com.mediaflow.downloader.util.news.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

sealed class NewsExportState {
    object Idle : NewsExportState()
    data class Exporting(val format: FakeExportFormat) : NewsExportState()
    data class Success(val outputUri: Uri, val details: String) : NewsExportState()
    data class Error(val message: String) : NewsExportState()
}

class NewsMockupViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("fakegen_news_presets", Context.MODE_PRIVATE)
    private val history = UndoRedoHistory<NewsMockupState>()

    private val _state = MutableStateFlow(NewsMockupState())
    val state: StateFlow<NewsMockupState> = _state.asStateFlow()

    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private val _savedPresets = MutableStateFlow<List<SavedNewsPreset>>(emptyList())
    val savedPresets: StateFlow<List<SavedNewsPreset>> = _savedPresets.asStateFlow()

    private val _exportState = MutableStateFlow<NewsExportState>(NewsExportState.Idle)
    val exportState: StateFlow<NewsExportState> = _exportState.asStateFlow()

    init {
        loadSavedPresetsFromPrefs()
    }

    private fun commitState(recordHistory: Boolean = true, transform: (NewsMockupState) -> NewsMockupState) {
        val current = _state.value
        val next = transform(current)
        if (next == current) return
        if (recordHistory) {
            history.recordBeforeMutation(current)
        }
        _state.value = next
        syncHistoryFlags()
    }

    private fun syncHistoryFlags() {
        _canUndo.value = history.canUndo
        _canRedo.value = history.canRedo
    }

    fun undo() {
        val prev = history.undo(_state.value) ?: return
        _state.value = prev
        syncHistoryFlags()
    }

    fun redo() {
        val next = history.redo(_state.value) ?: return
        _state.value = next
        syncHistoryFlags()
    }

    fun resetAll() {
        history.recordBeforeMutation(_state.value)
        _state.value = NewsPresets.forTemplate(_state.value.template)
        syncHistoryFlags()
        _exportState.value = NewsExportState.Idle
    }

    fun switchMode(mode: NewsMode) {
        commitState { cur ->
            val ratio = when (mode) {
                NewsMode.BREAKING_NEWS_CARD -> ExportAspectRatio.LANDSCAPE_16_9
                NewsMode.EDITORIAL_CUTOUT -> ExportAspectRatio.PORTRAIT_4_5
                NewsMode.NEWSPAPER_FRONT_PAGE -> ExportAspectRatio.PORTRAIT_3_4
            }
            cur.copy(mode = mode, aspectRatio = ratio)
        }
    }

    fun applyTemplate(template: NewsTemplate) {
        commitState { cur ->
            val preset = NewsPresets.forTemplate(template)
            preset.copy(
                media = cur.media.copy(
                    mainPhotoUri = cur.media.mainPhotoUri,
                    insetPhotoUri = cur.media.insetPhotoUri
                ),
                exportFormat = cur.exportFormat,
                highScaleExport = cur.highScaleExport,
                showWatermark = cur.showWatermark
            )
        }
    }

    fun applyColorTheme(preset: NewsColorThemePreset) {
        commitState { cur ->
            cur.copy(
                colors = NewsColorsConfig(
                    primaryBrandArgb = preset.primaryBrandArgb,
                    breakingAccentArgb = preset.breakingAccentArgb,
                    paperBgArgb = preset.paperBgArgb,
                    textColorArgb = preset.textColorArgb,
                    borderColorArgb = preset.borderColorArgb,
                    badgeColorArgb = preset.badgeColorArgb
                )
            )
        }
    }

    fun randomizeSample() {
        commitState { cur -> NewsPresets.randomizeSample(cur) }
    }

    fun updateState(transform: (NewsMockupState) -> NewsMockupState) {
        commitState(true, transform)
    }

    fun updateBranding(transform: (NewsBrandingConfig) -> NewsBrandingConfig) {
        commitState { it.copy(branding = transform(it.branding)) }
    }

    fun updateTypography(transform: (NewsTypographyConfig) -> NewsTypographyConfig) {
        commitState { it.copy(typography = transform(it.typography)) }
    }

    fun updateColors(transform: (NewsColorsConfig) -> NewsColorsConfig) {
        commitState { it.copy(colors = transform(it.colors)) }
    }

    fun updateMedia(transform: (NewsMediaConfig) -> NewsMediaConfig) {
        commitState { it.copy(media = transform(it.media)) }
    }

    fun updateVisibility(transform: (NewsVisibilityConfig) -> NewsVisibilityConfig) {
        commitState { it.copy(visibility = transform(it.visibility)) }
    }

    fun addParagraph(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        commitState { it.copy(bodyParagraphs = it.bodyParagraphs + clean) }
    }

    fun updateParagraph(index: Int, text: String) {
        commitState { cur ->
            if (index !in cur.bodyParagraphs.indices) cur
            else cur.copy(bodyParagraphs = cur.bodyParagraphs.mapIndexed { i, p -> if (i == index) text else p })
        }
    }

    fun deleteParagraph(index: Int) {
        commitState { cur ->
            if (index !in cur.bodyParagraphs.indices) cur
            else cur.copy(bodyParagraphs = cur.bodyParagraphs.filterIndexed { i, _ -> i != index })
        }
    }

    fun moveParagraph(index: Int, delta: Int) {
        commitState { cur ->
            val target = index + delta
            if (index !in cur.bodyParagraphs.indices || target !in cur.bodyParagraphs.indices) return@commitState cur
            val list = cur.bodyParagraphs.toMutableList()
            val item = list.removeAt(index)
            list.add(target, item)
            cur.copy(bodyParagraphs = list)
        }
    }

    fun addSidebarPoint(point: String) {
        val clean = point.trim()
        if (clean.isEmpty()) return
        commitState { it.copy(sidebarPoints = it.sidebarPoints + clean) }
    }

    fun deleteSidebarPoint(index: Int) {
        commitState { cur ->
            if (index !in cur.sidebarPoints.indices) cur
            else cur.copy(sidebarPoints = cur.sidebarPoints.filterIndexed { i, _ -> i != index })
        }
    }

    fun saveCurrentAsPreset(name: String) {
        val cleanName = name.trim().ifEmpty { "${_state.value.branding.publicationName.take(16)} Draft" }
        val newItem = SavedNewsPreset(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            savedAtMs = System.currentTimeMillis(),
            state = _state.value
        )
        val updated = listOf(newItem) + _savedPresets.value.take(14)
        _savedPresets.value = updated
        persistPresets(updated)
    }

    fun loadPreset(preset: SavedNewsPreset) {
        commitState { preset.state }
    }

    fun deleteSavedPreset(id: String) {
        val updated = _savedPresets.value.filterNot { it.id == id }
        _savedPresets.value = updated
        persistPresets(updated)
    }

    private fun persistPresets(list: List<SavedNewsPreset>) {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("name", item.name)
                put("savedAtMs", item.savedAtMs)
                put("state", NewsDraftSerializer.toJson(item.state))
            })
        }
        prefs.edit().putString("presets_json", arr.toString()).apply()
    }

    private fun loadSavedPresetsFromPrefs() {
        val raw = prefs.getString("presets_json", null) ?: return
        val parsed = runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val stateObj = obj.optJSONObject("state") ?: continue
                    add(
                        SavedNewsPreset(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            name = obj.optString("name", "Saved Preset"),
                            savedAtMs = obj.optLong("savedAtMs", 0L),
                            state = NewsDraftSerializer.fromJson(stateObj)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
        _savedPresets.value = parsed
    }

    fun exportMockup(format: FakeExportFormat = _state.value.exportFormat) {
        val snapshot = _state.value.copy(exportFormat = format)
        val (w, h) = snapshot.aspectRatio.computeExportDimensions(snapshot.highScaleExport)
        viewModelScope.launch {
            _exportState.value = NewsExportState.Exporting(format)
            val result = NewsMockupRenderer.exportToGallery(getApplication(), snapshot, format)
            _exportState.value = if (result.isSuccess) {
                NewsExportState.Success(
                    outputUri = result.getOrThrow(),
                    details = "Exported ${w}×${h} ${format.name} to Pictures/MediaDownloader"
                )
            } else {
                NewsExportState.Error(result.exceptionOrNull()?.message ?: "Export failed")
            }
        }
    }
}

