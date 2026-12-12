package com.mediaflow.downloader.ui.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mediaflow.downloader.MediaFlowApplication
import com.mediaflow.downloader.util.FormatUtils
import com.mediaflow.downloader.util.MediaStoreUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class SettingsViewModel : ViewModel() {

    private val prefs = MediaFlowApplication.instance.getSharedPreferences("mediaflow_settings", Context.MODE_PRIVATE)
    private val repository = MediaFlowApplication.instance.downloadRepository

    // Storage
    private val _storageLocation = MutableStateFlow(
        MediaStoreUtils.getStorageDisplayPath(MediaFlowApplication.instance)
    )
    val storageLocation: StateFlow<String> = _storageLocation.asStateFlow()

    private val _isCustomStorage = MutableStateFlow(
        MediaStoreUtils.getCustomStorageUri(MediaFlowApplication.instance) != null
    )
    val isCustomStorage: StateFlow<Boolean> = _isCustomStorage.asStateFlow()

    private val _separateFoldersByType = MutableStateFlow(prefs.getBoolean("separate_folders", true))
    val separateFoldersByType: StateFlow<Boolean> = _separateFoldersByType.asStateFlow()

    private val _cacheSizeBytes = MutableStateFlow(0L)
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()

    init {
        refreshCacheSize()
    }

    fun setCustomStorage(uri: Uri?) {
        MediaStoreUtils.setCustomStorageUri(MediaFlowApplication.instance, uri)
        _storageLocation.value = MediaStoreUtils.getStorageDisplayPath(MediaFlowApplication.instance)
        _isCustomStorage.value = uri != null
    }

    fun resetToDefaultStorage() {
        setCustomStorage(null)
    }

    fun setSeparateFoldersByType(enabled: Boolean) {
        _separateFoldersByType.value = enabled
        prefs.edit().putBoolean("separate_folders", enabled).apply()
    }

    fun refreshCacheSize() {
        viewModelScope.launch(Dispatchers.IO) {
            val context = MediaFlowApplication.instance
            var total = 0L
            try {
                context.cacheDir?.walkTopDown()?.forEach { if (it.isFile) total += it.length() }
                context.externalCacheDir?.walkTopDown()?.forEach { if (it.isFile) total += it.length() }
            } catch (_: Exception) {}
            _cacheSizeBytes.value = total
        }
    }

    fun clearCache(onCleared: () -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            val context = MediaFlowApplication.instance
            try {
                context.cacheDir?.listFiles()?.forEach { it.deleteRecursively() }
                context.externalCacheDir?.listFiles()?.forEach { it.deleteRecursively() }
            } catch (_: Exception) {}
            refreshCacheSize()
            withContext(Dispatchers.Main) {
                onCleared()
            }
        }
    }

    // Appearance
    private val _appTheme = MutableStateFlow(prefs.getString("app_theme", "System Default") ?: "System Default")
    val appTheme: StateFlow<String> = _appTheme.asStateFlow()

    private val _dynamicColor = MutableStateFlow(prefs.getBoolean("dynamic_color", false))
    val dynamicColor: StateFlow<Boolean> = _dynamicColor.asStateFlow()

    fun setAppTheme(theme: String) {
        _appTheme.value = theme
        prefs.edit().putString("app_theme", theme).apply()
    }

    fun setDynamicColor(enabled: Boolean) {
        _dynamicColor.value = enabled
        prefs.edit().putBoolean("dynamic_color", enabled).apply()
    }

    // Download Preferences
    private val _defaultQuality = MutableStateFlow(prefs.getString("default_quality", "Best Available") ?: "Best Available")
    val defaultQuality: StateFlow<String> = _defaultQuality.asStateFlow()

    private val _defaultVideoFormat = MutableStateFlow(prefs.getString("default_video_format", "MP4") ?: "MP4")
    val defaultVideoFormat: StateFlow<String> = _defaultVideoFormat.asStateFlow()

    private val _defaultAudioFormat = MutableStateFlow(prefs.getString("default_audio_format", "MP3") ?: "MP3")
    val defaultAudioFormat: StateFlow<String> = _defaultAudioFormat.asStateFlow()

    private val _maxConcurrentDownloads = MutableStateFlow(prefs.getInt("max_concurrent_downloads", 3))
    val maxConcurrentDownloads: StateFlow<Int> = _maxConcurrentDownloads.asStateFlow()

    private val _wifiOnly = MutableStateFlow(prefs.getBoolean("wifi_only", false))
    val wifiOnly: StateFlow<Boolean> = _wifiOnly.asStateFlow()

    private val _autoRetryFailed = MutableStateFlow(prefs.getBoolean("auto_retry_failed", true))
    val autoRetryFailed: StateFlow<Boolean> = _autoRetryFailed.asStateFlow()

    fun setDefaultQuality(quality: String) {
        _defaultQuality.value = quality
        prefs.edit().putString("default_quality", quality).apply()
    }

    fun setDefaultVideoFormat(format: String) {
        _defaultVideoFormat.value = format
        prefs.edit().putString("default_video_format", format).apply()
    }

    fun setDefaultAudioFormat(format: String) {
        _defaultAudioFormat.value = format
        prefs.edit().putString("default_audio_format", format).apply()
    }

    fun setMaxConcurrentDownloads(count: Int) {
        _maxConcurrentDownloads.value = count
        prefs.edit().putInt("max_concurrent_downloads", count).apply()
    }

    fun setWifiOnly(enabled: Boolean) {
        _wifiOnly.value = enabled
        prefs.edit().putBoolean("wifi_only", enabled).apply()
    }

    fun setAutoRetryFailed(enabled: Boolean) {
        _autoRetryFailed.value = enabled
        prefs.edit().putBoolean("auto_retry_failed", enabled).apply()
    }

    // General & Clipboard
    private val _autoDetectClipboard = MutableStateFlow(prefs.getBoolean("auto_clipboard", true))
    val autoDetectClipboard: StateFlow<Boolean> = _autoDetectClipboard.asStateFlow()

    private val _confirmBeforeDownload = MutableStateFlow(prefs.getBoolean("confirm_before_download", false))
    val confirmBeforeDownload: StateFlow<Boolean> = _confirmBeforeDownload.asStateFlow()

    private val _confirmBeforeDelete = MutableStateFlow(prefs.getBoolean("confirm_before_delete", true))
    val confirmBeforeDelete: StateFlow<Boolean> = _confirmBeforeDelete.asStateFlow()

    fun setAutoDetectClipboard(enabled: Boolean) {
        _autoDetectClipboard.value = enabled
        prefs.edit().putBoolean("auto_clipboard", enabled).apply()
    }

    fun setConfirmBeforeDownload(enabled: Boolean) {
        _confirmBeforeDownload.value = enabled
        prefs.edit().putBoolean("confirm_before_download", enabled).apply()
    }

    fun setConfirmBeforeDelete(enabled: Boolean) {
        _confirmBeforeDelete.value = enabled
        prefs.edit().putBoolean("confirm_before_delete", enabled).apply()
    }

    // Media Processing
    private val _hardwareAcceleration = MutableStateFlow(prefs.getBoolean("hardware_acceleration", true))
    val hardwareAcceleration: StateFlow<Boolean> = _hardwareAcceleration.asStateFlow()

    private val _defaultVideoCodec = MutableStateFlow(prefs.getString("default_video_codec", "Auto (Fastest)") ?: "Auto (Fastest)")
    val defaultVideoCodec: StateFlow<String> = _defaultVideoCodec.asStateFlow()

    private val _fastProcessingPresets = MutableStateFlow(prefs.getBoolean("fast_presets", true))
    val fastProcessingPresets: StateFlow<Boolean> = _fastProcessingPresets.asStateFlow()

    fun setHardwareAcceleration(enabled: Boolean) {
        _hardwareAcceleration.value = enabled
        prefs.edit().putBoolean("hardware_acceleration", enabled).apply()
    }

    fun setDefaultVideoCodec(codec: String) {
        _defaultVideoCodec.value = codec
        prefs.edit().putString("default_video_codec", codec).apply()
    }

    fun setFastProcessingPresets(enabled: Boolean) {
        _fastProcessingPresets.value = enabled
        prefs.edit().putBoolean("fast_presets", enabled).apply()
    }

    // Notifications
    private val _notifyOnComplete = MutableStateFlow(prefs.getBoolean("notify_on_complete", true))
    val notifyOnComplete: StateFlow<Boolean> = _notifyOnComplete.asStateFlow()

    private val _notifyOnFailed = MutableStateFlow(prefs.getBoolean("notify_on_failed", true))
    val notifyOnFailed: StateFlow<Boolean> = _notifyOnFailed.asStateFlow()

    private val _notificationSound = MutableStateFlow(prefs.getBoolean("notification_sound", true))
    val notificationSound: StateFlow<Boolean> = _notificationSound.asStateFlow()

    private val _notificationVibration = MutableStateFlow(prefs.getBoolean("notification_vibration", true))
    val notificationVibration: StateFlow<Boolean> = _notificationVibration.asStateFlow()

    fun setNotifyOnComplete(enabled: Boolean) {
        _notifyOnComplete.value = enabled
        prefs.edit().putBoolean("notify_on_complete", enabled).apply()
    }

    fun setNotifyOnFailed(enabled: Boolean) {
        _notifyOnFailed.value = enabled
        prefs.edit().putBoolean("notify_on_failed", enabled).apply()
    }

    fun setNotificationSound(enabled: Boolean) {
        _notificationSound.value = enabled
        prefs.edit().putBoolean("notification_sound", enabled).apply()
    }

    fun setNotificationVibration(enabled: Boolean) {
        _notificationVibration.value = enabled
        prefs.edit().putBoolean("notification_vibration", enabled).apply()
    }

    // Repository operations
    fun clearAllHistory(deleteFiles: Boolean) {
        viewModelScope.launch {
            repository.clearHistory(deleteFiles)
        }
    }
}
