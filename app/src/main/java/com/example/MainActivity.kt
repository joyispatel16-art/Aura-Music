package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.draw.alpha
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material.icons.outlined.TwoWheeler
import com.example.ui.components.YouTubeMusicPlayer
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.ui.components.MiniPlayer
import com.example.ui.screens.AmplifierScreen
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.NowPlayingSheet
import com.example.ui.screens.OfflineScreen
import com.example.ui.screens.RiderCockpitScreen
import com.example.ui.theme.AshGrey
import com.example.ui.theme.AuraMusicTheme
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PlatinumWhite
import com.example.ui.theme.SurfaceCard
import com.example.viewmodel.AuraMusicViewModel
import com.example.viewmodel.AuraNavTab

class MainActivity : ComponentActivity() {

    private val viewModel: AuraMusicViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            AuraMusicTheme {
                AuraMusicApp(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshNotification()
    }
}

@Composable
fun AuraMusicApp(viewModel: AuraMusicViewModel) {
    val currentTab by viewModel.currentTab.collectAsState()
    val isNowPlayingExpanded by viewModel.isNowPlayingSheetExpanded.collectAsState()
    val currentTrack by viewModel.currentTrack.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val currentPosition by viewModel.currentPosition.collectAsState()
    val duration by viewModel.duration.collectAsState()
    val isChetakConnected by viewModel.isChetakConnected.collectAsState()
    val hasOpenedYouTube by viewModel.hasOpenedYouTube.collectAsState()

    LaunchedEffect(currentTab) {
        if (currentTab == AuraNavTab.YOUTUBE && !hasOpenedYouTube) {
            viewModel.hasOpenedYouTube.value = true
        }
    }

    // Request permissions (Notifications for foreground media service & audio read)
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions[Manifest.permission.READ_MEDIA_AUDIO] == true ||
            permissions[Manifest.permission.READ_EXTERNAL_STORAGE] == true
        ) {
            viewModel.scanDeviceMusic()
        }
        if (permissions[Manifest.permission.POST_NOTIFICATIONS] == true) {
            viewModel.refreshNotification()
        }
    }

    LaunchedEffect(Unit) {
        val permsToRequest = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permsToRequest.add(Manifest.permission.POST_NOTIFICATIONS)
            permsToRequest.add(Manifest.permission.READ_MEDIA_AUDIO)
        } else {
            permsToRequest.add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        permissionLauncher.launch(permsToRequest.toTypedArray())
    }

    // Predictive back / BackHandler handling
    BackHandler(enabled = isNowPlayingExpanded || currentTab != AuraNavTab.DISCOVER) {
        if (isNowPlayingExpanded) {
            viewModel.isNowPlayingSheetExpanded.value = false
        } else if (currentTab != AuraNavTab.DISCOVER) {
            viewModel.currentTab.value = AuraNavTab.DISCOVER
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(ObsidianBlack)) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianBlack,
            bottomBar = {
                Column(
                    modifier = Modifier
                        .background(ObsidianBlack)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                ) {
                    // Floating MiniPlayer docked directly above Navigation Bar
                    if (currentTrack != null && !isNowPlayingExpanded) {
                        MiniPlayer(
                            track = currentTrack,
                            isPlaying = isPlaying,
                            currentPositionMs = currentPosition,
                            durationMs = duration.coerceAtLeast(currentTrack?.durationMs ?: 0L),
                            isChetakConnected = isChetakConnected,
                            onPlayPauseClick = { viewModel.togglePlayPause() },
                            onSkipNextClick = { viewModel.skipNext() },
                            onExpandClick = { viewModel.isNowPlayingSheetExpanded.value = true }
                        )
                    }

                    // Bottom Navigation Bar
                    NavigationBar(
                        containerColor = ObsidianBlack,
                        tonalElevation = 0.dp
                    ) {
                        NavigationBarItem(
                            selected = currentTab == AuraNavTab.DISCOVER,
                            onClick = { viewModel.currentTab.value = AuraNavTab.DISCOVER },
                            icon = {
                                Icon(
                                    imageVector = if (currentTab == AuraNavTab.DISCOVER) Icons.Default.Explore else Icons.Outlined.Explore,
                                    contentDescription = stringResource(R.string.tab_discover)
                                )
                            },
                            label = { Text(stringResource(R.string.tab_discover), fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = ObsidianBlack,
                                selectedTextColor = PlatinumWhite,
                                indicatorColor = PlatinumWhite,
                                unselectedIconColor = AshGrey,
                                unselectedTextColor = AshGrey
                            ),
                            modifier = Modifier.testTag("nav_tab_discover")
                        )

                        NavigationBarItem(
                            selected = currentTab == AuraNavTab.YOUTUBE,
                            onClick = { viewModel.currentTab.value = AuraNavTab.YOUTUBE },
                            icon = {
                                Icon(
                                    imageVector = if (currentTab == AuraNavTab.YOUTUBE) Icons.Default.SmartDisplay else Icons.Outlined.SmartDisplay,
                                    contentDescription = stringResource(R.string.tab_youtube)
                                )
                            },
                            label = { Text(stringResource(R.string.tab_youtube), fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = ObsidianBlack,
                                selectedTextColor = Color(0xFFFF4E4E),
                                indicatorColor = Color(0xFFFF4E4E),
                                unselectedIconColor = AshGrey,
                                unselectedTextColor = AshGrey
                            ),
                            modifier = Modifier.testTag("nav_tab_youtube")
                        )

                        NavigationBarItem(
                            selected = currentTab == AuraNavTab.OFFLINE,
                            onClick = { viewModel.currentTab.value = AuraNavTab.OFFLINE },
                            icon = {
                                Icon(
                                    imageVector = if (currentTab == AuraNavTab.OFFLINE) Icons.Default.CloudDownload else Icons.Outlined.CloudDownload,
                                    contentDescription = stringResource(R.string.tab_offline)
                                )
                            },
                            label = { Text(stringResource(R.string.tab_offline), fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = ObsidianBlack,
                                selectedTextColor = PlatinumWhite,
                                indicatorColor = PlatinumWhite,
                                unselectedIconColor = AshGrey,
                                unselectedTextColor = AshGrey
                            ),
                            modifier = Modifier.testTag("nav_tab_offline")
                        )

                        NavigationBarItem(
                            selected = currentTab == AuraNavTab.AMPLIFIER,
                            onClick = { viewModel.currentTab.value = AuraNavTab.AMPLIFIER },
                            icon = {
                                Icon(
                                    imageVector = if (currentTab == AuraNavTab.AMPLIFIER) Icons.Default.GraphicEq else Icons.Outlined.GraphicEq,
                                    contentDescription = stringResource(R.string.tab_amplifier)
                                )
                            },
                            label = { Text(stringResource(R.string.tab_amplifier), fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = ObsidianBlack,
                                selectedTextColor = CyanGlow,
                                indicatorColor = CyanGlow,
                                unselectedIconColor = AshGrey,
                                unselectedTextColor = AshGrey
                            ),
                            modifier = Modifier.testTag("nav_tab_amplifier")
                        )

                        NavigationBarItem(
                            selected = currentTab == AuraNavTab.CHETAK_RIDE,
                            onClick = { viewModel.currentTab.value = AuraNavTab.CHETAK_RIDE },
                            icon = {
                                Icon(
                                    imageVector = if (currentTab == AuraNavTab.CHETAK_RIDE) Icons.Default.TwoWheeler else Icons.Outlined.TwoWheeler,
                                    contentDescription = stringResource(R.string.tab_rider)
                                )
                            },
                            label = { Text(stringResource(R.string.tab_rider), fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = ObsidianBlack,
                                selectedTextColor = EmeraldMint,
                                indicatorColor = EmeraldMint,
                                unselectedIconColor = AshGrey,
                                unselectedTextColor = AshGrey
                            ),
                            modifier = Modifier.testTag("nav_tab_rider")
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                // Persistent YouTube Player: Initialized on first visit and kept alive in background so audio never stops
                if (hasOpenedYouTube || currentTab == AuraNavTab.YOUTUBE) {
                    Box(
                        modifier = if (currentTab == AuraNavTab.YOUTUBE) {
                            Modifier.fillMaxSize()
                        } else {
                            Modifier
                                .size(1.dp)
                                .alpha(0.001f)
                        }
                    ) {
                        YouTubeMusicPlayer(viewModel = viewModel)
                    }
                }

                // Foreground active screens
                when (currentTab) {
                    AuraNavTab.DISCOVER -> DiscoverScreen(
                        viewModel = viewModel,
                        onOpenYouTube = { viewModel.currentTab.value = AuraNavTab.YOUTUBE }
                    )
                    AuraNavTab.YOUTUBE -> Unit
                    AuraNavTab.OFFLINE -> OfflineScreen(
                        viewModel = viewModel,
                        onNavigateToDiscover = { viewModel.currentTab.value = AuraNavTab.DISCOVER }
                    )
                    AuraNavTab.AMPLIFIER -> AmplifierScreen(viewModel = viewModel)
                    AuraNavTab.CHETAK_RIDE -> RiderCockpitScreen(viewModel = viewModel)
                }
            }
        }

        // Full-screen Now Playing Modal Sheet
        NowPlayingSheet(
            viewModel = viewModel,
            isVisible = isNowPlayingExpanded,
            onDismiss = { viewModel.isNowPlayingSheetExpanded.value = false }
        )
    }
}
