package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.SurroundSound
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.WaveformVisualizer
import com.example.ui.theme.AshGrey
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PlatinumWhite
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceCardElevated
import com.example.viewmodel.AuraMusicViewModel

@Composable
fun AmplifierScreen(
    viewModel: AuraMusicViewModel,
    modifier: Modifier = Modifier
) {
    val eqState by viewModel.equalizerState.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()

    val presets = listOf(
        "Chetak Helmet Ride",
        "Aura Clean",
        "Bass Maximizer",
        "Vocal Clarity",
        "Electronic Punch",
        "Rock Drive"
    )

    val bandLabels = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz")

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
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
                        text = "SOUND AMPLIFIER",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Black,
                            letterSpacing = 2.sp
                        ),
                        color = PlatinumWhite
                    )
                    Text(
                        text = "Hardware DSP • Loudness Gain • 5-Band EQ",
                        style = MaterialTheme.typography.bodySmall,
                        color = AshGrey
                    )
                }

                Switch(
                    checked = eqState.isEnabled,
                    onCheckedChange = { checked ->
                        val updated = eqState.copy(isEnabled = checked)
                        viewModel.equalizerState.value = updated
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ObsidianBlack,
                        checkedTrackColor = CyanGlow,
                        uncheckedThumbColor = AshGrey,
                        uncheckedTrackColor = SurfaceCard
                    ),
                    modifier = Modifier.testTag("eq_master_switch")
                )
            }
        }

        // Live Audio Spectrum Visualizer Box
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SurfaceCardElevated)
                    .border(1.dp, SurfaceBorder, RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Acoustic Profile: ${eqState.selectedPresetName}", color = PlatinumWhite, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Text(
                            text = if (isPlaying) "STREAMING LIVE" else "READY",
                            color = if (isPlaying) EmeraldMint else AshGrey,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    WaveformVisualizer(
                        isPlaying = isPlaying,
                        barCount = 28,
                        height = 54.dp,
                        barColor = CyanGlow
                    )
                }
            }
        }

        // Master Loudness Gain Amplifier (+0dB to +12dB / 200% Boost)
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(SurfaceCard)
                    .border(1.dp, SurfaceBorder, RoundedCornerShape(18.dp))
                    .padding(16.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(CyanGlow.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.VolumeUp, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(20.dp))
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("Loudness Amplifier", color = PlatinumWhite, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text("Boosts volume beyond standard limits", color = AshGrey, fontSize = 12.sp)
                            }
                        }

                        val gainDb = eqState.masterGainMb / 100f
                        Text(
                            text = String.format("+%.1f dB", gainDb),
                            color = CyanGlow,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Slider(
                        value = eqState.masterGainMb.toFloat(),
                        onValueChange = { viewModel.updateMasterGain(it.toInt()) },
                        valueRange = 0f..1200f,
                        steps = 11,
                        colors = SliderDefaults.colors(
                            thumbColor = PlatinumWhite,
                            activeTrackColor = CyanGlow,
                            inactiveTrackColor = SurfaceBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("master_gain_slider")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Normal (0 dB)", color = AshGrey, fontSize = 11.sp)
                        Text("+6 dB (150%)", color = AshGrey, fontSize = 11.sp)
                        Text("Overdrive +12 dB (200%)", color = CyanGlow, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Quick Presets Row
        item {
            Text("Presets & Chetak Profiles", color = PlatinumWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { preset ->
                    val isSelected = eqState.selectedPresetName == preset
                    FilterChip(
                        selected = isSelected,
                        onClick = { viewModel.applyPreset(preset) },
                        label = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (preset.contains("Chetak")) {
                                    Icon(
                                        Icons.Default.TwoWheeler,
                                        contentDescription = null,
                                        tint = if (isSelected) ObsidianBlack else EmeraldMint,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                                Text(
                                    text = preset,
                                    color = if (isSelected) ObsidianBlack else PlatinumWhite,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 12.sp
                                )
                            }
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = if (preset.contains("Chetak")) EmeraldMint else PlatinumWhite,
                            containerColor = SurfaceCard
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            borderColor = if (isSelected) PlatinumWhite else SurfaceBorder,
                            enabled = true,
                            selected = isSelected
                        ),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.testTag("preset_chip_$preset")
                    )
                }
            }
        }

        // 5-Band Graphic Equalizer
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(SurfaceCard)
                    .border(1.dp, SurfaceBorder, RoundedCornerShape(18.dp))
                    .padding(16.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("5-Band Graphic Equalizer", color = PlatinumWhite, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("Range: -15 to +15 dB", color = AshGrey, fontSize = 11.sp)
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    eqState.bandLevelsMb.forEachIndexed { index, levelMb ->
                        val label = bandLabels.getOrElse(index) { "Band $index" }
                        val dbVal = levelMb / 100f
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(label, color = PlatinumWhite, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                Text(
                                    text = String.format("%+.1f dB", dbVal),
                                    color = if (dbVal > 0) CyanGlow else AshGrey,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Slider(
                                value = levelMb.toFloat(),
                                onValueChange = { viewModel.updateBandLevel(index, it.toInt()) },
                                valueRange = -1500f..1500f,
                                colors = SliderDefaults.colors(
                                    thumbColor = PlatinumWhite,
                                    activeTrackColor = CyanGlow,
                                    inactiveTrackColor = SurfaceBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("eq_band_slider_$index")
                            )
                        }
                    }
                }
            }
        }

        // Bass Boost & 3D Spatial Virtualizer
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Bass Boost Box
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(SurfaceCard)
                        .border(1.dp, SurfaceBorder, RoundedCornerShape(16.dp))
                        .padding(14.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Bass Boost", color = PlatinumWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("${eqState.bassBoostStrength / 10}%", color = CyanGlow, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Slider(
                            value = eqState.bassBoostStrength.toFloat(),
                            onValueChange = { viewModel.updateBassBoost(it.toInt()) },
                            valueRange = 0f..1000f,
                            colors = SliderDefaults.colors(
                                thumbColor = PlatinumWhite,
                                activeTrackColor = CyanGlow,
                                inactiveTrackColor = SurfaceBorder
                            ),
                            modifier = Modifier.testTag("bass_boost_slider")
                        )
                    }
                }

                // 3D Spatial Width Box
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(SurfaceCard)
                        .border(1.dp, SurfaceBorder, RoundedCornerShape(16.dp))
                        .padding(14.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("3D Spatial", color = PlatinumWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("${eqState.virtualizerStrength / 10}%", color = EmeraldMint, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Slider(
                            value = eqState.virtualizerStrength.toFloat(),
                            onValueChange = { viewModel.updateVirtualizer(it.toInt()) },
                            valueRange = 0f..1000f,
                            colors = SliderDefaults.colors(
                                thumbColor = PlatinumWhite,
                                activeTrackColor = EmeraldMint,
                                inactiveTrackColor = SurfaceBorder
                            ),
                            modifier = Modifier.testTag("virtualizer_slider")
                        )
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(110.dp))
        }
    }
}
