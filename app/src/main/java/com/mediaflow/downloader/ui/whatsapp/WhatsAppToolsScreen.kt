package com.mediaflow.downloader.ui.whatsapp

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mediaflow.downloader.util.MediaStoreUtils
import com.mediaflow.downloader.util.whatsapp.*
import kotlin.random.Random

@Composable
fun WhatsAppToolsScreen(
    modifier: Modifier = Modifier,
    viewModel: WhatsAppMockupViewModel = viewModel()
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsState()
    val exportState by viewModel.exportState.collectAsState()

    var editorTab by remember { mutableIntStateOf(0) } // 0 = Content, 1 = Header, 2 = Wallpaper, 3 = System Bar
    var showFullPreview by remember { mutableStateOf(false) }
    var editingMessage by remember { mutableStateOf<WhatsAppMessageItem?>(null) }
    var showMessageDialog by remember { mutableStateOf(false) }

    // Pickers
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            if (state.mode == WhatsAppMode.STATUS) {
                viewModel.updateStatus { st -> st.copy(avatarUri = it.toString()) }
            } else {
                viewModel.updateHeader { hdr -> hdr.copy(avatarUri = it.toString()) }
            }
        }
    }

    val wallpaperPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { viewModel.setCustomWallpaperUri(it) }
    }

    val statusImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            viewModel.updateStatus { st ->
                st.copy(statusType = StatusType.MEDIA, mediaUri = it.toString(), isVideoMedia = false)
            }
        }
    }

    val statusVideoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            viewModel.updateStatus { st ->
                st.copy(statusType = StatusType.MEDIA, mediaUri = it.toString(), isVideoMedia = true)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Mode Switcher + Reset Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                WhatsAppMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.mode == mode,
                        onClick = { viewModel.switchMode(mode) },
                        label = { Text(mode.title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                    )
                }
            }
            IconButton(onClick = {
                viewModel.resetCurrentModePreset()
                Toast.makeText(context, "Reset ${state.mode.title} preset", Toast.LENGTH_SHORT).show()
            }) {
                Icon(Icons.Default.Refresh, contentDescription = "Reset Preset")
            }
        }

        // 2. Live Preview + Export Controls Panel
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Live ${state.mode.title} Preview",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    TextButton(onClick = { showFullPreview = true }) {
                        Icon(Icons.Default.Fullscreen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Full View", fontSize = 12.sp)
                    }
                }

                WhatsAppLivePreview(
                    state = state,
                    modifier = Modifier.width(210.dp),
                    onPreviewClick = { showFullPreview = true }
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ExportImageFormat.entries.forEach { fmt ->
                        FilterChip(
                            selected = state.exportFormat == fmt,
                            onClick = { viewModel.setExportFormat(fmt) },
                            label = { Text(fmt.name, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                        )
                    }

                    Button(
                        onClick = { viewModel.exportMockup(state.exportFormat) },
                        enabled = exportState !is WhatsAppExportState.Exporting,
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00A884)),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (exportState is WhatsAppExportState.Exporting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Rendering...", fontSize = 13.sp)
                        } else {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save ${state.exportFormat.name}", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                when (val es = exportState) {
                    is WhatsAppExportState.Success -> {
                        Spacer(modifier = Modifier.height(10.dp))
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(es.details, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { MediaStoreUtils.openMediaFile(context, es.outputUri.toString(), state.exportFormat.mimeType) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("View", fontSize = 12.sp)
                                    }
                                    OutlinedButton(
                                        onClick = { MediaStoreUtils.shareMediaFile(context, es.outputUri.toString(), state.exportFormat.mimeType, "Share WhatsApp Mockup") },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Share", fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }

                    is WhatsAppExportState.Error -> {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(es.message, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                        }
                    }

                    else -> Unit
                }
            }
        }

        // 3. Customization Tabs
        val tabTitles = if (state.mode == WhatsAppMode.STATUS) {
            listOf("Status", "Viewers", "Theme", "System Bar")
        } else {
            listOf(if (state.mode == WhatsAppMode.CHANNEL) "Posts" else "Messages", "Header", "Wallpaper", "System Bar")
        }

        TabRow(selectedTabIndex = editorTab) {
            tabTitles.forEachIndexed { idx, title ->
                Tab(
                    selected = editorTab == idx,
                    onClick = { editorTab = idx },
                    text = { Text(title, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }
        }

        // 4. Tab Panel Contents
        when (editorTab) {
            0 -> {
                if (state.mode == WhatsAppMode.STATUS) {
                    StatusEditorSection(
                        state = state,
                        onPickAvatar = { avatarPicker.launch("image/*") },
                        onPickMediaImage = { statusImagePicker.launch("image/*") },
                        onPickMediaVideo = { statusVideoPicker.launch("video/*") },
                        viewModel = viewModel
                    )
                } else {
                    MessagesEditorSection(
                        state = state,
                        onAddNew = {
                            val defaultRole = if (state.mode == WhatsAppMode.CHANNEL) MessageRole.INCOMING else MessageRole.OUTGOING
                            val firstMember = state.groupMembers.firstOrNull()
                            editingMessage = WhatsAppMessageItem(
                                role = defaultRole,
                                senderName = when (state.mode) {
                                    WhatsAppMode.CHANNEL -> state.header.title
                                    WhatsAppMode.GROUP_CHAT -> firstMember?.name ?: "Member"
                                    else -> state.header.title
                                },
                                senderColorArgb = firstMember?.colorArgb ?: 0xFF00A884L,
                                text = "New message preview",
                                timestamp = state.systemBar.timeText.ifBlank { "9:42" } + " AM"
                            )
                            showMessageDialog = true
                        },
                        onEdit = { msg ->
                            editingMessage = msg
                            showMessageDialog = true
                        },
                        onMoveUp = { idx -> viewModel.moveMessage(idx, -1) },
                        onMoveDown = { idx -> viewModel.moveMessage(idx, 1) },
                        onDelete = { id -> viewModel.deleteMessage(id) }
                    )
                }
            }

            1 -> {
                if (state.mode == WhatsAppMode.STATUS) {
                    StatusViewersSection(state = state, viewModel = viewModel)
                } else {
                    HeaderAndGroupEditorSection(
                        state = state,
                        onPickAvatar = { avatarPicker.launch("image/*") },
                        viewModel = viewModel
                    )
                }
            }

            2 -> {
                ThemeAndWallpaperEditorSection(
                    state = state,
                    onPickWallpaper = { wallpaperPicker.launch("image/*") },
                    viewModel = viewModel
                )
            }

            3 -> {
                SystemBarEditorSection(state = state, viewModel = viewModel)
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }

    // Full-screen Preview Dialog
    if (showFullPreview) {
        Dialog(
            onDismissRequest = { showFullPreview = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.92f))
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                WhatsAppLivePreview(
                    state = state,
                    modifier = Modifier.fillMaxWidth(0.92f)
                )
                IconButton(
                    onClick = { showFullPreview = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f))
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                }
            }
        }
    }

    // Add / Edit Message Dialog
    if (showMessageDialog && editingMessage != null) {
        MessageEditorDialog(
            initialItem = editingMessage!!,
            mode = state.mode,
            groupMembers = state.groupMembers,
            isNew = state.messages.none { it.id == editingMessage!!.id },
            onDismiss = { showMessageDialog = false },
            onSave = { saved ->
                if (state.messages.any { it.id == saved.id }) {
                    viewModel.updateMessage(saved)
                } else {
                    viewModel.addMessage(saved)
                }
                showMessageDialog = false
            }
        )
    }
}

@Composable
private fun MessagesEditorSection(
    state: WhatsAppMockupState,
    onAddNew: () -> Unit,
    onEdit: (WhatsAppMessageItem) -> Unit,
    onMoveUp: (Int) -> Unit,
    onMoveDown: (Int) -> Unit,
    onDelete: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = onAddNew,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(if (state.mode == WhatsAppMode.CHANNEL) "Add Channel Post" else "Add Message")
        }

        if (state.messages.isEmpty()) {
            Text(
                text = "No items yet. Tap above to add messages or posts.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        }

        state.messages.forEachIndexed { idx, msg ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        val badge = buildString {
                            if (state.mode != WhatsAppMode.CHANNEL) {
                                append(if (msg.role == MessageRole.OUTGOING) "Sent" else msg.senderName.ifBlank { "Received" })
                            } else {
                                append("Post")
                            }
                            append(" • ${msg.contentType.title} • ${msg.timestamp}")
                            if (msg.isPinned) append(" • Pinned")
                            if (msg.isEdited) append(" • Edited")
                        }
                        Text(badge, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(2.dp))
                        val summary = when (msg.contentType) {
                            MessageContentType.VOICE_NOTE -> "Voice Note (${msg.voiceDuration})"
                            MessageContentType.DOCUMENT -> "${msg.documentName} (${msg.documentMeta})"
                            MessageContentType.IMAGE -> msg.text.ifBlank { if (msg.isVideoAttachment) "Video Attachment" else "Photo Attachment" }
                            MessageContentType.TEXT -> msg.text
                        }
                        Text(summary, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }

                    IconButton(onClick = { onMoveUp(idx) }, enabled = idx > 0) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = "Move Up", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { onMoveDown(idx) }, enabled = idx < state.messages.lastIndex) {
                        Icon(Icons.Default.ArrowDownward, contentDescription = "Move Down", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { onEdit(msg) }) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { onDelete(msg.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderAndGroupEditorSection(
    state: WhatsAppMockupState,
    onPickAvatar: () -> Unit,
    viewModel: WhatsAppMockupViewModel
) {
    var newMemberName by remember { mutableStateOf("") }
    var newMemberColor by remember { mutableLongStateOf(WhatsAppPalettes.senderColors.first()) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onPickAvatar, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (state.header.avatarUri != null) "Change Avatar" else "Pick Avatar")
            }
            if (state.header.avatarUri != null) {
                OutlinedButton(onClick = { viewModel.updateHeader { it.copy(avatarUri = null) } }) {
                    Text("Clear")
                }
            }
        }

            OutlinedTextField(
                value = state.header.title,
                onValueChange = { v -> viewModel.updateHeader { it.copy(title = v) } },
                label = {
                    Text(
                        when (state.mode) {
                            WhatsAppMode.GROUP_CHAT -> "Group Name"
                            WhatsAppMode.CHANNEL -> "Channel Name"
                            else -> "Contact Name"
                        }
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

        if (state.mode == WhatsAppMode.CHANNEL) {
            OutlinedTextField(
                value = state.header.followerCountText,
                onValueChange = { v -> viewModel.updateHeader { it.copy(followerCountText = v, subtitle = v) } },
                label = { Text("Follower Count (e.g. 1.4M followers)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Verified Channel Badge", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Switch(
                    checked = state.header.isVerifiedChannel,
                    onCheckedChange = { checked -> viewModel.updateHeader { it.copy(isVerifiedChannel = checked) } }
                )
            }
        } else {
            OutlinedTextField(
                value = state.header.subtitle,
                onValueChange = { v -> viewModel.updateHeader { it.copy(subtitle = v) } },
                label = { Text(if (state.mode == WhatsAppMode.GROUP_CHAT) "Subtitle / Member List" else "Subtitle / Last Seen") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("online", "typing...", "recording audio...", "last seen today at 2:15 PM").forEach { preset ->
                    FilterChip(
                        selected = state.header.subtitle == preset,
                        onClick = { viewModel.updateHeader { it.copy(subtitle = preset) } },
                        label = { Text(preset, fontSize = 11.sp) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Show Video Call Icon", fontSize = 13.sp)
                Switch(
                    checked = state.header.showVideoCall,
                    onCheckedChange = { c -> viewModel.updateHeader { it.copy(showVideoCall = c) } }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Show Voice Call Icon", fontSize = 13.sp)
                Switch(
                    checked = state.header.showVoiceCall,
                    onCheckedChange = { c -> viewModel.updateHeader { it.copy(showVoiceCall = c) } }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Classic Green Header", fontSize = 13.sp)
                Switch(
                    checked = state.header.useClassicTealHeader,
                    onCheckedChange = { c -> viewModel.updateHeader { it.copy(useClassicTealHeader = c) } }
                )
            }
        }

        if (state.mode == WhatsAppMode.GROUP_CHAT) {
            Spacer(modifier = Modifier.height(4.dp))
            Text("Group Members & Colors", fontWeight = FontWeight.Bold, fontSize = 14.sp)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = newMemberName,
                    onValueChange = { newMemberName = it },
                    label = { Text("Add Member") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = {
                    if (newMemberName.isNotBlank()) {
                        viewModel.addGroupMember(newMemberName, newMemberColor)
                        newMemberName = ""
                    }
                }) {
                    Text("Add")
                }
            }

            ColorDotPicker(
                colors = WhatsAppPalettes.senderColors,
                selectedColorArgb = newMemberColor,
                onSelect = { newMemberColor = it }
            )

            state.groupMembers.forEach { member ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(Color(member.colorArgb))
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(member.name, modifier = Modifier.weight(1f), fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    IconButton(onClick = { viewModel.removeGroupMember(member.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Remove", modifier = Modifier.size(17.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusEditorSection(
    state: WhatsAppMockupState,
    onPickAvatar: () -> Unit,
    onPickMediaImage: () -> Unit,
    onPickMediaVideo: () -> Unit,
    viewModel: WhatsAppMockupViewModel
) {
    val st = state.status
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusType.entries.forEach { t ->
                FilterChip(
                    selected = st.statusType == t,
                    onClick = { viewModel.updateStatus { it.copy(statusType = t) } },
                    label = { Text(t.title, fontSize = 12.sp) }
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = st.userName,
                onValueChange = { v -> viewModel.updateStatus { it.copy(userName = v) } },
                label = { Text("Poster Name") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = st.timestamp,
                onValueChange = { v -> viewModel.updateStatus { it.copy(timestamp = v) } },
                label = { Text("Timestamp") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        Button(onClick = onPickAvatar, modifier = Modifier.fillMaxWidth()) {
            Text("Pick Status Poster Avatar")
        }

        if (st.statusType == StatusType.TEXT) {
            OutlinedTextField(
                value = st.textContent,
                onValueChange = { v -> viewModel.updateStatus { it.copy(textContent = v) } },
                label = { Text("Status Text") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp)
            )

            Text("Background Color", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            ColorDotPicker(
                colors = WhatsAppPalettes.statusBackgrounds,
                selectedColorArgb = st.backgroundColorArgb,
                onSelect = { c -> viewModel.updateStatus { it.copy(backgroundColorArgb = c) } }
            )

            Text("Font Style", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusFontStyle.entries.forEach { f ->
                    FilterChip(
                        selected = st.fontStyle == f,
                        onClick = { viewModel.updateStatus { it.copy(fontStyle = f) } },
                        label = { Text(f.title, fontSize = 12.sp) }
                    )
                }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onPickMediaImage, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pick Image")
                }
                OutlinedButton(onClick = onPickMediaVideo, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pick Video")
                }
            }
            OutlinedTextField(
                value = st.mediaCaption,
                onValueChange = { v -> viewModel.updateStatus { it.copy(mediaCaption = v) } },
                label = { Text("Media Caption") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun StatusViewersSection(
    state: WhatsAppMockupState,
    viewModel: WhatsAppMockupViewModel
) {
    val st = state.status
    var viewerName by remember { mutableStateOf("") }
    var viewerTime by remember { mutableStateOf("Just now") }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Show Viewer List Overlay", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Switch(
                checked = st.showViewerSheet,
                onCheckedChange = { c -> viewModel.updateStatus { it.copy(showViewerSheet = c) } }
            )
        }

        Text("Total Viewer Count: ${st.viewerCount}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Slider(
            value = st.viewerCount.toFloat().coerceIn(0f, 500f),
            onValueChange = { v -> viewModel.updateStatus { it.copy(viewerCount = v.toInt()) } },
            valueRange = 0f..500f
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = viewerName,
                onValueChange = { viewerName = it },
                label = { Text("Viewer Name") },
                singleLine = true,
                modifier = Modifier.weight(1.2f)
            )
            OutlinedTextField(
                value = viewerTime,
                onValueChange = { viewerTime = it },
                label = { Text("Time") },
                singleLine = true,
                modifier = Modifier.weight(0.9f)
            )
            Button(onClick = {
                if (viewerName.isNotBlank()) {
                    viewModel.addStatusViewer(viewerName, viewerTime)
                    viewerName = ""
                }
            }) {
                Text("Add")
            }
        }

        st.viewers.forEach { v ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(v.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(v.viewedAt, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { viewModel.removeStatusViewer(v.id) }) {
                    Icon(Icons.Default.Delete, contentDescription = "Remove Viewer", modifier = Modifier.size(17.dp))
                }
            }
        }
    }
}

@Composable
private fun ThemeAndWallpaperEditorSection(
    state: WhatsAppMockupState,
    onPickWallpaper: () -> Unit,
    viewModel: WhatsAppMockupViewModel
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("WhatsApp Theme", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WhatsAppThemeMode.entries.forEach { t ->
                FilterChip(
                    selected = state.themeMode == t,
                    onClick = { viewModel.setThemeMode(t) },
                    label = { Text(t.title, fontSize = 12.sp) }
                )
            }
        }

        if (state.mode != WhatsAppMode.STATUS) {
            Text("Wallpaper Style", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WallpaperStyle.entries.forEach { w ->
                    FilterChip(
                        selected = state.wallpaperStyle == w,
                        onClick = {
                            if (w == WallpaperStyle.CUSTOM_IMAGE && state.customWallpaperUri.isNullOrBlank()) {
                                onPickWallpaper()
                            } else {
                                viewModel.setWallpaperStyle(w)
                            }
                        },
                        label = { Text(w.title, fontSize = 12.sp) }
                    )
                }
            }

            Text("Solid Wallpaper Colors", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            val swatches = if (state.themeMode == WhatsAppThemeMode.DARK) {
                WhatsAppPalettes.darkSolidWallpapers
            } else {
                WhatsAppPalettes.lightSolidWallpapers
            }
            ColorDotPicker(
                colors = swatches,
                selectedColorArgb = state.solidWallpaperColorArgb,
                onSelect = { viewModel.setSolidWallpaperColor(it) }
            )

            Button(onClick = onPickWallpaper, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (state.customWallpaperUri != null) "Change Wallpaper Image" else "Upload Custom Wallpaper Image")
            }
        }
    }
}

@Composable
private fun SystemBarEditorSection(
    state: WhatsAppMockupState,
    viewModel: WhatsAppMockupViewModel
) {
    val bar = state.systemBar
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = bar.timeText,
            onValueChange = { t -> viewModel.updateSystemBar { it.copy(timeText = t) } },
            label = { Text("Clock Time (e.g. 9:41)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Text("Battery Percentage: ${bar.batteryPercent}%", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Slider(
            value = bar.batteryPercent.toFloat(),
            onValueChange = { p -> viewModel.updateSystemBar { it.copy(batteryPercent = p.toInt()) } },
            valueRange = 5f..100f
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Battery Charging Indicator", fontSize = 13.sp)
            Switch(
                checked = bar.isCharging,
                onCheckedChange = { c -> viewModel.updateSystemBar { it.copy(isCharging = c) } }
            )
        }

        Text("Cellular Signal Bars", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (0..4).forEach { bars ->
                FilterChip(
                    selected = bar.signalBars == bars,
                    onClick = { viewModel.updateSystemBar { it.copy(signalBars = bars) } },
                    label = { Text("$bars", fontSize = 12.sp) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Show Wi-Fi Icon", fontSize = 13.sp)
            Switch(
                checked = bar.showWifi,
                onCheckedChange = { w -> viewModel.updateSystemBar { it.copy(showWifi = w) } }
            )
        }

        if (bar.showWifi) {
            Text("Wi-Fi Signal Strength", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (1..3).forEach { wBars ->
                    FilterChip(
                        selected = bar.wifiBars == wBars,
                        onClick = { viewModel.updateSystemBar { it.copy(wifiBars = wBars) } },
                        label = { Text("Level $wBars", fontSize = 12.sp) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MessageEditorDialog(
    initialItem: WhatsAppMessageItem,
    mode: WhatsAppMode,
    groupMembers: List<GroupMember>,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (WhatsAppMessageItem) -> Unit
) {
    var role by remember { mutableStateOf(initialItem.role) }
    var contentType by remember { mutableStateOf(initialItem.contentType) }
    var senderName by remember { mutableStateOf(initialItem.senderName) }
    var senderColor by remember { mutableLongStateOf(initialItem.senderColorArgb) }
    var text by remember { mutableStateOf(initialItem.text) }
    var timestamp by remember { mutableStateOf(initialItem.timestamp) }
    var replyToSender by remember { mutableStateOf(initialItem.replyToSender) }
    var replyToText by remember { mutableStateOf(initialItem.replyToText) }
    var attachmentUri by remember { mutableStateOf(initialItem.attachmentUri) }
    var isVideoAttachment by remember { mutableStateOf(initialItem.isVideoAttachment) }
    var voiceDuration by remember { mutableStateOf(initialItem.voiceDuration) }
    var voiceWaveform by remember { mutableStateOf(initialItem.voiceWaveform) }
    var documentName by remember { mutableStateOf(initialItem.documentName) }
    var documentMeta by remember { mutableStateOf(initialItem.documentMeta) }
    var deliveryStatus by remember { mutableStateOf(initialItem.deliveryStatus) }
    var isPinned by remember { mutableStateOf(initialItem.isPinned) }
    var isEdited by remember { mutableStateOf(initialItem.isEdited) }
    var channelReactions by remember { mutableStateOf(initialItem.channelReactions) }

    val attachImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            attachmentUri = it.toString()
            isVideoAttachment = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Add Message / Post" else "Edit Message / Post", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (mode != WhatsAppMode.CHANNEL) {
                    Text("Message Role", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MessageRole.entries.forEach { r ->
                            FilterChip(
                                selected = role == r,
                                onClick = { role = r },
                                label = { Text(r.title, fontSize = 11.sp) }
                            )
                        }
                    }
                }

                if ((mode == WhatsAppMode.GROUP_CHAT && role == MessageRole.INCOMING) || mode == WhatsAppMode.CHANNEL) {
                    if (mode == WhatsAppMode.GROUP_CHAT && groupMembers.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            groupMembers.forEach { m ->
                                FilterChip(
                                    selected = senderName == m.name,
                                    onClick = {
                                        senderName = m.name
                                        senderColor = m.colorArgb
                                    },
                                    label = { Text(m.name, fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = senderName,
                        onValueChange = { senderName = it },
                        label = { Text("Sender Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (mode == WhatsAppMode.GROUP_CHAT) {
                        ColorDotPicker(
                            colors = WhatsAppPalettes.senderColors,
                            selectedColorArgb = senderColor,
                            onSelect = { senderColor = it }
                        )
                    }
                }

                Text("Content Type", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MessageContentType.entries.forEach { ct ->
                        FilterChip(
                            selected = contentType == ct,
                            onClick = { contentType = ct },
                            label = { Text(ct.title, fontSize = 11.sp) }
                        )
                    }
                }

                when (contentType) {
                    MessageContentType.TEXT -> {
                        OutlinedTextField(
                            value = text,
                            onValueChange = { text = it },
                            label = { Text("Message Text") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    MessageContentType.IMAGE -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { attachImagePicker.launch("image/*") }, modifier = Modifier.weight(1f)) {
                                Text(if (attachmentUri != null) "Change Photo" else "Pick Image")
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Show Video Play Badge", fontSize = 12.sp)
                            Switch(checked = isVideoAttachment, onCheckedChange = { isVideoAttachment = it })
                        }
                        OutlinedTextField(
                            value = text,
                            onValueChange = { text = it },
                            label = { Text("Caption (optional)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    MessageContentType.VOICE_NOTE -> {
                        OutlinedTextField(
                            value = voiceDuration,
                            onValueChange = { voiceDuration = it },
                            label = { Text("Duration (e.g. 0:24)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedButton(onClick = {
                            voiceWaveform = List(20) { Random.nextFloat().coerceIn(0.2f, 0.95f) }
                        }) {
                            Text("Randomize Waveform", fontSize = 12.sp)
                        }
                    }
                    MessageContentType.DOCUMENT -> {
                        OutlinedTextField(
                            value = documentName,
                            onValueChange = { documentName = it },
                            label = { Text("File Name (e.g. Brief.pdf)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = documentMeta,
                            onValueChange = { documentMeta = it },
                            label = { Text("Details (e.g. 4 pages • 1.8 MB • PDF)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = text,
                            onValueChange = { text = it },
                            label = { Text("Note / Caption (optional)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Quoted / Replied Message
                OutlinedTextField(
                    value = replyToSender,
                    onValueChange = { replyToSender = it },
                    label = { Text("Reply To Name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = replyToText,
                    onValueChange = { replyToText = it },
                    label = { Text("Quoted Message Preview (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = timestamp,
                    onValueChange = { timestamp = it },
                    label = { Text("Timestamp (e.g. 9:41 AM)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (mode != WhatsAppMode.CHANNEL && role == MessageRole.OUTGOING) {
                    Text("Delivery & Read Ticks", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DeliveryStatus.entries.forEach { ds ->
                            FilterChip(
                                selected = deliveryStatus == ds,
                                onClick = { deliveryStatus = ds },
                                label = { Text(ds.title, fontSize = 11.sp) }
                            )
                        }
                    }
                }

                if (mode == WhatsAppMode.CHANNEL) {
                    OutlinedTextField(
                        value = channelReactions,
                        onValueChange = { channelReactions = it },
                        label = { Text("Channel Reactions (e.g. 👍 2.4K ❤️ 900)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Pinned Label", fontSize = 12.sp)
                    Switch(checked = isPinned, onCheckedChange = { isPinned = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Edited Label", fontSize = 12.sp)
                    Switch(checked = isEdited, onCheckedChange = { isEdited = it })
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    initialItem.copy(
                        role = role,
                        contentType = contentType,
                        senderName = senderName,
                        senderColorArgb = senderColor,
                        text = text,
                        timestamp = timestamp,
                        replyToSender = replyToSender,
                        replyToText = replyToText,
                        attachmentUri = attachmentUri,
                        isVideoAttachment = isVideoAttachment,
                        voiceDuration = voiceDuration,
                        voiceWaveform = voiceWaveform,
                        documentName = documentName,
                        documentMeta = documentMeta,
                        deliveryStatus = deliveryStatus,
                        isPinned = isPinned,
                        isEdited = isEdited,
                        channelReactions = channelReactions
                    )
                )
            }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun ColorDotPicker(
    colors: List<Long>,
    selectedColorArgb: Long,
    onSelect: (Long) -> Unit
) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        colors.forEach { argb ->
            val selected = argb == selectedColorArgb
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .border(
                        width = if (selected) 3.dp else 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.4f),
                        shape = CircleShape
                    )
                    .clickable { onSelect(argb) }
            )
        }
    }
}

