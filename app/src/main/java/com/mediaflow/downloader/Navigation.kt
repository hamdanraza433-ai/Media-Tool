package com.mediaflow.downloader

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mediaflow.downloader.ui.downloads.DownloadsScreen
import com.mediaflow.downloader.ui.home.HomeScreen
import com.mediaflow.downloader.ui.home.HomeViewModel
import com.mediaflow.downloader.ui.library.LibraryScreen
import com.mediaflow.downloader.ui.settings.SettingsScreen
import com.mediaflow.downloader.ui.tools.MediaToolsScreen

enum class AppTab(val title: String) {
    HOME("Home"),
    DOWNLOADER("Downloader"),
    TOOLS("Media Tools"),
    LIBRARY("Library"),
    SETTINGS("Settings")
}

@Composable
fun MainNavigation(
    initialSharedUrl: String? = null,
    homeViewModel: HomeViewModel = viewModel()
) {
    var currentTab by rememberSaveable { mutableStateOf(AppTab.HOME) }
    var selectedToolsTab by rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }
    val activeProgress by homeViewModel.activeProgress.collectAsState()
    val activeCount = activeProgress.size

    LaunchedEffect(initialSharedUrl) {
        if (!initialSharedUrl.isNullOrBlank()) {
            currentTab = AppTab.HOME
            homeViewModel.onUrlChanged(initialSharedUrl)
            homeViewModel.analyzeUrl()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp
            ) {
                // 1. HOME
                NavigationBarItem(
                    selected = currentTab == AppTab.HOME,
                    onClick = { currentTab = AppTab.HOME },
                    icon = {
                        Icon(
                            imageVector = if (currentTab == AppTab.HOME) Icons.Filled.Home else Icons.Outlined.Home,
                            contentDescription = "Home"
                        )
                    },
                    label = {
                        Text(
                            text = "Home",
                            fontWeight = if (currentTab == AppTab.HOME) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 11.sp
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                    )
                )

                // 2. DOWNLOADER
                NavigationBarItem(
                    selected = currentTab == AppTab.DOWNLOADER,
                    onClick = { currentTab = AppTab.DOWNLOADER },
                    icon = {
                        if (activeCount > 0) {
                            BadgedBox(
                                badge = {
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ) {
                                        Text(text = activeCount.toString(), fontSize = 9.sp)
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = if (currentTab == AppTab.DOWNLOADER) Icons.Filled.CloudDownload else Icons.Outlined.CloudDownload,
                                    contentDescription = "Downloader"
                                )
                            }
                        } else {
                            Icon(
                                imageVector = if (currentTab == AppTab.DOWNLOADER) Icons.Filled.CloudDownload else Icons.Outlined.CloudDownload,
                                contentDescription = "Downloader"
                            )
                        }
                    },
                    label = {
                        Text(
                            text = "Downloader",
                            fontWeight = if (currentTab == AppTab.DOWNLOADER) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 11.sp
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                    )
                )

                // 3. MEDIA TOOLS
                NavigationBarItem(
                    selected = currentTab == AppTab.TOOLS,
                    onClick = { currentTab = AppTab.TOOLS },
                    icon = {
                        Icon(
                            imageVector = if (currentTab == AppTab.TOOLS) Icons.Filled.AutoFixHigh else Icons.Outlined.AutoFixHigh,
                            contentDescription = "Media Tools"
                        )
                    },
                    label = {
                        Text(
                            text = "Tools",
                            fontWeight = if (currentTab == AppTab.TOOLS) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 11.sp
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                    )
                )

                // 4. LIBRARY
                NavigationBarItem(
                    selected = currentTab == AppTab.LIBRARY,
                    onClick = { currentTab = AppTab.LIBRARY },
                    icon = {
                        Icon(
                            imageVector = if (currentTab == AppTab.LIBRARY) Icons.Filled.VideoLibrary else Icons.Outlined.VideoLibrary,
                            contentDescription = "Library"
                        )
                    },
                    label = {
                        Text(
                            text = "Library",
                            fontWeight = if (currentTab == AppTab.LIBRARY) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 11.sp
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                    )
                )

                // 5. SETTINGS
                NavigationBarItem(
                    selected = currentTab == AppTab.SETTINGS,
                    onClick = { currentTab = AppTab.SETTINGS },
                    icon = {
                        Icon(
                            imageVector = if (currentTab == AppTab.SETTINGS) Icons.Filled.Settings else Icons.Outlined.Settings,
                            contentDescription = "Settings"
                        )
                    },
                    label = {
                        Text(
                            text = "Settings",
                            fontWeight = if (currentTab == AppTab.SETTINGS) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 11.sp
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                    )
                )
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
                            selectedToolsTab = targetTab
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
                        initialTab = selectedToolsTab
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
