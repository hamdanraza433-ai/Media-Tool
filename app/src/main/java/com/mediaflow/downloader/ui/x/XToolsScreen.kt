package com.mediaflow.downloader.ui.x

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
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.mediaflow.downloader.util.x.*

@Composable
fun XToolsScreen(
    modifier: Modifier = Modifier,
    viewModel: XMockupViewModel = viewModel()
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsState()
    val exportState by viewModel.exportState.collectAsState()

    var editorTab by remember { mutableIntStateOf(0) } // 0 = Posts, 1 = Profile & Badge, 2 = Theme
    var showFullPreview by remember { mutableStateOf(false) }
    var editingPost by remember { mutableStateOf<XPostItem?>(null) }
    var showPostDialog by remember { mutableStateOf(false) }

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { viewModel.updateProfile { p -> p.copy(avatarUri = it.toString()) } }
    }

    val bannerPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { viewModel.updateProfile { p -> p.copy(bannerImageUri = it.toString()) } }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Mode Switcher + Reset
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
                XMode.entries.forEach { mode ->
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

        // 2. Live Preview Panel + Export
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
                        text = "Live X (${state.mode.title}) Preview",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    TextButton(onClick = { showFullPreview = true }) {
                        Icon(Icons.Default.Fullscreen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Full View", fontSize = 12.sp)
                    }
                }

                XLivePreview(
                    state = state,
                    modifier = Modifier.width(225.dp),
                    onPreviewClick = { showFullPreview = true }
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    XExportFormat.entries.forEach { fmt ->
                        FilterChip(
                            selected = state.exportFormat == fmt,
                            onClick = { viewModel.setExportFormat(fmt) },
                            label = { Text(fmt.name, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                        )
                    }

                    Button(
                        onClick = { viewModel.exportMockup(state.exportFormat) },
                        enabled = exportState !is XExportState.Exporting,
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D9BF0)),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (exportState is XExportState.Exporting) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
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
                    is XExportState.Success -> {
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
                                        onClick = { MediaStoreUtils.shareMediaFile(context, es.outputUri.toString(), state.exportFormat.mimeType, "Share X Mockup") },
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

                    is XExportState.Error -> {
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
        val tabs = listOf("Posts & Replies", "Profile & Identity", "Theme")
        PrimaryTabRow(selectedTabIndex = editorTab) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = editorTab == idx,
                    onClick = { editorTab = idx },
                    text = { Text(title, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }
        }

        // 4. Tab Panels
        when (editorTab) {
            0 -> {
                XPostsEditorSection(
                    state = state,
                    viewModel = viewModel,
                    onAddPost = {
                        editingPost = XPostItem(
                            authorName = state.profile.displayName,
                            authorHandle = state.profile.handle,
                            avatarUri = state.profile.avatarUri,
                            verification = state.profile.verification,
                            text = "New X post with @mention #BuildInPublic",
                            timestampText = "3:14 AM · Nov 29, 2026",
                            shortAgeText = "Just now"
                        )
                        showPostDialog = true
                    },
                    onEditPost = { post ->
                        editingPost = post
                        showPostDialog = true
                    }
                )
            }

            1 -> {
                XProfileEditorSection(
                    state = state,
                    viewModel = viewModel,
                    onPickAvatar = { avatarPicker.launch("image/*") },
                    onPickBanner = { bannerPicker.launch("image/*") }
                )
            }

            2 -> {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("X Display Theme", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        XThemeMode.entries.forEach { t ->
                            FilterChip(
                                selected = state.themeMode == t,
                                onClick = { viewModel.setThemeMode(t) },
                                label = { Text(t.title, fontSize = 12.sp) }
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }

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
                XLivePreview(state = state, modifier = Modifier.fillMaxWidth(0.94f))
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

    if (showPostDialog && editingPost != null) {
        XPostEditorDialog(
            initialItem = editingPost!!,
            isNew = state.posts.none { it.id == editingPost!!.id },
            onDismiss = { showPostDialog = false },
            onSave = { saved ->
                if (state.posts.any { it.id == saved.id }) {
                    viewModel.updatePost(saved)
                } else {
                    viewModel.addPost(saved)
                }
                showPostDialog = false
            }
        )
    }
}

@Composable
private fun XPostsEditorSection(
    state: XMockupState,
    viewModel: XMockupViewModel,
    onAddPost: () -> Unit,
    onEditPost: (XPostItem) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.mode == XMode.SINGLE_POST) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Show Replies Below Post", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Switch(
                    checked = state.showSinglePostReplies,
                    onCheckedChange = { viewModel.setShowSinglePostReplies(it) }
                )
            }
        }

        Button(onClick = onAddPost, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                when (state.mode) {
                    XMode.THREAD -> "Add Thread Post"
                    XMode.REPLY_QUOTE -> "Add Reply / Post"
                    else -> "Add Post / Reply"
                }
            )
        }

        state.posts.forEachIndexed { idx, post ->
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
                        Text(
                            text = "${post.authorName} (${XPresets.normalizeHandle(post.authorHandle)}) • ${post.mediaType.title}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(post.text.ifBlank { post.linkTitle }, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text("💬 ${post.repliesCount}  🔁 ${post.repostsCount}  ❤️ ${post.likesCount}  👁 ${post.viewsCount}", fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    IconButton(onClick = { viewModel.movePost(idx, -1) }, enabled = idx > 0) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = "Move Up", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { viewModel.movePost(idx, 1) }, enabled = idx < state.posts.lastIndex) {
                        Icon(Icons.Default.ArrowDownward, contentDescription = "Move Down", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { onEditPost(post) }) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { viewModel.deletePost(post.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun XProfileEditorSection(
    state: XMockupState,
    viewModel: XMockupViewModel,
    onPickAvatar: () -> Unit,
    onPickBanner: () -> Unit
) {
    val p = state.profile
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onPickAvatar, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (p.avatarUri != null) "Change Avatar" else "Pick Avatar")
            }
            if (p.avatarUri != null) {
                OutlinedButton(onClick = { viewModel.updateProfile { it.copy(avatarUri = null) } }) {
                    Text("Clear")
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = p.displayName,
                onValueChange = { v -> viewModel.updateProfile { it.copy(displayName = v) } },
                label = { Text("Display Name") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = p.handle,
                onValueChange = { v -> viewModel.updateProfile { it.copy(handle = v) } },
                label = { Text("@Handle") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        Text("Verification Badge", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            XVerificationType.entries.forEach { vt ->
                FilterChip(
                    selected = p.verification == vt,
                    onClick = { viewModel.updateProfile { it.copy(verification = vt) } },
                    label = { Text(vt.title, fontSize = 12.sp) }
                )
            }
        }

        Text("Profile Mode Metadata & Banner", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onPickBanner, modifier = Modifier.weight(1f)) {
                Text(if (p.bannerImageUri != null) "Change Banner Image" else "Upload Banner Image")
            }
            if (p.bannerImageUri != null) {
                OutlinedButton(onClick = { viewModel.updateProfile { it.copy(bannerImageUri = null) } }) {
                    Text("Use Color")
                }
            }
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            XAccentPalettes.bannerColors.forEach { argb ->
                val sel = p.bannerColorArgb == argb && p.bannerImageUri == null
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .border(if (sel) 3.dp else 1.dp, if (sel) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.4f), CircleShape)
                        .clickable { viewModel.updateProfile { it.copy(bannerColorArgb = argb, bannerImageUri = null) } }
                )
            }
        }

        OutlinedTextField(
            value = p.bioText,
            onValueChange = { v -> viewModel.updateProfile { it.copy(bioText = v) } },
            label = { Text("Bio Text") },
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = p.location,
                onValueChange = { v -> viewModel.updateProfile { it.copy(location = v) } },
                label = { Text("Location") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = p.websiteUrl,
                onValueChange = { v -> viewModel.updateProfile { it.copy(websiteUrl = v) } },
                label = { Text("Website Link") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        OutlinedTextField(
            value = p.joinDate,
            onValueChange = { v -> viewModel.updateProfile { it.copy(joinDate = v) } },
            label = { Text("Join Date (e.g. Joined March 2021)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = p.followingCount,
                onValueChange = { v -> viewModel.updateProfile { it.copy(followingCount = v) } },
                label = { Text("Following") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = p.followersCount,
                onValueChange = { v -> viewModel.updateProfile { it.copy(followersCount = v) } },
                label = { Text("Followers") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun XPostEditorDialog(
    initialItem: XPostItem,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (XPostItem) -> Unit
) {
    var authorName by remember { mutableStateOf(initialItem.authorName) }
    var authorHandle by remember { mutableStateOf(initialItem.authorHandle) }
    var avatarUri by remember { mutableStateOf(initialItem.avatarUri) }
    var verification by remember { mutableStateOf(initialItem.verification) }
    var text by remember { mutableStateOf(initialItem.text) }
    var timestampText by remember { mutableStateOf(initialItem.timestampText) }
    var shortAgeText by remember { mutableStateOf(initialItem.shortAgeText) }
    var clientLabel by remember { mutableStateOf(initialItem.clientLabel) }
    var mediaType by remember { mutableStateOf(initialItem.mediaType) }
    var mediaUris by remember { mutableStateOf(initialItem.mediaUris) }
    var videoDuration by remember { mutableStateOf(initialItem.videoDuration) }
    var pollOptions by remember { mutableStateOf(initialItem.pollOptions) }
    var pollTotalVotes by remember { mutableStateOf(initialItem.pollTotalVotes) }
    var pollStatusText by remember { mutableStateOf(initialItem.pollStatusText) }
    var linkDomain by remember { mutableStateOf(initialItem.linkDomain) }
    var linkTitle by remember { mutableStateOf(initialItem.linkTitle) }
    var linkImageUri by remember { mutableStateOf(initialItem.linkImageUri) }
    var hasQuote by remember { mutableStateOf(initialItem.quotedPost != null) }
    var quoteAuthor by remember { mutableStateOf(initialItem.quotedPost?.authorName ?: "Tech Insider") }
    var quoteHandle by remember { mutableStateOf(initialItem.quotedPost?.authorHandle ?: "@techinsider") }
    var quoteVerification by remember { mutableStateOf(initialItem.quotedPost?.verification ?: XVerificationType.BLUE) }
    var quoteText by remember { mutableStateOf(initialItem.quotedPost?.text ?: "Clean quote card preview inside X.") }

    var repliesCount by remember { mutableStateOf(initialItem.repliesCount) }
    var repostsCount by remember { mutableStateOf(initialItem.repostsCount) }
    var likesCount by remember { mutableStateOf(initialItem.likesCount) }
    var bookmarksCount by remember { mutableStateOf(initialItem.bookmarksCount) }
    var viewsCount by remember { mutableStateOf(initialItem.viewsCount) }
    var isReplied by remember { mutableStateOf(initialItem.isReplied) }
    var isReposted by remember { mutableStateOf(initialItem.isReposted) }
    var isLiked by remember { mutableStateOf(initialItem.isLiked) }
    var isBookmarked by remember { mutableStateOf(initialItem.isBookmarked) }
    var showDetailMetrics by remember { mutableStateOf(initialItem.showDetailMetrics) }

    val singleImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { mediaUris = listOf(it.toString()) }
    }
    val gridImagesPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            mediaUris = uris.take(4).map { it.toString() }
        }
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { mediaUris = listOf(it.toString()) }
    }
    val linkThumbPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { linkImageUri = it.toString() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Add X Post" else "Edit X Post", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = authorName,
                        onValueChange = { authorName = it },
                        label = { Text("Author") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = authorHandle,
                        onValueChange = { authorHandle = it },
                        label = { Text("@Handle") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    XVerificationType.entries.forEach { vt ->
                        FilterChip(
                            selected = verification == vt,
                            onClick = { verification = vt },
                            label = { Text(vt.title, fontSize = 10.5.sp) }
                        )
                    }
                }

                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Post Body (@mention, #hashtag, https://...)") },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = timestampText,
                        onValueChange = { timestampText = it },
                        label = { Text("Full Date/Time") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = shortAgeText,
                        onValueChange = { shortAgeText = it },
                        label = { Text("Age (2h)") },
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                }
                OutlinedTextField(
                    value = clientLabel,
                    onValueChange = { clientLabel = it },
                    label = { Text("Client / Source Label (optional, e.g. iPhone)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Media Attachment", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    XMediaType.entries.forEach { mt ->
                        FilterChip(
                            selected = mediaType == mt,
                            onClick = { mediaType = mt },
                            label = { Text(mt.title, fontSize = 11.sp) }
                        )
                    }
                }

                when (mediaType) {
                    XMediaType.NONE -> Unit
                    XMediaType.SINGLE_IMAGE -> {
                        Button(onClick = { singleImagePicker.launch("image/*") }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (mediaUris.isNotEmpty()) "Change Image" else "Pick Single Image")
                        }
                    }
                    XMediaType.IMAGE_GRID -> {
                        Button(onClick = { gridImagesPicker.launch("image/*") }, modifier = Modifier.fillMaxWidth()) {
                            Text("Pick 2–4 Grid Images (${mediaUris.size} selected)")
                        }
                    }
                    XMediaType.VIDEO -> {
                        Button(onClick = { videoPicker.launch("video/*") }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (mediaUris.isNotEmpty()) "Change Video" else "Pick Video Thumbnail")
                        }
                        OutlinedTextField(
                            value = videoDuration,
                            onValueChange = { videoDuration = it },
                            label = { Text("Video Duration Badge (e.g. 1:24)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    XMediaType.POLL -> {
                        pollOptions.forEachIndexed { idx, opt ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = opt.label,
                                    onValueChange = { lbl ->
                                        pollOptions = pollOptions.mapIndexed { i, o -> if (i == idx) o.copy(label = lbl) else o }
                                    },
                                    label = { Text("Option ${idx + 1}") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1.4f)
                                )
                                OutlinedTextField(
                                    value = opt.percentage.toString(),
                                    onValueChange = { pctStr ->
                                        val pct = pctStr.filter { it.isDigit() }.toIntOrNull()?.coerceIn(0, 100) ?: 0
                                        pollOptions = pollOptions.mapIndexed { i, o -> if (i == idx) o.copy(percentage = pct) else o }
                                    },
                                    label = { Text("%") },
                                    singleLine = true,
                                    modifier = Modifier.weight(0.6f)
                                )
                            }
                        }
                        if (pollOptions.size < 4) {
                            TextButton(onClick = {
                                pollOptions = pollOptions + XPollOption(label = "Option ${pollOptions.size + 1}", percentage = 0)
                            }) {
                                Text("+ Add Poll Option")
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(
                                value = pollTotalVotes,
                                onValueChange = { pollTotalVotes = it },
                                label = { Text("Total Votes") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = pollStatusText,
                                onValueChange = { pollStatusText = it },
                                label = { Text("Poll Status") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    XMediaType.LINK_CARD -> {
                        OutlinedTextField(
                            value = linkDomain,
                            onValueChange = { linkDomain = it },
                            label = { Text("Domain (e.g. pocketstudio.app)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = linkTitle,
                            onValueChange = { linkTitle = it },
                            label = { Text("Link Preview Title") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedButton(onClick = { linkThumbPicker.launch("image/*") }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (linkImageUri != null) "Change Link Preview Image" else "Pick Link Image (Optional)")
                        }
                    }
                }

                // Quote Post Toggle & Fields
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Embed Quoted Post Card", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Switch(checked = hasQuote, onCheckedChange = { hasQuote = it })
                }
                if (hasQuote) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = quoteAuthor, onValueChange = { quoteAuthor = it }, label = { Text("Quoted Author") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = quoteHandle, onValueChange = { quoteHandle = it }, label = { Text("@Handle") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = quoteText, onValueChange = { quoteText = it }, label = { Text("Quoted Text") }, modifier = Modifier.fillMaxWidth())
                }

                // Metrics
                Text("Engagement Metrics", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = repliesCount, onValueChange = { repliesCount = it }, label = { Text("Replies") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = repostsCount, onValueChange = { repostsCount = it }, label = { Text("Reposts") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = likesCount, onValueChange = { likesCount = it }, label = { Text("Likes") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = viewsCount, onValueChange = { viewsCount = it }, label = { Text("Views") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = bookmarksCount, onValueChange = { bookmarksCount = it }, label = { Text("Bookmarks") }, singleLine = true, modifier = Modifier.weight(1f))
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(selected = isReplied, onClick = { isReplied = !isReplied }, label = { Text("Replied", fontSize = 11.sp) })
                    FilterChip(selected = isReposted, onClick = { isReposted = !isReposted }, label = { Text("Reposted", fontSize = 11.sp) })
                    FilterChip(selected = isLiked, onClick = { isLiked = !isLiked }, label = { Text("Liked", fontSize = 11.sp) })
                    FilterChip(selected = isBookmarked, onClick = { isBookmarked = !isBookmarked }, label = { Text("Bookmarked", fontSize = 11.sp) })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Expanded Post Detail Metrics Bar", fontSize = 12.sp)
                    Switch(checked = showDetailMetrics, onCheckedChange = { showDetailMetrics = it })
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    initialItem.copy(
                        authorName = authorName,
                        authorHandle = authorHandle,
                        avatarUri = avatarUri,
                        verification = verification,
                        text = text,
                        timestampText = timestampText,
                        shortAgeText = shortAgeText,
                        clientLabel = clientLabel,
                        mediaType = mediaType,
                        mediaUris = mediaUris,
                        videoDuration = videoDuration,
                        pollOptions = pollOptions,
                        pollTotalVotes = pollTotalVotes,
                        pollStatusText = pollStatusText,
                        linkDomain = linkDomain,
                        linkTitle = linkTitle,
                        linkImageUri = linkImageUri,
                        quotedPost = if (hasQuote) XQuotedPost(
                            authorName = quoteAuthor,
                            authorHandle = quoteHandle,
                            verification = quoteVerification,
                            text = quoteText
                        ) else null,
                        repliesCount = repliesCount,
                        repostsCount = repostsCount,
                        likesCount = likesCount,
                        bookmarksCount = bookmarksCount,
                        viewsCount = viewsCount,
                        isReplied = isReplied,
                        isReposted = isReposted,
                        isLiked = isLiked,
                        isBookmarked = isBookmarked,
                        showDetailMetrics = showDetailMetrics
                    )
                )
            }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

