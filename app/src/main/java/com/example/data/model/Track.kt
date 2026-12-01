package com.example.data.model

data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "Single",
    val durationMs: Long = 180000L,
    val audioUrl: String,
    val artworkUrl: String,
    val isDownloaded: Boolean = false,
    val localFilePath: String? = null,
    val source: TrackSource = TrackSource.STREAM,
    val genre: String = "Pop",
    val isFavorite: Boolean = false,
    val addedTimestamp: Long = System.currentTimeMillis()
)

enum class TrackSource {
    STREAM,
    DOWNLOADED,
    LOCAL_DEVICE
}

data class EqualizerState(
    val isEnabled: Boolean = true,
    val masterGainMb: Int = 300, // Loudness amplifier gain in millibels (0 to 1200mB, i.e., up to +12dB boost)
    val bassBoostStrength: Int = 400, // 0 to 1000
    val virtualizerStrength: Int = 200, // 0 to 1000
    val bandLevelsMb: List<Int> = listOf(200, 100, 0, 200, 400), // 5 bands [-1500, +1500] mB
    val selectedPresetName: String = "Aura Clean"
)

enum class PlaybackMode {
    REPEAT_ALL,
    REPEAT_ONE,
    SHUFFLE
}
