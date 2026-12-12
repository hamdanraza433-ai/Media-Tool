package com.mediaflow.downloader.ui.whatsapp

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mediaflow.downloader.util.whatsapp.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed class WhatsAppExportState {
    object Idle : WhatsAppExportState()
    data class Exporting(val format: ExportImageFormat) : WhatsAppExportState()
    data class Success(val outputUri: Uri, val details: String) : WhatsAppExportState()
    data class Error(val message: String) : WhatsAppExportState()
}

class WhatsAppMockupViewModel(application: Application) : AndroidViewModel(application) {

    private val headersByMode = mutableMapOf(
        WhatsAppMode.INDIVIDUAL_CHAT to WhatsAppPresets.headerFor(WhatsAppMode.INDIVIDUAL_CHAT),
        WhatsAppMode.GROUP_CHAT to WhatsAppPresets.headerFor(WhatsAppMode.GROUP_CHAT),
        WhatsAppMode.CHANNEL to WhatsAppPresets.headerFor(WhatsAppMode.CHANNEL),
        WhatsAppMode.STATUS to WhatsAppPresets.headerFor(WhatsAppMode.STATUS)
    )

    private val messagesByMode = mutableMapOf(
        WhatsAppMode.INDIVIDUAL_CHAT to WhatsAppPresets.messagesFor(WhatsAppMode.INDIVIDUAL_CHAT),
        WhatsAppMode.GROUP_CHAT to WhatsAppPresets.messagesFor(WhatsAppMode.GROUP_CHAT),
        WhatsAppMode.CHANNEL to WhatsAppPresets.messagesFor(WhatsAppMode.CHANNEL),
        WhatsAppMode.STATUS to emptyList()
    )

    private val _state = MutableStateFlow(WhatsAppMockupState())
    val state: StateFlow<WhatsAppMockupState> = _state.asStateFlow()

    private val _exportState = MutableStateFlow<WhatsAppExportState>(WhatsAppExportState.Idle)
    val exportState: StateFlow<WhatsAppExportState> = _exportState.asStateFlow()

    fun switchMode(newMode: WhatsAppMode) {
        val current = _state.value
        if (current.mode == newMode) return

        // Persist current mode header & messages before switching
        headersByMode[current.mode] = current.header
        messagesByMode[current.mode] = current.messages

        val nextHeader = headersByMode[newMode] ?: WhatsAppPresets.headerFor(newMode)
        val nextMessages = messagesByMode[newMode] ?: WhatsAppPresets.messagesFor(newMode)

        _state.update {
            it.copy(
                mode = newMode,
                header = nextHeader,
                messages = nextMessages
            )
        }
        _exportState.value = WhatsAppExportState.Idle
    }

    fun setThemeMode(themeMode: WhatsAppThemeMode) {
        _state.update { cur ->
            val updatedSolid = if (cur.wallpaperStyle == WallpaperStyle.SOLID) {
                if (themeMode == WhatsAppThemeMode.DARK && cur.solidWallpaperColorArgb in WhatsAppPalettes.lightSolidWallpapers) {
                    WhatsAppPalettes.darkSolidWallpapers.first()
                } else if (themeMode == WhatsAppThemeMode.LIGHT && cur.solidWallpaperColorArgb in WhatsAppPalettes.darkSolidWallpapers) {
                    WhatsAppPalettes.lightSolidWallpapers.first()
                } else {
                    cur.solidWallpaperColorArgb
                }
            } else {
                cur.solidWallpaperColorArgb
            }
            cur.copy(themeMode = themeMode, solidWallpaperColorArgb = updatedSolid)
        }
    }

    fun setWallpaperStyle(style: WallpaperStyle) {
        _state.update { it.copy(wallpaperStyle = style) }
    }

    fun setSolidWallpaperColor(colorArgb: Long) {
        _state.update { it.copy(wallpaperStyle = WallpaperStyle.SOLID, solidWallpaperColorArgb = colorArgb) }
    }

    fun setCustomWallpaperUri(uri: Uri?) {
        _state.update {
            it.copy(
                wallpaperStyle = if (uri != null) WallpaperStyle.CUSTOM_IMAGE else WallpaperStyle.PATTERN,
                customWallpaperUri = uri?.toString()
            )
        }
    }

    fun updateSystemBar(transform: (SystemBarConfig) -> SystemBarConfig) {
        _state.update { it.copy(systemBar = transform(it.systemBar)) }
    }

    fun updateHeader(transform: (WhatsAppHeaderConfig) -> WhatsAppHeaderConfig) {
        _state.update { cur ->
            val updated = transform(cur.header)
            headersByMode[cur.mode] = updated
            cur.copy(header = updated)
        }
    }

    fun addGroupMember(name: String, colorArgb: Long? = null) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        _state.update { cur ->
            val palette = WhatsAppPalettes.senderColors
            val assignedColor = colorArgb ?: palette[cur.groupMembers.size % palette.size]
            val updatedMembers = cur.groupMembers + GroupMember(name = cleanName, colorArgb = assignedColor)
            val summary = "You, " + updatedMembers.joinToString(", ") { it.name }
            val updatedHeader = if (cur.mode == WhatsAppMode.GROUP_CHAT) {
                cur.header.copy(memberListSummary = summary, subtitle = summary).also {
                    headersByMode[cur.mode] = it
                }
            } else {
                cur.header.copy(memberListSummary = summary)
            }
            cur.copy(groupMembers = updatedMembers, header = updatedHeader)
        }
    }

    fun removeGroupMember(id: String) {
        _state.update { cur ->
            val updatedMembers = cur.groupMembers.filterNot { it.id == id }
            val summary = if (updatedMembers.isEmpty()) "You" else "You, " + updatedMembers.joinToString(", ") { it.name }
            val updatedHeader = if (cur.mode == WhatsAppMode.GROUP_CHAT) {
                cur.header.copy(memberListSummary = summary, subtitle = summary).also {
                    headersByMode[cur.mode] = it
                }
            } else {
                cur.header.copy(memberListSummary = summary)
            }
            cur.copy(groupMembers = updatedMembers, header = updatedHeader)
        }
    }

    fun addMessage(item: WhatsAppMessageItem) {
        _state.update { cur ->
            val updated = cur.messages + item
            messagesByMode[cur.mode] = updated
            cur.copy(messages = updated)
        }
    }

    fun updateMessage(item: WhatsAppMessageItem) {
        _state.update { cur ->
            val updated = cur.messages.map { if (it.id == item.id) item else it }
            messagesByMode[cur.mode] = updated
            cur.copy(messages = updated)
        }
    }

    fun deleteMessage(id: String) {
        _state.update { cur ->
            val updated = cur.messages.filterNot { it.id == id }
            messagesByMode[cur.mode] = updated
            cur.copy(messages = updated)
        }
    }

    fun moveMessage(index: Int, delta: Int) {
        _state.update { cur ->
            val target = index + delta
            if (index !in cur.messages.indices || target !in cur.messages.indices) return@update cur
            val mutable = cur.messages.toMutableList()
            val moved = mutable.removeAt(index)
            mutable.add(target, moved)
            messagesByMode[cur.mode] = mutable
            cur.copy(messages = mutable)
        }
    }

    fun updateStatus(transform: (WhatsAppStatusConfig) -> WhatsAppStatusConfig) {
        _state.update { it.copy(status = transform(it.status)) }
    }

    fun addStatusViewer(name: String, viewedAt: String = "Just now") {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        _state.update { cur ->
            val updatedViewers = listOf(StatusViewer(name = cleanName, viewedAt = viewedAt.ifBlank { "Just now" })) + cur.status.viewers
            cur.copy(
                status = cur.status.copy(
                    viewers = updatedViewers,
                    viewerCount = maxOf(cur.status.viewerCount, updatedViewers.size)
                )
            )
        }
    }

    fun removeStatusViewer(id: String) {
        _state.update { cur ->
            val updatedViewers = cur.status.viewers.filterNot { it.id == id }
            cur.copy(status = cur.status.copy(viewers = updatedViewers))
        }
    }

    fun setExportFormat(format: ExportImageFormat) {
        _state.update { it.copy(exportFormat = format) }
    }

    fun resetCurrentModePreset() {
        _state.update { cur ->
            val defaultHeader = WhatsAppPresets.headerFor(cur.mode)
            val defaultMsgs = WhatsAppPresets.messagesFor(cur.mode)
            headersByMode[cur.mode] = defaultHeader
            messagesByMode[cur.mode] = defaultMsgs
            if (cur.mode == WhatsAppMode.STATUS) {
                cur.copy(status = WhatsAppStatusConfig(), header = defaultHeader)
            } else {
                cur.copy(header = defaultHeader, messages = defaultMsgs)
            }
        }
        _exportState.value = WhatsAppExportState.Idle
    }

    fun exportMockup(format: ExportImageFormat = _state.value.exportFormat) {
        val snapshot = _state.value.copy(exportFormat = format)
        viewModelScope.launch {
            _exportState.value = WhatsAppExportState.Exporting(format)
            val result = WhatsAppMockupRenderer.exportToGallery(getApplication(), snapshot, format)
            _exportState.value = if (result.isSuccess) {
                WhatsAppExportState.Success(
                    outputUri = result.getOrThrow(),
                    details = "Exported ${WhatsAppMockupRenderer.EXPORT_WIDTH}×${WhatsAppMockupRenderer.EXPORT_HEIGHT} ${format.name} to Pictures/MediaDownloader"
                )
            } else {
                WhatsAppExportState.Error(result.exceptionOrNull()?.message ?: "Export failed")
            }
        }
    }

    fun clearExportState() {
        _exportState.value = WhatsAppExportState.Idle
    }
}

