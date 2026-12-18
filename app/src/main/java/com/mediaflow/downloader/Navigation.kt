package com.mediaflow.downloader

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mediaflow.downloader.theme.DesignTokens
import com.mediaflow.downloader.ui.downloads.DownloadsScreen
import com.mediaflow.downloader.ui.home.HomeScreen
import com.mediaflow.downloader.ui.home.HomeViewModel
import com.mediaflow.downloader.ui.library.LibraryScreen
import com.mediaflow.downloader.ui.settings.SettingsScreen
import com.mediaflow.downloader.ui.tools.MediaToolsScreen

enum class AppTab(val title: String) {
    HOME("Home"),
    DOWNLOADER("Queue"),
    TOOLS("Studio"),
    LIBRARY("Library"),
    SETTINGS("Settings")
}

private data class NavDest(
    val tab: AppTab,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Composable
fun MainNavigation(
    initialSharedUrl: String? = null,
    homeViewModel: HomeViewModel = viewModel()
) {
    var currentTab by rememberSaveable { mutableStateOf(AppTab.HOME) }
    var selectedToolsTab by rememberSaveable { mutableIntStateOf(0) }
    var selectedToolHint by rememberSaveable { mutableStateOf<String?>(null) }
    val activeProgress by homeViewModel.activeProgress.collectAsState()
    val activeCount = activeProgress.size

    LaunchedEffect(initialSharedUrl) {
        if (!initialSharedUrl.isNullOrBlank()) {
            currentTab = AppTab.HOME
            homeViewModel.onUrlChanged(initialSharedUrl)
            homeViewModel.analyzeUrl()
        }
    }

    val destinations = remember {
        listOf(
            NavDest(AppTab.HOME, Icons.Filled.Home, Icons.Outlined.Home),
            NavDest(AppTab.DOWNLOADER, Icons.Filled.CloudDownload, Icons.Outlined.CloudDownload),
            NavDest(AppTab.TOOLS, Icons.Filled.GridView, Icons.Outlined.GridView),
            NavDest(AppTab.LIBRARY, Icons.Filled.VideoLibrary, Icons.Outlined.VideoLibrary),
            NavDest(AppTab.SETTINGS, Icons.Filled.Settings, Icons.Outlined.Settings)
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                Column(modifier = Modifier.navigationBarsPadding()) {
                    HorizontalDivider(
                        thickness = DesignTokens.hairline,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp)
                            .padding(horizontal = 6.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        destinations.forEach { dest ->
                            val selected = currentTab == dest.tab
                            val tint = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(DesignTokens.radiusSm)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = {
                                            selectedToolHint = null
                                            currentTab = dest.tab
                                        }
                                    )
                                    .padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                // Crisp top active bar indicator
                                Box(
                                    modifier = Modifier
                                        .width(if (selected) 24.dp else 0.dp)
                                        .height(2.dp)
                                        .clip(DesignTokens.radiusXs)
                                        .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                if (dest.tab == AppTab.DOWNLOADER && activeCount > 0) {
                                    BadgedBox(
                                        badge = {
                                            Badge(
                                                containerColor = MaterialTheme.colorScheme.secondary,
                                                contentColor = MaterialTheme.colorScheme.onSecondary
                                            ) {
                                                Text(text = activeCount.toString(), fontSize = 9.sp)
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.tab.title,
                                            tint = tint,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.tab.title,
                                        tint = tint,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = dest.tab.title,
                                    fontSize = 10.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = tint
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Crossfade(
            targetState = currentTab,
            label = "tab_crossfade",
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) { tab ->
            when (tab) {
                AppTab.HOME -> {
                    HomeScreen(
                        onNavigateToDownloader = { currentTab = AppTab.DOWNLOADER },
                        onNavigateToTools = { targetTab ->
                            selectedToolHint = null
                            selectedToolsTab = targetTab
                            currentTab = AppTab.TOOLS
                        },
                        onLaunchSpecificTool = { targetTab, toolKey ->
                            selectedToolsTab = targetTab
                            selectedToolHint = toolKey
                            currentTab = AppTab.TOOLS
                        },
                        onNavigateToLibrary = { currentTab = AppTab.LIBRARY },
                        onNavigateToSettings = { currentTab = AppTab.SETTINGS },
                        viewModel = homeViewModel
                    )
                }
                AppTab.DOWNLOADER -> {
                    DownloadsScreen(
                        homeViewModel = homeViewModel
                    )
                }
                AppTab.TOOLS -> {
                    MediaToolsScreen(
                        initialTab = selectedToolsTab,
                        launchToolKey = selectedToolHint,
                        onLaunchKeyConsumed = { selectedToolHint = null }
                    )
                }
                AppTab.LIBRARY -> {
                    LibraryScreen(
                        onNavigateToDownloader = { currentTab = AppTab.DOWNLOADER }
                    )
                }
                AppTab.SETTINGS -> {
                    SettingsScreen()
                }
            }
        }
    }
}
