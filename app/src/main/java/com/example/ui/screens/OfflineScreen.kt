package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Track
import com.example.ui.components.TrackListItem
import com.example.ui.theme.AshGrey
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PlatinumWhite
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceCardElevated
import com.example.viewmodel.AuraMusicViewModel

@Composable
fun OfflineScreen(
    viewModel: AuraMusicViewModel,
    onNavigateToDiscover: () -> Unit,
    modifier: Modifier = Modifier
) {
    val downloadedTracks by viewModel.downloadedTracks.collectAsState()
    val deviceTracks by viewModel.localDeviceTracks.collectAsState()
    val subTab by viewModel.offlineSubTab.collectAsState()
    val currentTrack by viewModel.currentTrack.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()

    val currentList = if (subTab == 0) downloadedTracks else deviceTracks

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "OFFLINE LIBRARY",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Black,
                            letterSpacing = 2.sp
                        ),
                        color = PlatinumWhite
                    )
                    Text(
                        text = "Zero Internet Required • Device Storage",
                        style = MaterialTheme.typography.bodySmall,
                        color = AshGrey
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(EmeraldMint.copy(alpha = 0.15f))
                        .border(1.dp, EmeraldMint.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.WifiOff,
                        contentDescription = "Offline Mode Active",
                        tint = EmeraldMint,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "READY",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = EmeraldMint,
                        fontSize = 10.sp
                    )
                }
            }
        }

        // Offline Metric Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(SurfaceCardElevated)
                    .border(1.dp, SurfaceBorder, RoundedCornerShape(18.dp))
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(EmeraldMint.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.DownloadDone,
                                contentDescription = null,
                                tint = EmeraldMint,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = "${downloadedTracks.size} Downloaded Songs",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = PlatinumWhite
                            )
                            Text(
                                text = "${deviceTracks.size} local device tracks indexed",
                                style = MaterialTheme.typography.bodySmall,
                                color = AshGrey
                            )
                        }
                    }

                    if (subTab == 1) {
                        IconButton(
                            onClick = { viewModel.scanDeviceMusic() },
                            modifier = Modifier.testTag("rescan_device_audio_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Rescan device music",
                                tint = CyanGlow
                            )
                        }
                    }
                }
            }
        }

        // Sub-tabs: Downloads vs Device Audio
        item {
            TabRow(
                selectedTabIndex = subTab,
                containerColor = SurfaceCard,
                contentColor = PlatinumWhite,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        Modifier.tabIndicatorOffset(tabPositions[subTab]),
                        color = CyanGlow,
                        height = 3.dp
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
            ) {
                Tab(
                    selected = subTab == 0,
                    onClick = { viewModel.offlineSubTab.value = 0 },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("App Downloads (${downloadedTracks.size})", fontSize = 13.sp)
                        }
                    },
                    modifier = Modifier.testTag("tab_app_downloads")
                )
                Tab(
                    selected = subTab == 1,
                    onClick = {
                        viewModel.offlineSubTab.value = 1
                        viewModel.scanDeviceMusic()
                    },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Smartphone, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Device Files (${deviceTracks.size})", fontSize = 13.sp)
                        }
                    },
                    modifier = Modifier.testTag("tab_device_files")
                )
            }
        }

        // Track items or empty state
        if (currentList.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(SurfaceCardElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (subTab == 0) Icons.Default.CloudDownload else Icons.Default.FolderOpen,
                                contentDescription = null,
                                tint = AshGrey,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = if (subTab == 0) "No downloaded songs yet" else "No local audio files found",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = PlatinumWhite
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (subTab == 0)
                                "Tap the download icon on any song in Discover to save it for offline playback."
                            else
                                "Grant storage permission or add MP3/M4A files to your phone's Music folder.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AshGrey,
                            modifier = Modifier.padding(horizontal = 24.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )

                        if (subTab == 0) {
                            Spacer(modifier = Modifier.height(18.dp))
                            ElevatedButton(
                                onClick = onNavigateToDiscover,
                                colors = ButtonDefaults.elevatedButtonColors(
                                    containerColor = PlatinumWhite,
                                    contentColor = ObsidianBlack
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("browse_discover_btn")
                            ) {
                                Text("Browse Discover", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        } else {
            items(currentList, key = { it.id }) { track ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TrackListItem(
                        track = track,
                        isCurrent = currentTrack?.id == track.id,
                        isPlaying = isPlaying,
                        downloadProgress = null,
                        onClick = { viewModel.playTrack(track, currentList) },
                        onDownloadClick = {},
                        onFavoriteClick = { viewModel.toggleFavorite(track) },
                        modifier = Modifier.weight(1f)
                    )

                    if (subTab == 0) {
                        IconButton(
                            onClick = { viewModel.deleteDownloadedTrack(track.id) },
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("delete_download_${track.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Delete download",
                                tint = CrimsonAlert.copy(alpha = 0.8f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(110.dp))
        }
    }
}
