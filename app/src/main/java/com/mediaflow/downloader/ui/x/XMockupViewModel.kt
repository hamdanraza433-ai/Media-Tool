package com.mediaflow.downloader.ui.x

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mediaflow.downloader.util.x.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed class XExportState {
    object Idle : XExportState()
    data class Exporting(val format: XExportFormat) : XExportState()
    data class Success(val outputUri: Uri, val details: String) : XExportState()
    data class Error(val message: String) : XExportState()
}

class XMockupViewModel(application: Application) : AndroidViewModel(application) {

    private val postsByMode = mutableMapOf(
        XMode.SINGLE_POST to XPresets.postsFor(XMode.SINGLE_POST),
        XMode.THREAD to XPresets.postsFor(XMode.THREAD),
        XMode.PROFILE_FEED to XPresets.postsFor(XMode.PROFILE_FEED),
        XMode.REPLY_QUOTE to XPresets.postsFor(XMode.REPLY_QUOTE)
    )

    private val _state = MutableStateFlow(XMockupState())
    val state: StateFlow<XMockupState> = _state.asStateFlow()

    private val _exportState = MutableStateFlow<XExportState>(XExportState.Idle)
    val exportState: StateFlow<XExportState> = _exportState.asStateFlow()

    fun switchMode(newMode: XMode) {
        val current = _state.value
        if (current.mode == newMode) return
        postsByMode[current.mode] = current.posts

        val nextPosts = postsByMode[newMode] ?: XPresets.postsFor(newMode, current.profile)
        _state.update { it.copy(mode = newMode, posts = nextPosts) }
        _exportState.value = XExportState.Idle
    }

    fun setThemeMode(themeMode: XThemeMode) {
        _state.update { it.copy(themeMode = themeMode) }
    }

    fun setShowSinglePostReplies(show: Boolean) {
        _state.update { it.copy(showSinglePostReplies = show) }
    }

    fun updateProfile(transform: (XProfileConfig) -> XProfileConfig) {
        _state.update { cur ->
            val oldHandle = cur.profile.handle
            val updatedProfile = transform(cur.profile)
            // Keep main-author posts synchronized with primary profile identity
            val syncedPosts = cur.posts.map { p ->
                if (p.authorHandle == oldHandle) {
                    p.copy(
                        authorName = updatedProfile.displayName,
                        authorHandle = updatedProfile.handle,
                        avatarUri = updatedProfile.avatarUri,
                        verification = updatedProfile.verification
                    )
                } else {
                    p
                }
            }
            postsByMode[cur.mode] = syncedPosts
            cur.copy(profile = updatedProfile, posts = syncedPosts)
        }
    }

    fun addPost(item: XPostItem) {
        _state.update { cur ->
            val updated = cur.posts + item
            postsByMode[cur.mode] = updated
            cur.copy(posts = updated)
        }
    }

    fun updatePost(item: XPostItem) {
        _state.update { cur ->
            val updated = cur.posts.map { if (it.id == item.id) item else it }
            postsByMode[cur.mode] = updated
            cur.copy(posts = updated)
        }
    }

    fun deletePost(id: String) {
        _state.update { cur ->
            val updated = cur.posts.filterNot { it.id == id }
            postsByMode[cur.mode] = updated
            cur.copy(posts = updated)
        }
    }

    fun movePost(index: Int, delta: Int) {
        _state.update { cur ->
            val target = index + delta
            if (index !in cur.posts.indices || target !in cur.posts.indices) return@update cur
            val mutable = cur.posts.toMutableList()
            val moved = mutable.removeAt(index)
            mutable.add(target, moved)
            postsByMode[cur.mode] = mutable
            cur.copy(posts = mutable)
        }
    }

    fun setExportFormat(format: XExportFormat) {
        _state.update { it.copy(exportFormat = format) }
    }

    fun resetCurrentModePreset() {
        _state.update { cur ->
            val presetPosts = XPresets.postsFor(cur.mode, cur.profile)
            postsByMode[cur.mode] = presetPosts
            cur.copy(posts = presetPosts)
        }
        _exportState.value = XExportState.Idle
    }

    fun exportMockup(format: XExportFormat = _state.value.exportFormat) {
        val snapshot = _state.value.copy(exportFormat = format)
        viewModelScope.launch {
            _exportState.value = XExportState.Exporting(format)
            val result = XMockupRenderer.exportToGallery(getApplication(), snapshot, format)
            _exportState.value = if (result.isSuccess) {
                XExportState.Success(
                    outputUri = result.getOrThrow(),
                    details = "Exported HD X ${snapshot.mode.title} (${format.name}) to Pictures/MediaDownloader"
                )
            } else {
                XExportState.Error(result.exceptionOrNull()?.message ?: "Export failed")
            }
        }
    }
}

