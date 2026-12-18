package com.mediaflow.downloader.ui.tools

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mediaflow.downloader.ui.components.StudioTabItem
import com.mediaflow.downloader.ui.components.StudioTabStrip
import com.mediaflow.downloader.ui.news.NewsToolsScreen
import com.mediaflow.downloader.ui.social.SocialToolsScreen
import com.mediaflow.downloader.ui.whatsapp.WhatsAppToolsScreen
import com.mediaflow.downloader.ui.x.XToolsScreen

/**
 * Unified Mockup Studios Hub:
 * 0 - WhatsApp (Chat, Group, Channel, Status)
 * 1 - X / Twitter (Post, Thread, Profile, Reply/Quote)
 * 2 - Breaking News & Newspaper Front-Page Studio
 * 3 - Instagram & TikTok / Reel Generator
 */
@Composable
fun FakeImageGenScreen(
    modifier: Modifier = Modifier,
    initialPlatformKey: String? = null,
    onKeyConsumed: () -> Unit = {}
) {
    var selectedPlatform by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(initialPlatformKey) {
        when (initialPlatformKey) {
            "WA" -> { selectedPlatform = 0; onKeyConsumed() }
            "X" -> { selectedPlatform = 1; onKeyConsumed() }
            "NEWS" -> { selectedPlatform = 2; onKeyConsumed() }
            "SOCIAL" -> { selectedPlatform = 3; onKeyConsumed() }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        StudioTabStrip(
            items = listOf(
                StudioTabItem(0, "WhatsApp", Icons.AutoMirrored.Filled.Chat),
                StudioTabItem(1, "X / Twitter", Icons.Default.AlternateEmail),
                StudioTabItem(2, "News & Paper", Icons.Default.Newspaper),
                StudioTabItem(3, "IG & TikTok", Icons.Default.CameraAlt)
            ),
            selectedId = selectedPlatform,
            onSelect = { selectedPlatform = it }
        )

        Spacer(modifier = Modifier.height(10.dp))

        when (selectedPlatform) {
            0 -> WhatsAppToolsScreen(modifier = Modifier.fillMaxSize())
            1 -> XToolsScreen(modifier = Modifier.fillMaxSize())
            2 -> NewsToolsScreen(modifier = Modifier.fillMaxSize())
            3 -> SocialToolsScreen(modifier = Modifier.fillMaxSize())
        }
    }
}
