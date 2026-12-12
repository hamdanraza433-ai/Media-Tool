package com.mediaflow.downloader.ui.news

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mediaflow.downloader.util.news.*

@Composable
fun NewsLivePreview(
    state: NewsMockupState,
    modifier: Modifier = Modifier,
    onPreviewClick: (() -> Unit)? = null
) {
    Surface(
        modifier = modifier
            .aspectRatio(state.aspectRatio.aspectFloat)
            .clip(RoundedCornerShape(14.dp))
            .then(if (onPreviewClick != null) Modifier.clickable(onClick = onPreviewClick) else Modifier),
        shadowElevation = 6.dp,
        shape = RoundedCornerShape(14.dp),
        color = Color(state.colors.paperBgArgb)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when (state.mode) {
                NewsMode.NEWSPAPER_FRONT_PAGE -> NewspaperFrontPagePreview(state)
                NewsMode.BREAKING_NEWS_CARD -> BreakingNewsCardPreview(state)
                NewsMode.EDITORIAL_CUTOUT -> EditorialCutoutPreview(state)
            }
            if (state.showWatermark) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.45f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                ) {
                    Text(
                        text = "MediaFlow Press Studio",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 6.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun NewspaperFrontPagePreview(state: NewsMockupState) {
    val paper = Color(state.colors.paperBgArgb)
    val ink = Color(state.colors.textColorArgb)
    val primary = Color(state.colors.primaryBrandArgb)
    val accent = Color(state.colors.breakingAccentArgb)
    val border = Color(state.colors.borderColorArgb)
    val badgeBg = Color(state.colors.badgeColorArgb)

    val headFont = resolveComposeFont(state.typography.headlineFont)
    val bodyFont = resolveComposeFont(state.typography.bodyFont)
    val align = resolveComposeAlign(state.typography.textAlign)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(paper)
            .border(1.dp, border)
            .padding(8.dp)
    ) {
        if (state.visibility.showMasthead) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (!state.branding.logoUri.isNullOrBlank()) {
                    AsyncImage(
                        model = state.branding.logoUri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(20.dp).clip(CircleShape)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = state.branding.publicationName,
                    color = primary,
                    fontFamily = headFont,
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )
            }
            if (state.branding.tagline.isNotBlank()) {
                Text(
                    text = state.branding.tagline,
                    color = ink,
                    fontSize = 6.5.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            HorizontalDivider(color = border, thickness = 1.2.dp, modifier = Modifier.padding(vertical = 2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(state.branding.editionVolume, color = ink, fontSize = 6.sp, fontWeight = FontWeight.Bold)
                Text("${state.branding.dateText} • ${state.branding.locationText}", color = ink, fontSize = 6.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(state.branding.priceLabel, color = ink, fontSize = 6.sp, fontWeight = FontWeight.Bold)
            }
            HorizontalDivider(color = border, thickness = 1.dp, modifier = Modifier.padding(top = 2.dp, bottom = 5.dp))
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            if (state.kickerTag.isNotBlank()) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = if (state.typography.textAlign == NewsTextAlign.RIGHT) Alignment.CenterEnd else Alignment.CenterStart
                ) {
                    Surface(shape = RoundedCornerShape(2.dp), color = badgeBg) {
                        Text(
                            text = state.kickerTag,
                            color = Color.White,
                            fontSize = 7.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
            }

            Text(
                text = state.headline,
                color = ink,
                fontFamily = headFont,
                fontWeight = if (state.typography.isBoldHeadline) FontWeight.ExtraBold else FontWeight.Medium,
                fontSize = (13.5f * state.typography.headlineSizeScale).sp,
                lineHeight = (15.5f * state.typography.headlineSizeScale * (state.typography.lineHeightMultiplier / 1.15f)).sp,
                textAlign = align,
                modifier = Modifier.fillMaxWidth()
            )
            if (state.subheadline.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = state.subheadline,
                    color = ink.copy(alpha = 0.85f),
                    fontFamily = bodyFont,
                    fontSize = (8.5f * state.typography.bodySizeScale).sp,
                    textAlign = align,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (state.byline.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = state.byline,
                    color = accent,
                    fontSize = 6.5.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = align,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            HorizontalDivider(color = border.copy(alpha = 0.6f), thickness = 0.6.dp, modifier = Modifier.padding(vertical = 4.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val hasSidebar = state.visibility.showSidebarFacts && state.sidebarPoints.isNotEmpty()
                Column(modifier = Modifier.weight(if (hasSidebar) 0.72f else 1f)) {
                    if (state.visibility.showMainPhoto) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(80.dp)
                                .clipToBounds()
                                .background(ink.copy(alpha = 0.1f))
                                .border(0.7.dp, border),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!state.media.mainPhotoUri.isNullOrBlank()) {
                                AsyncImage(
                                    model = state.media.mainPhotoUri,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer(
                                            scaleX = state.media.mainPhotoZoom,
                                            scaleY = state.media.mainPhotoZoom,
                                            translationX = state.media.mainPhotoPanX * 30f,
                                            translationY = state.media.mainPhotoPanY * 30f
                                        )
                                )
                            } else {
                                Text("MAIN PHOTO", color = ink.copy(alpha = 0.5f), fontSize = 8.sp)
                            }
                            if (state.visibility.showInsetPhoto && !state.media.insetPhotoUri.isNullOrBlank()) {
                                AsyncImage(
                                    model = state.media.insetPhotoUri,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(4.dp)
                                        .size(width = 34.dp, height = 24.dp)
                                        .border(1.dp, Color.White)
                                )
                            }
                        }
                        if (state.media.photoCaption.isNotBlank()) {
                            Text(
                                text = "${state.media.photoCaption} • ${state.media.photoCredit}",
                                color = ink.copy(alpha = 0.75f),
                                fontSize = 6.sp,
                                lineHeight = 7.5.sp,
                                textAlign = align,
                                modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 4.dp)
                            )
                        }
                    }

                    val combined = state.dateline + state.bodyParagraphs.joinToString(" ")
                    val cols = state.bodyColumns.coerceIn(1, 3)
                    val words = combined.split(" ")
                    val chunk = (words.size + cols - 1) / cols.coerceAtLeast(1)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        for (c in 0 until cols) {
                            val slice = words.drop(c * chunk).take(chunk).joinToString(" ")
                            Text(
                                text = slice,
                                color = ink,
                                fontFamily = bodyFont,
                                fontSize = (7.2f * state.typography.bodySizeScale).sp,
                                lineHeight = (9f * state.typography.bodySizeScale * (state.typography.lineHeightMultiplier / 1.15f)).sp,
                                textAlign = align,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (state.visibility.showPullQuote && state.pullQuote.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        HorizontalDivider(color = accent, thickness = 1.dp)
                        Text(
                            text = state.pullQuote,
                            color = primary,
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                            fontStyle = FontStyle.Italic,
                            fontSize = 8.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                        )
                        HorizontalDivider(color = accent, thickness = 1.dp)
                    }
                }

                if (hasSidebar) {
                    Column(
                        modifier = Modifier
                            .weight(0.28f)
                            .background(primary.copy(alpha = 0.08f))
                            .border(0.7.dp, border)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(primary)
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Text(state.sidebarTitle, color = Color.White, fontSize = 6.5.sp, fontWeight = FontWeight.Bold)
                        }
                        Column(modifier = Modifier.padding(4.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            state.sidebarPoints.forEach { pt ->
                                Text("• $pt", color = ink, fontFamily = bodyFont, fontSize = 6.2.sp, lineHeight = 8.sp, textAlign = align)
                            }
                        }
                    }
                }
            }
        }

        if (state.visibility.showTicker && state.bottomTickerText.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(primary),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .background(accent)
                        .padding(horizontal = 5.dp, vertical = 3.dp)
                ) {
                    Text("TICKER", color = Color.White, fontSize = 6.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = state.bottomTickerText,
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 6.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun BreakingNewsCardPreview(state: NewsMockupState) {
    val accent = Color(state.colors.breakingAccentArgb)
    val primary = Color(state.colors.primaryBrandArgb)
    val badgeBg = Color(state.colors.badgeColorArgb)
    val headFont = resolveComposeFont(state.typography.headlineFont)

    Box(modifier = Modifier.fillMaxSize().background(primary)) {
        if (!state.media.mainPhotoUri.isNullOrBlank()) {
            AsyncImage(
                model = state.media.mainPhotoUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = state.media.mainPhotoZoom,
                        scaleY = state.media.mainPhotoZoom,
                        translationX = state.media.mainPhotoPanX * 30f,
                        translationY = state.media.mainPhotoPanY * 30f
                    )
            )
        } else {
            Text(
                text = "BROADCAST SCENE / PHOTO",
                color = Color.White.copy(alpha = 0.45f),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // Top badges
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(shape = RoundedCornerShape(4.dp), color = Color(0xD80F172A)) {
                Text(
                    text = state.branding.publicationName,
                    color = Color.White,
                    fontSize = 7.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
            Surface(shape = RoundedCornerShape(4.dp), color = badgeBg) {
                Text(
                    text = "● LIVE",
                    color = Color.White,
                    fontSize = 7.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
        }

        // Bottom Lower-Third Overlay
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color(0xE00C101A))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .background(accent)
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(state.kickerTag.ifBlank { "BREAKING NEWS" }, color = Color.White, fontSize = 8.5.sp, fontWeight = FontWeight.Black)
                Text(state.branding.dateText, color = Color.White.copy(alpha = 0.9f), fontSize = 7.sp)
            }
            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                Text(
                    text = state.headline,
                    color = Color.White,
                    fontFamily = headFont,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = (11.5f * state.typography.headlineSizeScale).sp,
                    lineHeight = (13.5f * state.typography.headlineSizeScale).sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (state.subheadline.isNotBlank()) {
                    Text(
                        text = state.subheadline,
                        color = Color(0xFFE2E8F0),
                        fontSize = 7.5.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (state.visibility.showTicker && state.bottomTickerText.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth().background(primary),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.background(accent).padding(horizontal = 5.dp, vertical = 2.dp)) {
                        Text("TICKER", color = Color.White, fontSize = 6.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = state.bottomTickerText,
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 6.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorialCutoutPreview(state: NewsMockupState) {
    val bg = Color(state.colors.paperBgArgb)
    val ink = Color(state.colors.textColorArgb)
    val primary = Color(state.colors.primaryBrandArgb)
    val accent = Color(state.colors.breakingAccentArgb)
    val border = Color(state.colors.borderColorArgb)
    val headFont = resolveComposeFont(state.typography.headlineFont)
    val bodyFont = resolveComposeFont(state.typography.bodyFont)
    val align = resolveComposeAlign(state.typography.textAlign)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFE2E8F0))
            .padding(10.dp)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .border(1.dp, border, RoundedCornerShape(4.dp)),
            shape = RoundedCornerShape(4.dp),
            shadowElevation = 4.dp,
            color = bg
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text("${state.branding.publicationName} • ${state.kickerTag}", color = accent, fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                HorizontalDivider(color = primary, thickness = 1.5.dp)
                Text(
                    text = state.headline,
                    color = ink,
                    fontFamily = headFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = (13f * state.typography.headlineSizeScale).sp,
                    textAlign = align,
                    modifier = Modifier.fillMaxWidth()
                )
                if (state.byline.isNotBlank()) {
                    Text("${state.byline} • ${state.branding.dateText}", color = primary, fontSize = 7.sp, fontWeight = FontWeight.SemiBold, textAlign = align, modifier = Modifier.fillMaxWidth())
                }
                if (state.visibility.showPullQuote && state.pullQuote.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(accent.copy(alpha = 0.08f))
                            .padding(6.dp)
                    ) {
                        Box(modifier = Modifier.width(3.dp).height(24.dp).background(accent))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(state.pullQuote, color = primary, fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Bold, fontSize = 8.5.sp)
                    }
                }
                if (state.visibility.showMainPhoto && !state.media.mainPhotoUri.isNullOrBlank()) {
                    AsyncImage(
                        model = state.media.mainPhotoUri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(64.dp)
                    )
                }
                Text(
                    text = state.bodyParagraphs.joinToString("\n\n"),
                    color = ink,
                    fontFamily = bodyFont,
                    fontSize = (8f * state.typography.bodySizeScale).sp,
                    lineHeight = (10.5f * state.typography.bodySizeScale).sp,
                    textAlign = align,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

private fun resolveComposeFont(family: NewsFontFamily): FontFamily = when (family) {
    NewsFontFamily.SERIF -> FontFamily.Serif
    NewsFontFamily.SANS_SERIF -> FontFamily.SansSerif
    NewsFontFamily.CONDENSED -> FontFamily.SansSerif
    NewsFontFamily.MONOSPACE -> FontFamily.Monospace
    NewsFontFamily.RTL_URDU -> FontFamily.Default
}

private fun resolveComposeAlign(align: NewsTextAlign): TextAlign = when (align) {
    NewsTextAlign.LEFT -> TextAlign.Start
    NewsTextAlign.CENTER -> TextAlign.Center
    NewsTextAlign.RIGHT -> TextAlign.End
}

