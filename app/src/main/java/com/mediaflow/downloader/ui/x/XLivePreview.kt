package com.mediaflow.downloader.ui.x

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mediaflow.downloader.util.x.*

@Composable
fun XLivePreview(
    state: XMockupState,
    modifier: Modifier = Modifier,
    onPreviewClick: (() -> Unit)? = null
) {
    val theme = state.themeMode
    Surface(
        modifier = modifier
            .aspectRatio(0.54f)
            .clip(RoundedCornerShape(20.dp))
            .then(if (onPreviewClick != null) Modifier.clickable(onClick = onPreviewClick) else Modifier),
        shadowElevation = 6.dp,
        shape = RoundedCornerShape(20.dp),
        color = Color(theme.backgroundArgb)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            if (state.mode == XMode.PROFILE_FEED) {
                XProfileHeaderPreview(profile = state.profile, theme = theme)
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = null,
                        tint = Color(theme.primaryTextArgb),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = if (state.mode == XMode.THREAD) "Thread" else "Post",
                        color = Color(theme.primaryTextArgb),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                HorizontalDivider(color = Color(theme.dividerArgb), thickness = 0.7.dp)
            }

            val visiblePosts = if (state.mode == XMode.SINGLE_POST && !state.showSinglePostReplies && state.posts.isNotEmpty()) {
                listOf(state.posts.first())
            } else {
                state.posts
            }

            visiblePosts.forEachIndexed { idx, post ->
                val connectBelow = (state.mode == XMode.THREAD || state.mode == XMode.REPLY_QUOTE) &&
                    idx < visiblePosts.lastIndex
                val isFocal = state.mode == XMode.SINGLE_POST && idx == 0 && post.showDetailMetrics
                XPostPreviewCard(
                    post = post,
                    theme = theme,
                    connectThreadBelow = connectBelow,
                    isFocalDetail = isFocal
                )
                if (!connectBelow) {
                    HorizontalDivider(color = Color(theme.dividerArgb), thickness = 0.7.dp)
                }
            }
        }
    }
}

@Composable
private fun XProfileHeaderPreview(profile: XProfileConfig, theme: XThemeMode) {
    val fg = Color(theme.primaryTextArgb)
    val sub = Color(theme.secondaryTextArgb)
    val isDark = theme != XThemeMode.LIGHT

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth().height(72.dp)) {
            if (!profile.bannerImageUri.isNullOrBlank()) {
                AsyncImage(
                    model = profile.bannerImageUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(modifier = Modifier.fillMaxSize().background(Color(profile.bannerColorArgb)))
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .offset(y = (-22).dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color(theme.backgroundArgb))
                    .padding(2.5.dp)
            ) {
                XAvatar(uri = profile.avatarUri, name = profile.displayName, sizeDp = 43)
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (isDark) Color.White else Color(0xFF0F1419),
                modifier = Modifier.padding(top = 6.dp)
            ) {
                Text(
                    text = "Follow",
                    color = if (isDark) Color(0xFF0F1419) else Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .offset(y = (-14).dp)
                .padding(horizontal = 10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(profile.displayName.ifBlank { "User" }, color = fg, fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold)
                if (profile.verification != XVerificationType.NONE) {
                    Spacer(modifier = Modifier.width(3.dp))
                    XVerifiedBadge(profile.verification, sizeDp = 12)
                }
            }
            Text(XPresets.normalizeHandle(profile.handle), color = sub, fontSize = 10.sp)

            if (profile.bioText.isNotBlank()) {
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = buildHighlightedXText(profile.bioText),
                    color = fg,
                    fontSize = 10.sp,
                    lineHeight = 13.sp
                )
            }

            Spacer(modifier = Modifier.height(5.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (profile.location.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = sub, modifier = Modifier.size(10.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(profile.location, color = sub, fontSize = 8.5.sp, maxLines = 1)
                    }
                }
                if (profile.websiteUrl.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Link, contentDescription = null, tint = sub, modifier = Modifier.size(10.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(profile.websiteUrl, color = Color(0xFF1D9BF0), fontSize = 8.5.sp, maxLines = 1)
                    }
                }
                if (profile.joinDate.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = sub, modifier = Modifier.size(10.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(profile.joinDate, color = sub, fontSize = 8.5.sp, maxLines = 1)
                    }
                }
            }

            Spacer(modifier = Modifier.height(5.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${profile.followingCount} Following", color = fg, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                Text("${profile.followersCount} Followers", color = fg, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Tabs row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            listOf("Posts", "Replies", "Highlights", "Media").forEachIndexed { idx, tab ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = tab,
                        color = if (idx == 0) fg else sub,
                        fontSize = 10.sp,
                        fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(vertical = 5.dp)
                    )
                    if (idx == 0) {
                        Box(
                            modifier = Modifier
                                .width(28.dp)
                                .height(2.dp)
                                .background(Color(0xFF1D9BF0), RoundedCornerShape(1.dp))
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = Color(theme.dividerArgb), thickness = 0.7.dp)
    }
}

@Composable
private fun XPostPreviewCard(
    post: XPostItem,
    theme: XThemeMode,
    connectThreadBelow: Boolean,
    isFocalDetail: Boolean
) {
    val fg = Color(theme.primaryTextArgb)
    val sub = Color(theme.secondaryTextArgb)
    val div = Color(theme.dividerArgb)

    if (isFocalDetail) {
        Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                XAvatar(uri = post.avatarUri, name = post.authorName, sizeDp = 30)
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(post.authorName, color = fg, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        if (post.verification != XVerificationType.NONE) {
                            Spacer(modifier = Modifier.width(3.dp))
                            XVerifiedBadge(post.verification, sizeDp = 11)
                        }
                    }
                    Text(XPresets.normalizeHandle(post.authorHandle), color = sub, fontSize = 9.5.sp)
                }
            }

            if (post.text.isNotBlank()) {
                Spacer(modifier = Modifier.height(7.dp))
                Text(buildHighlightedXText(post.text), color = fg, fontSize = 12.sp, lineHeight = 15.5.sp)
            }

            if (post.mediaType != XMediaType.NONE) {
                Spacer(modifier = Modifier.height(7.dp))
                XPostMediaPreview(post = post, theme = theme)
            }

            post.quotedPost?.let { qp ->
                Spacer(modifier = Modifier.height(6.dp))
                XQuotedPostPreview(qp = qp, theme = theme)
            }

            Spacer(modifier = Modifier.height(6.dp))
            val metaLine = buildString {
                append(post.timestampText)
                if (post.viewsCount.isNotBlank()) append(" · ${post.viewsCount} Views")
                if (post.clientLabel.isNotBlank()) append(" · ${post.clientLabel}")
            }
            Text(metaLine, color = sub, fontSize = 9.sp)
            HorizontalDivider(color = div, thickness = 0.6.dp, modifier = Modifier.padding(vertical = 6.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${post.repostsCount} Reposts", color = fg, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                Text("${post.likesCount} Likes", color = fg, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                Text("${post.bookmarksCount} Bookmarks", color = fg, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
            }
            HorizontalDivider(color = div, thickness = 0.6.dp, modifier = Modifier.padding(vertical = 6.dp))
            XMetricsRow(post = post, defaultColor = sub, showCounts = false)
        }
        return
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(30.dp).fillMaxHeight()
        ) {
            XAvatar(uri = post.avatarUri, name = post.authorName, sizeDp = 28)
            if (connectThreadBelow) {
                Spacer(modifier = Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .weight(1f)
                        .background(div)
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(post.authorName, color = fg, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (post.verification != XVerificationType.NONE) {
                    Spacer(modifier = Modifier.width(3.dp))
                    XVerifiedBadge(post.verification, sizeDp = 10)
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "${XPresets.normalizeHandle(post.authorHandle)} · ${post.shortAgeText.ifBlank { "1h" }}",
                    color = sub,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (post.text.isNotBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(buildHighlightedXText(post.text), color = fg, fontSize = 10.5.sp, lineHeight = 13.5.sp)
            }

            if (post.mediaType != XMediaType.NONE) {
                Spacer(modifier = Modifier.height(5.dp))
                XPostMediaPreview(post = post, theme = theme)
            }

            post.quotedPost?.let { qp ->
                Spacer(modifier = Modifier.height(5.dp))
                XQuotedPostPreview(qp = qp, theme = theme)
            }

            Spacer(modifier = Modifier.height(6.dp))
            XMetricsRow(post = post, defaultColor = sub, showCounts = true)
        }
    }
}

@Composable
private fun XPostMediaPreview(post: XPostItem, theme: XThemeMode) {
    val div = Color(theme.dividerArgb)
    val fg = Color(theme.primaryTextArgb)
    val sub = Color(theme.secondaryTextArgb)
    val cardBg = Color(theme.cardSurfaceArgb)

    when (post.mediaType) {
        XMediaType.NONE -> Unit
        XMediaType.SINGLE_IMAGE, XMediaType.VIDEO -> {
            val uri = post.mediaUris.firstOrNull()
            val isVid = post.mediaType == XMediaType.VIDEO
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(cardBg)
                    .border(0.7.dp, div, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (!uri.isNullOrBlank()) {
                    AsyncImage(model = uri, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Text(if (isVid) "Video Media" else "Photo Attachment", color = sub, fontSize = 9.5.sp)
                }
                if (isVid) {
                    Box(
                        modifier = Modifier.size(28.dp).clip(CircleShape).background(Color(0xFF1D9BF0)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = Color.Black.copy(alpha = 0.72f),
                        modifier = Modifier.align(Alignment.BottomStart).padding(6.dp)
                    ) {
                        Text(post.videoDuration.ifBlank { "1:24" }, color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                    }
                }
            }
        }

        XMediaType.IMAGE_GRID -> {
            val count = post.mediaUris.size.coerceIn(2, 4)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(108.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(0.7.dp, div, RoundedCornerShape(10.dp)),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    GridCell(uri = post.mediaUris.getOrNull(0), label = "Photo 1", cardBg = cardBg, sub = sub, modifier = Modifier.weight(1f).fillMaxHeight())
                    GridCell(uri = post.mediaUris.getOrNull(1), label = "Photo 2", cardBg = cardBg, sub = sub, modifier = Modifier.weight(1f).fillMaxHeight())
                }
                if (count >= 3) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        GridCell(uri = post.mediaUris.getOrNull(2), label = "Photo 3", cardBg = cardBg, sub = sub, modifier = Modifier.weight(1f).fillMaxHeight())
                        if (count == 4) {
                            GridCell(uri = post.mediaUris.getOrNull(3), label = "Photo 4", cardBg = cardBg, sub = sub, modifier = Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                }
            }
        }

        XMediaType.POLL -> {
            val maxPct = post.pollOptions.maxOfOrNull { it.percentage } ?: 0
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                post.pollOptions.take(4).forEach { opt ->
                    val isWinner = opt.percentage == maxPct && maxPct > 0
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .border(0.7.dp, div, RoundedCornerShape(6.dp))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((opt.percentage.coerceIn(0, 100) / 100f).coerceAtLeast(0.06f))
                                .height(22.dp)
                                .background(if (isWinner) Color(0xFF1D9BF0).copy(alpha = 0.25f) else cardBg)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(opt.label, color = fg, fontSize = 9.sp, fontWeight = if (isWinner) FontWeight.Bold else FontWeight.Normal)
                            Text("${opt.percentage}%", color = fg, fontSize = 9.sp, fontWeight = if (isWinner) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
                Text("${post.pollTotalVotes} · ${post.pollStatusText}", color = sub, fontSize = 8.5.sp)
            }
        }

        XMediaType.LINK_CARD -> {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = cardBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.7.dp, div, RoundedCornerShape(10.dp))
            ) {
                Column {
                    if (!post.linkImageUri.isNullOrBlank()) {
                        AsyncImage(
                            model = post.linkImageUri,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().height(64.dp)
                        )
                    }
                    Column(modifier = Modifier.padding(7.dp)) {
                        Text(post.linkDomain.ifBlank { "example.com" }, color = sub, fontSize = 8.sp)
                        Text(post.linkTitle.ifBlank { "Shared Link Preview" }, color = fg, fontSize = 9.5.sp, fontWeight = FontWeight.Medium, maxLines = 2)
                    }
                }
            }
        }
    }
}

@Composable
private fun GridCell(uri: String?, label: String, cardBg: Color, sub: Color, modifier: Modifier) {
    Box(modifier = modifier.background(cardBg), contentAlignment = Alignment.Center) {
        if (!uri.isNullOrBlank()) {
            AsyncImage(model = uri, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Text(label, color = sub, fontSize = 8.5.sp)
        }
    }
}

@Composable
private fun XQuotedPostPreview(qp: XQuotedPost, theme: XThemeMode) {
    val fg = Color(theme.primaryTextArgb)
    val sub = Color(theme.secondaryTextArgb)
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(theme.cardSurfaceArgb),
        modifier = Modifier
            .fillMaxWidth()
            .border(0.7.dp, Color(theme.dividerArgb), RoundedCornerShape(10.dp))
    ) {
        Column(modifier = Modifier.padding(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                XAvatar(uri = null, name = qp.authorName, sizeDp = 15)
                Spacer(modifier = Modifier.width(4.dp))
                Text(qp.authorName, color = fg, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                if (qp.verification != XVerificationType.NONE) {
                    Spacer(modifier = Modifier.width(2.dp))
                    XVerifiedBadge(qp.verification, sizeDp = 9)
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text("${XPresets.normalizeHandle(qp.authorHandle)} · ${qp.timestamp}", color = sub, fontSize = 8.5.sp, maxLines = 1)
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(buildHighlightedXText(qp.text), color = fg, fontSize = 9.5.sp, lineHeight = 12.sp)
        }
    }
}

@Composable
private fun XMetricsRow(post: XPostItem, defaultColor: Color, showCounts: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val replyColor = if (post.isReplied) Color(0xFF1D9BF0) else defaultColor
        val repostColor = if (post.isReposted) Color(0xFF00BA7C) else defaultColor
        val likeColor = if (post.isLiked) Color(0xFFF91880) else defaultColor
        val bookmarkColor = if (post.isBookmarked) Color(0xFF1D9BF0) else defaultColor

        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.ChatBubbleOutline, contentDescription = null, tint = replyColor, modifier = Modifier.size(12.dp))
            if (showCounts) { Spacer(modifier = Modifier.width(2.dp)); Text(post.repliesCount, color = replyColor, fontSize = 8.5.sp) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Repeat, contentDescription = null, tint = repostColor, modifier = Modifier.size(12.dp))
            if (showCounts) { Spacer(modifier = Modifier.width(2.dp)); Text(post.repostsCount, color = repostColor, fontSize = 8.5.sp) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(if (post.isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder, contentDescription = null, tint = likeColor, modifier = Modifier.size(12.dp))
            if (showCounts) { Spacer(modifier = Modifier.width(2.dp)); Text(post.likesCount, color = likeColor, fontSize = 8.5.sp) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.BarChart, contentDescription = null, tint = defaultColor, modifier = Modifier.size(12.dp))
            if (showCounts) { Spacer(modifier = Modifier.width(2.dp)); Text(post.viewsCount, color = defaultColor, fontSize = 8.5.sp) }
        }
        Icon(if (post.isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder, contentDescription = null, tint = bookmarkColor, modifier = Modifier.size(12.dp))
    }
}

@Composable
private fun XVerifiedBadge(type: XVerificationType, sizeDp: Int) {
    if (type == XVerificationType.NONE) return
    val shape = if (type == XVerificationType.GOLD) RoundedCornerShape(3.dp) else CircleShape
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(shape)
            .background(Color(type.badgeColorArgb)),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Default.Check, contentDescription = "Verified", tint = Color.White, modifier = Modifier.size((sizeDp * 0.7f).dp))
    }
}

@Composable
private fun XAvatar(uri: String?, name: String, sizeDp: Int) {
    if (!uri.isNullOrBlank()) {
        AsyncImage(
            model = uri,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(sizeDp.dp).clip(CircleShape)
        )
    } else {
        val initials = name.trim().split(" ").filter { it.isNotBlank() }.take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }.ifBlank { "X" }
        Box(
            modifier = Modifier.size(sizeDp.dp).clip(CircleShape).background(Color(0xFF1D9BF0)),
            contentAlignment = Alignment.Center
        ) {
            Text(initials, color = Color.White, fontSize = (sizeDp * 0.38f).sp, fontWeight = FontWeight.Bold)
        }
    }
}

private fun buildHighlightedXText(text: String) = buildAnnotatedString {
    append(text)
    XAccentPalettes.entityRegex.findAll(text).forEach { m ->
        addStyle(
            style = SpanStyle(color = Color(0xFF1D9BF0)),
            start = m.range.first,
            end = m.range.last + 1
        )
    }
}

