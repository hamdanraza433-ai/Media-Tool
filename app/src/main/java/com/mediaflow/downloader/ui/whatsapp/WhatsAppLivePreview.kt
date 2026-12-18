package com.mediaflow.downloader.ui.whatsapp

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mediaflow.downloader.util.whatsapp.*

/**
 * Interactive 9:18 WhatsApp Live Screen Preview mirroring the 1080x2160 high-res Canvas export.
 */
@Composable
fun WhatsAppLivePreview(
    state: WhatsAppMockupState,
    modifier: Modifier = Modifier,
    onPreviewClick: (() -> Unit)? = null
) {
    Surface(
        modifier = modifier
            .aspectRatio(0.5f)
            .clip(RoundedCornerShape(22.dp))
            .then(if (onPreviewClick != null) Modifier.clickable(onClick = onPreviewClick) else Modifier),
        shadowElevation = 6.dp,
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF0B141A)
    ) {
        if (state.mode == WhatsAppMode.STATUS) {
            StatusScreenPreview(state = state)
        } else {
            ChatOrChannelPreview(state = state)
        }
    }
}

@Composable
private fun PreviewSystemBar(
    bar: SystemBarConfig,
    bgColor: Color,
    fgColor: Color = Color.White
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgColor)
            .padding(horizontal = 12.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = bar.timeText.ifBlank { "9:41" },
            color = fgColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (bar.showWifi && bar.wifiBars > 0) {
                Canvas(modifier = Modifier.size(12.dp)) {
                    val cx = size.width / 2f
                    val cy = size.height * 0.85f
                    drawCircle(fgColor, radius = 1.4f, center = Offset(cx, cy))
                    for (r in 1..bar.wifiBars.coerceIn(1, 3)) {
                        val rad = r * 3.1f
                        drawArc(
                            color = fgColor,
                            startAngle = -135f,
                            sweepAngle = 90f,
                            useCenter = false,
                            topLeft = Offset(cx - rad, cy - rad),
                            size = Size(rad * 2f, rad * 2f),
                            style = Stroke(width = 1.3f)
                        )
                    }
                }
            }

            // Signal bars
            Canvas(modifier = Modifier.size(width = 13.dp, height = 10.dp)) {
                val bw = 2.2f
                val gap = 1.4f
                for (i in 0 until 4) {
                    val h = (3f + i * 2f).coerceAtMost(size.height)
                    val active = i < bar.signalBars.coerceIn(0, 4)
                    drawRoundRect(
                        color = if (active) fgColor else fgColor.copy(alpha = 0.3f),
                        topLeft = Offset(i * (bw + gap), size.height - h),
                        size = Size(bw, h),
                        cornerRadius = CornerRadius(1f, 1f)
                    )
                }
            }

            Text(
                text = "${bar.batteryPercent.coerceIn(0, 100)}%",
                color = fgColor,
                fontSize = 9.sp,
                fontWeight = FontWeight.Medium
            )

            // Battery icon
            Canvas(modifier = Modifier.size(width = 16.dp, height = 9.dp)) {
                val pct = bar.batteryPercent.coerceIn(0, 100)
                drawRoundRect(
                    color = fgColor,
                    topLeft = Offset.Zero,
                    size = Size(size.width - 2f, size.height),
                    cornerRadius = CornerRadius(2f, 2f),
                    style = Stroke(width = 1.2f)
                )
                val fillColor = when {
                    bar.isCharging -> Color(0xFF22C55E)
                    pct <= 15 -> Color(0xFFEF4444)
                    else -> fgColor
                }
                val innerMax = (size.width - 5f).coerceAtLeast(1f)
                drawRoundRect(
                    color = fillColor,
                    topLeft = Offset(1.5f, 1.5f),
                    size = Size(innerMax * pct / 100f, size.height - 3f),
                    cornerRadius = CornerRadius(1f, 1f)
                )
            }
        }
    }
}

@Composable
private fun ChatOrChannelPreview(state: WhatsAppMockupState) {
    val isDark = state.themeMode == WhatsAppThemeMode.DARK
    val useClassic = state.header.useClassicTealHeader
    val statusBarBg = when {
        isDark -> if (useClassic) Color(0xFF202C33) else Color(0xFF0B141A)
        useClassic -> Color(0xFF006E5A)
        else -> Color.White
    }
    val headerBg = when {
        isDark -> if (useClassic) Color(0xFF202C33) else Color(0xFF0B141A)
        useClassic -> Color(0xFF008069)
        else -> Color.White
    }
    val headerFg = if (isDark || useClassic) Color.White else Color(0xFF111B21)
    val effectiveSub = WhatsAppPresets.effectiveHeaderSubtitle(state)
    val isLiveStatus = effectiveSub.equals("online", true) || effectiveSub.startsWith("typing", true) || effectiveSub.startsWith("recording", true)
    val subFg = when {
        !useClassic && isLiveStatus -> if (isDark) Color(0xFF25D366) else Color(0xFF008069)
        isDark -> Color(0xFF8696A0)
        useClassic -> Color(0xFFD9ECE7)
        else -> Color(0xFF667781)
    }
    val baseWallpaper = Color(WhatsAppPresets.resolvedWallpaperColor(state))

    Column(modifier = Modifier.fillMaxSize()) {
        PreviewSystemBar(bar = state.systemBar, bgColor = statusBarBg, fgColor = headerFg)

        // Authentic Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(headerBg)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = null,
                tint = headerFg,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            PreviewAvatar(
                uri = state.header.avatarUri,
                name = state.header.title,
                sizeDp = 28,
                fallbackBg = if (state.mode == WhatsAppMode.GROUP_CHAT) Color(0xFF00A884) else Color(0xFF475569)
            )
            Spacer(modifier = Modifier.width(7.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = state.header.title.ifBlank { "WhatsApp" },
                        color = headerFg,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (state.mode == WhatsAppMode.CHANNEL && state.header.isVerifiedChannel) {
                        Spacer(modifier = Modifier.width(3.dp))
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = "Verified",
                            tint = Color(0xFF22C55E),
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
                Text(
                    text = effectiveSub,
                    color = subFg,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (state.mode == WhatsAppMode.CHANNEL) {
                Icon(Icons.Default.NotificationsNone, contentDescription = null, tint = headerFg, modifier = Modifier.size(15.dp))
            } else {
                if (state.header.showVideoCall) {
                    Icon(Icons.Default.Videocam, contentDescription = null, tint = headerFg, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                }
                if (state.header.showVoiceCall) {
                    Icon(Icons.Default.Call, contentDescription = null, tint = headerFg, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                }
            }
            Icon(Icons.Default.MoreVert, contentDescription = null, tint = headerFg, modifier = Modifier.size(15.dp))
        }
        if (!useClassic) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.8.dp)
                    .background(if (isDark) Color(0xFF202C33) else Color(0xFFE9EDEF))
            )
        }

        // Chat Wallpaper + Messages Feed + Bottom Bar
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(baseWallpaper)
        ) {
            if (state.wallpaperStyle == WallpaperStyle.CUSTOM_IMAGE && !state.customWallpaperUri.isNullOrBlank()) {
                AsyncImage(
                    model = state.customWallpaperUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = if (isDark) 0.35f else 0.12f))
                )
            } else if (state.wallpaperStyle == WallpaperStyle.PATTERN) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val doodleColor = if (isDark) Color(0xFFD1D7DB).copy(alpha = 0.06f) else Color(0xFF665846).copy(alpha = 0.09f)
                    val step = 34.dp.toPx()
                    var row = 0
                    var y = 0f
                    while (y < size.height + step) {
                        var col = 0
                        var x = if (row % 2 == 0) 4.dp.toPx() else -10.dp.toPx()
                        while (x < size.width + step) {
                            val cx = x + 10.dp.toPx()
                            val cy = y + 10.dp.toPx()
                            when ((row * 3 + col) % 6) {
                                0 -> drawCircle(doodleColor, radius = 4.5.dp.toPx(), center = Offset(cx, cy), style = Stroke(0.9.dp.toPx()))
                                1 -> drawRoundRect(doodleColor, topLeft = Offset(cx - 5.dp.toPx(), cy - 4.dp.toPx()), size = Size(10.dp.toPx(), 7.dp.toPx()), cornerRadius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx()), style = Stroke(0.9.dp.toPx()))
                                2 -> drawArc(doodleColor, startAngle = 40f, sweepAngle = 240f, useCenter = false, topLeft = Offset(cx - 4.dp.toPx(), cy - 4.dp.toPx()), size = Size(8.dp.toPx(), 8.dp.toPx()), style = Stroke(0.9.dp.toPx()))
                                3 -> {
                                    drawLine(doodleColor, Offset(cx - 3.dp.toPx(), cy + 3.dp.toPx()), Offset(cx - 3.dp.toPx(), cy - 4.dp.toPx()), strokeWidth = 0.9.dp.toPx())
                                    drawLine(doodleColor, Offset(cx - 3.dp.toPx(), cy - 4.dp.toPx()), Offset(cx + 3.dp.toPx(), cy - 5.dp.toPx()), strokeWidth = 0.9.dp.toPx())
                                }
                                4 -> drawRoundRect(doodleColor, topLeft = Offset(cx - 4.5.dp.toPx(), cy - 3.5.dp.toPx()), size = Size(9.dp.toPx(), 6.5.dp.toPx()), cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()), style = Stroke(0.9.dp.toPx()))
                                else -> drawLine(doodleColor, Offset(cx - 3.dp.toPx(), cy + 3.dp.toPx()), Offset(cx + 4.dp.toPx(), cy - 3.dp.toPx()), strokeWidth = 0.9.dp.toPx())
                            }
                            x += step
                            col++
                        }
                        y += step * 0.86f
                        row++
                    }
                }
            }

            Column(modifier = Modifier.fillMaxSize()) {
                // Feed
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    if (state.dateDividerText.isNotBlank()) {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = if (isDark) Color(0xFF182229) else Color.White,
                                shadowElevation = 0.5.dp
                            ) {
                                Text(
                                    text = state.dateDividerText,
                                    color = if (isDark) Color(0xFF8696A0) else Color(0xFF54656F),
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    state.messages.forEach { msg ->
                        PreviewMessageBubble(
                            item = msg,
                            mode = state.mode,
                            isDark = isDark
                        )
                    }
                }

                // Bottom Bar
                if (state.mode == WhatsAppMode.CHANNEL) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        shape = RoundedCornerShape(20.dp),
                        color = if (isDark) Color(0xFF202C33) else Color.White
                    ) {
                        Text(
                            text = "Only channel admins can send updates",
                            color = if (isDark) Color(0xFF8696A0) else Color(0xFF667781),
                            fontSize = 9.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 7.dp)
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(20.dp),
                            color = if (isDark) Color(0xFF2A3942) else Color.White
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.EmojiEmotions, contentDescription = null, tint = Color(0xFF8696A0), modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Message", color = Color(0xFF8696A0), fontSize = 10.sp, modifier = Modifier.weight(1f))
                                Icon(Icons.Default.AttachFile, contentDescription = null, tint = Color(0xFF8696A0), modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Icon(Icons.Default.CameraAlt, contentDescription = null, tint = Color(0xFF8696A0), modifier = Modifier.size(13.dp))
                            }
                        }
                        Spacer(modifier = Modifier.width(5.dp))
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1DAB61)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Mic, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewMessageBubble(
    item: WhatsAppMessageItem,
    mode: WhatsAppMode,
    isDark: Boolean
) {
    val isChannel = mode == WhatsAppMode.CHANNEL
    val isOutgoing = !isChannel && item.role == MessageRole.OUTGOING
    val bubbleBg = when {
        isOutgoing && isDark -> Color(0xFF005C4B)
        isOutgoing -> Color(0xFFD9FDD3)
        isDark -> Color(0xFF202C33)
        else -> Color.White
    }
    val textColor = if (isDark) Color(0xFFE9EDEF) else Color(0xFF111B21)
    val metaColor = if (isDark) Color(0xFF8696A0) else Color(0xFF667781)

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val bubbleMaxW = if (isChannel) maxWidth else maxWidth * 0.80f
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = when {
                isChannel -> Alignment.CenterHorizontally
                isOutgoing -> Alignment.End
                else -> Alignment.Start
            }
        ) {
            Surface(
                modifier = Modifier.widthIn(min = 84.dp, max = bubbleMaxW),
                shape = RoundedCornerShape(
                    topStart = if (!isOutgoing && !isChannel) 3.dp else 10.dp,
                    topEnd = if (isOutgoing && !isChannel) 3.dp else 10.dp,
                    bottomStart = 10.dp,
                    bottomEnd = 10.dp
                ),
                color = bubbleBg,
                shadowElevation = 1.dp
            ) {
                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                    if (item.isPinned) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.PushPin, contentDescription = null, tint = Color(0xFF00A884), modifier = Modifier.size(10.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Pinned", color = Color(0xFF00A884), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    if ((mode == WhatsAppMode.GROUP_CHAT && !isOutgoing) || isChannel) {
                        if (item.senderName.isNotBlank()) {
                            Text(
                                text = item.senderName,
                                color = if (isChannel) Color(0xFF00A884) else Color(item.senderColorArgb),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (item.replyToText.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .padding(vertical = 3.dp)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.Black.copy(alpha = if (isDark) 0.22f else 0.06f))
                                .padding(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(22.dp)
                                    .background(Color(0xFF00A884))
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Column {
                                Text(
                                    text = item.replyToSender.ifBlank { "Reply" },
                                    color = Color(0xFF00A884),
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Text(
                                    text = item.replyToText,
                                    color = metaColor,
                                    fontSize = 8.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    when (item.contentType) {
                        MessageContentType.IMAGE -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(104.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isDark) Color(0xFF2A3942) else Color(0xFFD9E2EC)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!item.attachmentUri.isNullOrBlank()) {
                                    AsyncImage(
                                        model = item.attachmentUri,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Text("Photo Attachment", color = metaColor, fontSize = 9.5.sp)
                                }
                                if (item.isVideoAttachment) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.55f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                            if (item.text.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(item.text, color = textColor, fontSize = 10.sp, lineHeight = 13.sp)
                            }
                        }

                        MessageContentType.VOICE_NOTE -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(metaColor.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = metaColor, modifier = Modifier.size(13.dp))
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.height(16.dp)
                                    ) {
                                        val bars = item.voiceWaveform.ifEmpty { WhatsAppPalettes.defaultWaveform }
                                        bars.take(18).forEachIndexed { idx, amp ->
                                            Box(
                                                modifier = Modifier
                                                    .width(2.5.dp)
                                                    .height((4 + amp * 12).dp)
                                                    .clip(RoundedCornerShape(1.dp))
                                                    .background(if (idx < 6) Color(0xFF53BDEB) else metaColor)
                                            )
                                        }
                                    }
                                    Text(item.voiceDuration.ifBlank { "0:24" }, color = metaColor, fontSize = 8.sp)
                                }
                            }
                        }

                        MessageContentType.DOCUMENT -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(Color.Black.copy(alpha = if (isDark) 0.22f else 0.06f))
                                    .padding(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(Color(0xFFDC2626)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Description, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.documentName, color = textColor, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(item.documentMeta, color = metaColor, fontSize = 8.sp, maxLines = 1)
                                }
                            }
                            if (item.text.isNotBlank()) {
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(item.text, color = textColor, fontSize = 10.sp, lineHeight = 13.sp)
                            }
                        }

                        MessageContentType.TEXT -> {
                            Text(item.text, color = textColor, fontSize = 10.5.sp, lineHeight = 13.5.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        modifier = Modifier.align(Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (item.isEdited) {
                            Text("Edited ", color = metaColor, fontSize = 7.5.sp)
                        }
                        Text(item.timestamp, color = metaColor, fontSize = 7.5.sp)
                        if (!isChannel && isOutgoing && item.deliveryStatus != DeliveryStatus.NONE) {
                            Spacer(modifier = Modifier.width(3.dp))
                            val tickColor = if (item.deliveryStatus == DeliveryStatus.DOUBLE_BLUE_TICK) Color(0xFF53BDEB) else metaColor
                            Icon(
                                imageVector = if (item.deliveryStatus == DeliveryStatus.SINGLE_TICK) Icons.Default.Check else Icons.Default.DoneAll,
                                contentDescription = null,
                                tint = tickColor,
                                modifier = Modifier.size(11.dp)
                            )
                        }
                    }
                }
            }

            if (isChannel && item.channelReactions.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isDark) Color(0xFF1F2C34) else Color.White,
                    shadowElevation = 1.dp,
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Text(
                        text = item.channelReactions,
                        color = textColor,
                        fontSize = 8.5.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusScreenPreview(state: WhatsAppMockupState) {
    val st = state.status
    val isDark = state.themeMode == WhatsAppThemeMode.DARK
    val isText = st.statusType == StatusType.TEXT
    val bgColor = if (isText) Color(st.backgroundColorArgb) else Color.Black

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        if (!isText && !st.mediaUri.isNullOrBlank()) {
            AsyncImage(
                model = st.mediaUri,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
            if (st.isVideoMedia) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                }
            }
        } else if (!isText) {
            Text(
                text = "Pick Image or Video\nfor Media Status",
                color = Color(0xFF94A3B8),
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        Column(modifier = Modifier.fillMaxSize()) {
            PreviewSystemBar(bar = state.systemBar, bgColor = Color.Black.copy(alpha = 0.25f))

            // Story progress segments
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(2.5.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(2.5.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = 0.4f))
                )
            }

            // Status Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PreviewAvatar(
                    uri = st.avatarUri ?: state.header.avatarUri,
                    name = st.userName,
                    sizeDp = 28,
                    fallbackBg = Color(0xFF00A884)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(st.userName.ifBlank { "My Status" }, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    Text(st.timestamp, color = Color.White.copy(alpha = 0.85f), fontSize = 9.sp)
                }
                Icon(Icons.Default.MoreVert, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
            }

            // Center content
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isText) {
                    val fontFamily = when (st.fontStyle) {
                        StatusFontStyle.SANS -> FontFamily.SansSerif
                        StatusFontStyle.SERIF -> FontFamily.Serif
                        StatusFontStyle.BOLD_DISPLAY -> FontFamily.Default
                        StatusFontStyle.MONOSPACE -> FontFamily.Monospace
                    }
                    Text(
                        text = st.textContent,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontFamily = fontFamily,
                        fontWeight = if (st.fontStyle == StatusFontStyle.BOLD_DISPLAY) FontWeight.ExtraBold else FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        lineHeight = 22.sp
                    )
                } else if (st.mediaCaption.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                            .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = st.mediaCaption,
                            color = Color.White,
                            fontSize = 10.5.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Bottom viewer sheet OR eye counter
            if (st.showViewerSheet) {
                Surface(
                    shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
                    color = if (isDark) Color(0xFF111B21) else Color.White,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF008069))
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Visibility, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Viewed by ${st.viewerCount}", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                        }
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            st.viewers.take(4).forEach { viewer ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    PreviewAvatar(uri = null, name = viewer.name, sizeDp = 20, fallbackBg = Color(0xFF00A884))
                                    Spacer(modifier = Modifier.width(7.dp))
                                    Column {
                                        Text(
                                            text = viewer.name,
                                            color = if (isDark) Color(0xFFE9EDEF) else Color(0xFF111B21),
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = viewer.viewedAt,
                                            color = Color(0xFF8696A0),
                                            fontSize = 8.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Black.copy(alpha = 0.5f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Visibility, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("${st.viewerCount}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewAvatar(
    uri: String?,
    name: String,
    sizeDp: Int,
    fallbackBg: Color
) {
    if (!uri.isNullOrBlank()) {
        AsyncImage(
            model = uri,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
        )
    } else {
        val initials = name.trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "W" }
        Box(
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(CircleShape)
                .background(fallbackBg),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initials,
                color = Color.White,
                fontSize = (sizeDp * 0.36f).sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

