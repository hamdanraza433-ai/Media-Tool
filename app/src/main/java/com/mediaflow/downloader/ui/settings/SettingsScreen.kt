package com.mediaflow.downloader.ui.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationImportant
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SettingsSuggest
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mediaflow.downloader.util.FormatUtils

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = viewModel()
) {
    val context = LocalContext.current

    // Appearance State
    val appTheme by viewModel.appTheme.collectAsState()
    val dynamicColor by viewModel.dynamicColor.collectAsState()

    // Downloads State
    val defaultQuality by viewModel.defaultQuality.collectAsState()
    val defaultVideoFormat by viewModel.defaultVideoFormat.collectAsState()
    val defaultAudioFormat by viewModel.defaultAudioFormat.collectAsState()
    val maxConcurrentDownloads by viewModel.maxConcurrentDownloads.collectAsState()
    val wifiOnly by viewModel.wifiOnly.collectAsState()
    val autoRetryFailed by viewModel.autoRetryFailed.collectAsState()

    // Storage State
    val storageLocation by viewModel.storageLocation.collectAsState()
    val isCustomStorage by viewModel.isCustomStorage.collectAsState()
    val separateFolders by viewModel.separateFoldersByType.collectAsState()
    val cacheSizeBytes by viewModel.cacheSizeBytes.collectAsState()

    // General & Clipboard State
    val autoClipboard by viewModel.autoDetectClipboard.collectAsState()
    val confirmBeforeDownload by viewModel.confirmBeforeDownload.collectAsState()
    val confirmBeforeDelete by viewModel.confirmBeforeDelete.collectAsState()

    // Media Processing State
    val hardwareAcceleration by viewModel.hardwareAcceleration.collectAsState()
    val defaultVideoCodec by viewModel.defaultVideoCodec.collectAsState()
    val fastPresets by viewModel.fastProcessingPresets.collectAsState()

    // Notifications State
    val notifyOnComplete by viewModel.notifyOnComplete.collectAsState()
    val notifyOnFailed by viewModel.notifyOnFailed.collectAsState()
    val notificationSound by viewModel.notificationSound.collectAsState()
    val notificationVibration by viewModel.notificationVibration.collectAsState()

    // Modal Dialog Visibility State
    var showThemeDialog by remember { mutableStateOf(false) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var showVideoFormatDialog by remember { mutableStateOf(false) }
    var showAudioFormatDialog by remember { mutableStateOf(false) }
    var showConcurrentDialog by remember { mutableStateOf(false) }
    var showCodecDialog by remember { mutableStateOf(false) }
    var showLicensesDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showTermsDialog by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    // Folder Picker
    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            viewModel.setCustomStorage(uri)
            Toast.makeText(context, "Download directory updated", Toast.LENGTH_SHORT).show()
        }
    }

    // Permission checks
    val hasNotificationPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    } else {
        NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
    val hasAudioPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // 1. Screen Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column {
                Text(
                    text = "Settings & Preferences",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                )
                Text(
                    text = "Personalize downloads, storage & processing engines",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 2. APPEARANCE
        SettingsGroup(title = "APPEARANCE") {
            SettingsClickableItem(
                icon = Icons.Default.Palette,
                title = "App Theme",
                subtitle = appTheme,
                badge = if (appTheme == "System Default") "Adaptive" else appTheme,
                onClick = { showThemeDialog = true }
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                SettingsDivider()
                SettingsSwitchItem(
                    icon = Icons.Default.ColorLens,
                    title = "Dynamic Colors",
                    subtitle = "Material You wallpaper palette adaptation",
                    checked = dynamicColor,
                    onCheckedChange = { viewModel.setDynamicColor(it) }
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 3. DOWNLOADS
        SettingsGroup(title = "DOWNLOAD PREFERENCES") {
            SettingsClickableItem(
                icon = Icons.Default.HighQuality,
                title = "Default Quality",
                subtitle = defaultQuality,
                badge = defaultQuality,
                onClick = { showQualityDialog = true }
            )

            SettingsDivider()

            SettingsClickableItem(
                icon = Icons.Default.Videocam,
                title = "Default Video Format",
                subtitle = defaultVideoFormat,
                badge = defaultVideoFormat,
                onClick = { showVideoFormatDialog = true }
            )

            SettingsDivider()

            SettingsClickableItem(
                icon = Icons.Default.Audiotrack,
                title = "Default Audio Format",
                subtitle = defaultAudioFormat,
                badge = defaultAudioFormat,
                onClick = { showAudioFormatDialog = true }
            )

            SettingsDivider()

            SettingsClickableItem(
                icon = Icons.Default.Speed,
                title = "Max Concurrent Downloads",
                subtitle = "$maxConcurrentDownloads downloads simultaneously",
                badge = "$maxConcurrentDownloads Tasks",
                onClick = { showConcurrentDialog = true }
            )

            SettingsDivider()

            SettingsSwitchItem(
                icon = Icons.Default.Wifi,
                title = "Download over Wi-Fi Only",
                subtitle = "Prevent downloading over cellular mobile data",
                checked = wifiOnly,
                onCheckedChange = { viewModel.setWifiOnly(it) }
            )

            SettingsDivider()

            SettingsSwitchItem(
                icon = Icons.Default.Refresh,
                title = "Auto-Retry Failed Downloads",
                subtitle = "Automatically retry on temporary connection drops",
                checked = autoRetryFailed,
                onCheckedChange = { viewModel.setAutoRetryFailed(it) }
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 4. STORAGE & FILE LOCATIONS
        SettingsGroup(title = "STORAGE & FILE LOCATIONS") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Storage,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (isCustomStorage) "Custom Folder" else "Default Android MediaStore",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (isCustomStorage) "SAF" else "MediaStore",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            )
                        }
                    }
                    Text(
                        text = storageLocation,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { folderPickerLauncher.launch(null) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(imageVector = Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "Choose Directory", style = MaterialTheme.typography.labelSmall)
                }

                if (isCustomStorage) {
                    TextButton(
                        onClick = {
                            viewModel.resetToDefaultStorage()
                            Toast.makeText(context, "Reset to standard gallery", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Text(text = "Reset", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            SettingsDivider()

            SettingsSwitchItem(
                icon = Icons.Default.FolderCopy,
                title = "Separate by Media Type",
                subtitle = "Store into Movies, Music, and Pictures directories",
                checked = separateFolders,
                onCheckedChange = { viewModel.setSeparateFoldersByType(it) }
            )

            SettingsDivider()

            // App Cache Cleaner
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.CleaningServices,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(text = "Temporary Cache", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                        Text(
                            text = FormatUtils.formatFileSize(cacheSizeBytes),
                            style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                        )
                    }
                }

                FilledTonalButton(
                    onClick = {
                        viewModel.clearCache {
                            Toast.makeText(context, "App cache cleared successfully", Toast.LENGTH_SHORT).show()
                        }
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Clear", fontSize = 12.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 5. GENERAL & CLIPBOARD
        SettingsGroup(title = "GENERAL & CLIPBOARD") {
            SettingsSwitchItem(
                icon = Icons.Default.ContentPaste,
                title = "Auto-Detect Clipboard",
                subtitle = "Detect copied media links upon opening the app",
                checked = autoClipboard,
                onCheckedChange = { viewModel.setAutoDetectClipboard(it) }
            )

            SettingsDivider()

            SettingsSwitchItem(
                icon = Icons.Default.CheckCircle,
                title = "Confirm Before Download",
                subtitle = "Show format and destination prompt before starting",
                checked = confirmBeforeDownload,
                onCheckedChange = { viewModel.setConfirmBeforeDownload(it) }
            )

            SettingsDivider()

            SettingsSwitchItem(
                icon = Icons.Default.DeleteOutline,
                title = "Confirm Before Delete",
                subtitle = "Prompt for confirmation when deleting downloaded files",
                checked = confirmBeforeDelete,
                onCheckedChange = { viewModel.setConfirmBeforeDelete(it) }
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 6. MEDIA PROCESSING ENGINE
        SettingsGroup(title = "MEDIA PROCESSING ENGINE") {
            SettingsSwitchItem(
                icon = Icons.Default.Memory,
                title = "Hardware Acceleration",
                subtitle = "Use device GPU/VPU hardware decoders for fast FFmpeg processing",
                checked = hardwareAcceleration,
                onCheckedChange = { viewModel.setHardwareAcceleration(it) }
            )

            SettingsDivider()

            SettingsClickableItem(
                icon = Icons.Default.SettingsSuggest,
                title = "Default Video Codec",
                subtitle = defaultVideoCodec,
                badge = defaultVideoCodec,
                onClick = { showCodecDialog = true }
            )

            SettingsDivider()

            SettingsSwitchItem(
                icon = Icons.Default.Bolt,
                title = "Fast Processing Presets",
                subtitle = "Optimize for fast processing speed with reasonable file size",
                checked = fastPresets,
                onCheckedChange = { viewModel.setFastProcessingPresets(it) }
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 7. NOTIFICATIONS
        SettingsGroup(title = "NOTIFICATIONS") {
            SettingsSwitchItem(
                icon = Icons.Default.NotificationsActive,
                title = "Download Completed",
                subtitle = "Show notification when a download finishes",
                checked = notifyOnComplete,
                onCheckedChange = { viewModel.setNotifyOnComplete(it) }
            )

            SettingsDivider()

            SettingsSwitchItem(
                icon = Icons.Default.NotificationImportant,
                title = "Download Failed",
                subtitle = "Show notification if a download encounters an error",
                checked = notifyOnFailed,
                onCheckedChange = { viewModel.setNotifyOnFailed(it) }
            )

            SettingsDivider()

            SettingsSwitchItem(
                icon = Icons.AutoMirrored.Filled.VolumeUp,
                title = "Notification Sound",
                subtitle = "Play sound alert when download concludes",
                checked = notificationSound,
                onCheckedChange = { viewModel.setNotificationSound(it) }
            )

            SettingsDivider()

            SettingsSwitchItem(
                icon = Icons.Default.Vibration,
                title = "Notification Vibration",
                subtitle = "Vibrate device upon download completion",
                checked = notificationVibration,
                onCheckedChange = { viewModel.setNotificationVibration(it) }
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 8. PRIVACY & PERMISSIONS
        SettingsGroup(title = "PRIVACY & SYSTEM PERMISSIONS") {
            PermissionRow(
                icon = Icons.Default.Storage,
                name = "Storage Access",
                status = "Granted (MediaStore API)",
                isGranted = true
            )

            SettingsDivider()

            PermissionRow(
                icon = Icons.Default.Notifications,
                name = "Notifications",
                status = if (hasNotificationPermission) "Granted" else "Requires Permission",
                isGranted = hasNotificationPermission
            )

            SettingsDivider()

            PermissionRow(
                icon = Icons.Default.Mic,
                name = "Microphone (Voice Tools)",
                status = if (hasAudioPermission) "Granted" else "Optional / When Needed",
                isGranted = hasAudioPermission
            )

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                onClick = {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                    context.startActivity(intent)
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Open App System Settings", style = MaterialTheme.typography.labelSmall)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 9. ABOUT & LEGAL
        SettingsGroup(title = "ABOUT MEDIAFLOW") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = "MediaFlow Downloader & Studio",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Version 1.0.0 (Build 100 • Production Release)",
                        style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Universal high-performance media downloader, video processor, audio workstation, and image studio for Android. Completely private, on-device extraction and transformation with zero telemetry or data harvesting.",
                style = MaterialTheme.typography.bodySmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 18.sp
                )
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { showLicensesDialog = true },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(imageVector = Icons.Default.Description, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Licenses", fontSize = 11.sp)
                }

                OutlinedButton(
                    onClick = { showPrivacyDialog = true },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(imageVector = Icons.Default.Security, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Privacy", fontSize = 11.sp)
                }

                OutlinedButton(
                    onClick = { showTermsDialog = true },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(imageVector = Icons.Default.Policy, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Terms", fontSize = 11.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))
    }

    // ==================== DIALOGS ====================

    // Dialog: App Theme
    if (showThemeDialog) {
        val themes = listOf("System Default", "Dark", "Light")
        SelectionDialog(
            title = "Choose App Theme",
            options = themes,
            selected = appTheme,
            onSelect = {
                viewModel.setAppTheme(it)
                showThemeDialog = false
            },
            onDismiss = { showThemeDialog = false }
        )
    }

    // Dialog: Default Quality
    if (showQualityDialog) {
        val qualities = listOf(
            "Best Available",
            "1080p Full HD",
            "720p HD",
            "480p",
            "360p",
            "Audio Only (MP3)"
        )
        SelectionDialog(
            title = "Default Media Quality",
            options = qualities,
            selected = defaultQuality,
            onSelect = {
                viewModel.setDefaultQuality(it)
                showQualityDialog = false
            },
            onDismiss = { showQualityDialog = false }
        )
    }

    // Dialog: Video Format
    if (showVideoFormatDialog) {
        val formats = listOf("MP4", "WEBM", "MKV")
        SelectionDialog(
            title = "Default Video Format",
            options = formats,
            selected = defaultVideoFormat,
            onSelect = {
                viewModel.setDefaultVideoFormat(it)
                showVideoFormatDialog = false
            },
            onDismiss = { showVideoFormatDialog = false }
        )
    }

    // Dialog: Audio Format
    if (showAudioFormatDialog) {
        val formats = listOf("MP3", "M4A", "AAC", "OGG", "WAV", "FLAC")
        SelectionDialog(
            title = "Default Audio Format",
            options = formats,
            selected = defaultAudioFormat,
            onSelect = {
                viewModel.setDefaultAudioFormat(it)
                showAudioFormatDialog = false
            },
            onDismiss = { showAudioFormatDialog = false }
        )
    }

    // Dialog: Max Concurrent Downloads
    if (showConcurrentDialog) {
        val counts = listOf("1 Download", "2 Downloads", "3 Downloads", "4 Downloads", "5 Downloads")
        AlertDialog(
            onDismissRequest = { showConcurrentDialog = false },
            title = { Text("Max Concurrent Downloads", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    counts.forEachIndexed { index, label ->
                        val count = index + 1
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    viewModel.setMaxConcurrentDownloads(count)
                                    showConcurrentDialog = false
                                }
                                .padding(vertical = 12.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(text = label, style = MaterialTheme.typography.bodyMedium)
                            if (maxConcurrentDownloads == count) {
                                Icon(imageVector = Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            },
            confirmButton = {}
        )
    }

    // Dialog: Video Codec
    if (showCodecDialog) {
        val codecs = listOf("Auto (Fastest)", "H.264 / AVC", "H.265 / HEVC", "VP9")
        SelectionDialog(
            title = "Default Video Transcoding Codec",
            options = codecs,
            selected = defaultVideoCodec,
            onSelect = {
                viewModel.setDefaultVideoCodec(it)
                showCodecDialog = false
            },
            onDismiss = { showCodecDialog = false }
        )
    }

    // Dialog: Open Source Licenses
    if (showLicensesDialog) {
        AlertDialog(
            onDismissRequest = { showLicensesDialog = false },
            title = { Text("Open Source Licenses", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 4.dp)
                ) {
                    LicenseItem(name = "Android Jetpack & Compose", license = "Apache License 2.0")
                    LicenseItem(name = "FFmpeg", license = "LGPL v2.1+ / GPL v2+")
                    LicenseItem(name = "Google ML Kit Selfie Segmentation", license = "Android Software Development Kit Terms")
                    LicenseItem(name = "Coil Image Loader", license = "Apache License 2.0")
                    LicenseItem(name = "ExoPlayer / AndroidX Media3", license = "Apache License 2.0")
                    LicenseItem(name = "Square OkHttp", license = "Apache License 2.0")
                    LicenseItem(name = "AndroidSVG", license = "Apache License 2.0")
                    LicenseItem(name = "Kotlinx Coroutines", license = "Apache License 2.0")
                }
            },
            confirmButton = {
                TextButton(onClick = { showLicensesDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    // Dialog: Privacy Policy
    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacy Policy", fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = "1. Zero Data Collection:\nMediaFlow Downloader does not collect, track, or share any personal data, media links, files, or telemetry.\n\n" +
                                "2. Local On-Device Processing:\nAll downloads, transcoding, audio extraction, image modifications, and AI background removals are performed 100% locally on your device.\n\n" +
                                "3. Storage & Permissions:\nStorage permissions are strictly used to read and save user-selected files into your Android media library or chosen directory.",
                        style = MaterialTheme.typography.bodySmall,
                        lineHeight = 18.sp
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) {
                    Text("I Understand")
                }
            }
        )
    }

    // Dialog: Terms of Service
    if (showTermsDialog) {
        AlertDialog(
            onDismissRequest = { showTermsDialog = false },
            title = { Text("Terms of Service", fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = "MediaFlow Downloader is a general-purpose utility designed for personal backup, processing, and media management of content you own or have permission to access.\n\n" +
                                "Users are solely responsible for ensuring their usage complies with relevant intellectual property laws, terms of service of respective media hosts, and local copyright regulations.",
                        style = MaterialTheme.typography.bodySmall,
                        lineHeight = 18.sp
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showTermsDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}

// ==================== REUSABLE SETTINGS SUBCOMPONENTS ====================

@Composable
private fun SettingsGroup(
    title: String,
    content: @Composable () -> Unit
) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                color = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
        )

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 10.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    )
}

@Composable
private fun SettingsClickableItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badge: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
        }

        if (badge != null) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                )
            }
        }
    }
}

@Composable
private fun SettingsSwitchItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(text = title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant))
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    name: String,
    status: String,
    isGranted: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isGranted) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
            Text(
                text = status,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = if (isGranted) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Medium
                )
            )
        }
        Icon(
            imageVector = if (isGranted) Icons.Default.CheckCircle else Icons.Default.Lock,
            contentDescription = null,
            tint = if (isGranted) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun SelectionDialog(
    title: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                options.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelect(option) }
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = option, style = MaterialTheme.typography.bodyMedium)
                        if (selected == option) {
                            Icon(imageVector = Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        },
        confirmButton = {}
    )
}

@Composable
private fun LicenseItem(name: String, license: String) {
    Column(modifier = Modifier.padding(vertical = 6.dp)) {
        Text(text = name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Text(text = license, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
