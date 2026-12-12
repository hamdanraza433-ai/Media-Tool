package com.mediaflow.downloader.ui.tools

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mediaflow.downloader.ui.news.NewsToolsScreen
import com.mediaflow.downloader.ui.social.SocialToolsScreen
import com.mediaflow.downloader.ui.whatsapp.WhatsAppToolsScreen
import com.mediaflow.downloader.ui.x.XToolsScreen

/**
 * Unified Fake Image Gen Hub combining:
 * 0 - WhatsApp (Chat, Group, Channel, Status)
 * 1 - X / Twitter (Post, Thread, Profile, Reply/Quote)
 * 2 - Breaking News & Newspaper Front-Page Studio
 * 3 - Instagram & TikTok / Reel Generator
 */
@Composable
fun FakeImageGenScreen(
    modifier: Modifier = Modifier
) {
    var selectedPlatform by rememberSaveable { mutableIntStateOf(0) }

    Column(modifier = modifier.fillMaxSize()) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                PlatformPill(
                    label = "WhatsApp",
                    icon = Icons.AutoMirrored.Filled.Chat,
                    activeColor = Color(0xFF00A884),
                    selected = selectedPlatform == 0,
                    onClick = { selectedPlatform = 0 }
                )
                PlatformPill(
                    label = "X (Twitter)",
                    icon = Icons.Default.AlternateEmail,
                    activeColor = Color(0xFF1D9BF0),
                    selected = selectedPlatform == 1,
                    onClick = { selectedPlatform = 1 }
                )
                PlatformPill(
                    label = "News & Paper",
                    icon = Icons.Default.Newspaper,
                    activeColor = Color(0xFF991B1B),
                    selected = selectedPlatform == 2,
                    onClick = { selectedPlatform = 2 }
                )
                PlatformPill(
                    label = "IG & TikTok",
                    icon = Icons.Default.CameraAlt,
                    activeColor = Color(0xFFE11D48),
                    selected = selectedPlatform == 3,
                    onClick = { selectedPlatform = 3 }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        when (selectedPlatform) {
            0 -> WhatsAppToolsScreen(modifier = Modifier.fillMaxSize())
            1 -> XToolsScreen(modifier = Modifier.fillMaxSize())
            2 -> NewsToolsScreen(modifier = Modifier.fillMaxSize())
            3 -> SocialToolsScreen(modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun PlatformPill(
    label: String,
    icon: ImageVector,
    activeColor: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) activeColor else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}
