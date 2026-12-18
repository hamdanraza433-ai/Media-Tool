package com.mediaflow.downloader.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mediaflow.downloader.data.model.Platform
import com.mediaflow.downloader.theme.DesignTokens

@Composable
fun SupportedPlatformsBar(
    modifier: Modifier = Modifier
) {
    val platforms = listOf(
        Platform.INSTAGRAM,
        Platform.YOUTUBE,
        Platform.TIKTOK,
        Platform.FACEBOOK,
        Platform.TWITTER,
        Platform.PINTEREST,
        Platform.REDDIT
    )

    var selectedPlatformHint by remember { mutableStateOf<Platform?>(null) }

    val platformHints = mapOf(
        Platform.INSTAGRAM to "Public posts, reels, carousels & /share/ links",
        Platform.YOUTUBE to "MP4 videos, Shorts, M4A / WAV audio",
        Platform.TIKTOK to "Videos without watermark, photo carousels, audio",
        Platform.FACEBOOK to "Public Reels & video clips",
        Platform.TWITTER to "X/Twitter video posts, images & GIFs",
        Platform.PINTEREST to "High-res image & video pins",
        Platform.REDDIT to "Posts with synced video/audio & galleries"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            platforms.forEach { platform ->
                val isSelected = selectedPlatformHint == platform
                val activeBorder = if (isSelected) platform.brandColor else MaterialTheme.colorScheme.outlineVariant

                Surface(
                    shape = DesignTokens.radiusXs,
                    color = if (isSelected) platform.brandColor.copy(alpha = 0.12f)
                    else MaterialTheme.colorScheme.background,
                    border = BorderStroke(DesignTokens.hairline, activeBorder),
                    modifier = Modifier
                        .clip(DesignTokens.radiusXs)
                        .clickable {
                            selectedPlatformHint = if (isSelected) null else platform
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(platform.brandColor)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = platform.displayName,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 10.5.sp,
                                letterSpacing = 0.sp,
                                color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = selectedPlatformHint != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            selectedPlatformHint?.let { platform ->
                Surface(
                    shape = DesignTokens.radiusSm,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(DesignTokens.hairline, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = platform.brandColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${platform.displayName}: ${platformHints[platform] ?: "Public media supported"}",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp)
                        )
                    }
                }
            }
        }
    }
}
