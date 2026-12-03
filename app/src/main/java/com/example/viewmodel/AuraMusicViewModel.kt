package com.example.viewmodel

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Build
import android.os.IBinder
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.EqualizerState
import com.example.data.model.PlaybackMode
import com.example.data.model.Track
import com.example.data.model.TrackSource
import com.example.data.repository.MusicRepository
import com.example.service.MusicPlaybackService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AuraNavTab {
    DISCOVER,
    YOUTUBE,
    OFFLINE,
    AMPLIFIER,
    CHETAK_RIDE
}

class AuraMusicViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = MusicRepository(application)
    private var playbackService: MusicPlaybackService? = null
    private var isBound = false

    // Navigation & Player UI State
    val currentTab = MutableStateFlow(AuraNavTab.DISCOVER)
    val isNowPlayingSheetExpanded = MutableStateFlow(false)

    // Playback State (mirrored from service)
    val currentTrack = MutableStateFlow<Track?>(null)
    val isPlaying = MutableStateFlow(false)
    val currentPosition = MutableStateFlow(0L)
    val duration = MutableStateFlow(0L)
    val isBuffering = MutableStateFlow(false)
    val playbackMode = MutableStateFlow(PlaybackMode.REPEAT_ALL)

    // Search & Filter State
    val searchQuery = MutableStateFlow("")
    val selectedGenre = MutableStateFlow("All")

    // Equalizer & Sound Amplifier State
    val equalizerState = MutableStateFlow(
        EqualizerState(
            isEnabled = true,
            masterGainMb = 400,
            bassBoostStrength = 500,
            virtualizerStrength = 250,
            bandLevelsMb = listOf(300, 150, 0, 250, 450),
            selectedPresetName = "Aura Clean"
        )
    )

    // Chetak Helmet Ride Mode state
    val isHelmetBoostEnabled = MutableStateFlow(false)
    val isChetakConnected = MutableStateFlow(true) // Bluetooth AVRCP active

    // Download state
    val downloadProgressMap = MutableStateFlow<Map<String, Float>>(emptyMap())
    val downloadedTracks: StateFlow<List<Track>> = repository.getDownloadedTracksFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val localDeviceTracks = MutableStateFlow<List<Track>>(emptyList())
    val offlineSubTab = MutableStateFlow(0) // 0: Downloaded, 1: Device Audio

    // Curated catalog
    val catalogTracks = MutableStateFlow(repository.curatedCatalog)

    // Filtered stream tracks based on search & genre
    val filteredCatalogTracks: StateFlow<List<Track>> = combine(
        catalogTracks,
        searchQuery,
        selectedGenre
    ) { tracks, query, genre ->
        tracks.filter { track ->
            val matchesGenre = (genre == "All" || track.genre.equals(genre, ignoreCase = true))
            val matchesQuery = query.isBlank() ||
                    track.title.contains(query, ignoreCase = true) ||
                    track.artist.contains(query, ignoreCase = true) ||
                    track.album.contains(query, ignoreCase = true)
            matchesGenre && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), repository.curatedCatalog)

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val musicBinder = binder as MusicPlaybackService.MusicBinder
            playbackService = musicBinder.getService().also { service ->
                viewModelScope.launch {
                    service.currentTrack.collect { currentTrack.value = it }
                }
                viewModelScope.launch {
                    service.isPlaying.collect { isPlaying.value = it }
                }
                viewModelScope.launch {
                    service.currentPosition.collect { currentPosition.value = it }
                }
                viewModelScope.launch {
                    service.duration.collect { duration.value = it }
                }
                viewModelScope.launch {
                    service.isBuffering.collect { isBuffering.value = it }
                }
                // Apply current EQ
                service.updateEqualizer(equalizerState.value)

                // Wire notification & Chetak handlebar actions to trigger current active player (YouTube or local)
                service.externalMediaActionListener = object : MusicPlaybackService.ExternalMediaActionListener {
                    override fun onPlay() {
                        playPlayback()
                    }
                    override fun onPause() {
                        pausePlayback()
                    }
                    override fun onNext() {
                        skipNext()
                    }
                    override fun onPrevious() {
                        skipPrevious()
                    }
                }
            }
            isBound = true
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            playbackService = null
            isBound = false
        }
    }

    init {
        bindPlaybackService()
        scanDeviceMusic()
    }

    private fun bindPlaybackService() {
        val intent = Intent(getApplication(), MusicPlaybackService::class.java)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                getApplication<Application>().startForegroundService(intent)
            } else {
                getApplication<Application>().startService(intent)
            }
        } catch (_: Exception) {}
        getApplication<Application>().bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
    }

    private var youTubeWebView: android.webkit.WebView? = null
    val isPlayingFromYouTube = MutableStateFlow(false)
    val hasOpenedYouTube = MutableStateFlow(false)

    fun registerYouTubeWebView(webView: android.webkit.WebView) {
        youTubeWebView = webView
    }

    fun resetYouTubeWebView() {
        val old = youTubeWebView
        youTubeWebView = null
        try {
            (old?.parent as? android.view.ViewGroup)?.removeView(old)
            old?.destroy()
        } catch (_: Exception) {}
    }

    fun getOrCreateYouTubeWebView(context: Context): android.webkit.WebView {
        return youTubeWebView ?: android.webkit.WebView(context.applicationContext).apply {
            layoutParams = android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT
            )
            runCatching {
                val cookieManager = android.webkit.CookieManager.getInstance()
                cookieManager.setAcceptCookie(true)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    cookieManager.setAcceptThirdPartyCookies(this, true)
                }
            }
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                mediaPlaybackRequiresUserGesture = false
                userAgentString = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.6613.127 Mobile Safari/537.36"
                mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
                useWideViewPort = true
                loadWithOverviewMode = true
                allowFileAccess = true
            }
            addJavascriptInterface(
                com.example.ui.components.YouTubeBridge { title, artist, isPlaying ->
                    onYouTubeTrackChanged(title, artist, isPlaying)
                },
                "AuraBridge"
            )
            loadUrl("https://music.youtube.com")
            youTubeWebView = this
        }
    }

    fun onYouTubeTrackChanged(title: String, artist: String, isPlaying: Boolean) {
        if (title.isBlank()) return
        val resolvedArtist = if (artist.isBlank()) "YouTube Music" else artist
        val existing = currentTrack.value
        val unchanged = isPlayingFromYouTube.value &&
            existing?.title == title &&
            existing.artist == resolvedArtist &&
            this.isPlaying.value == isPlaying
        if (unchanged) return

        val ytTrack = Track(
            id = "yt_" + title.hashCode().toString(),
            title = title,
            artist = resolvedArtist,
            album = "YouTube Stream",
            durationMs = 240000L,
            audioUrl = "https://music.youtube.com",
            artworkUrl = "",
            source = TrackSource.STREAM,
            genre = "YouTube"
        )
        currentTrack.value = ytTrack
        this.isPlaying.value = isPlaying
        isPlayingFromYouTube.value = true
        playbackService?.updateMediaMetadataFromExternal(ytTrack, isPlaying)
    }

    private fun pauseYouTubeIfActive() {
        youTubeWebView?.post {
            youTubeWebView?.evaluateJavascript(
                "(function(){ var v = document.querySelector('video'); if (v && !v.paused) { window.__auraUserPaused = true; v.pause(); } })()",
                null
            )
        }
    }

    fun playTrack(track: Track, tracksQueue: List<Track>? = null) {
        if (isPlayingFromYouTube.value) {
            pauseYouTubeIfActive()
        }
        isPlayingFromYouTube.value = false
        val queue = tracksQueue ?: repository.curatedCatalog
        val index = queue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        playbackService?.setPlaylist(queue, index, autoPlay = true)
    }

    fun refreshNotification() {
        playbackService?.refreshNotification()
    }

    fun playPlayback() {
        if (currentTrack.value == null && !isPlayingFromYouTube.value) {
            val defaultTrack = repository.curatedCatalog.firstOrNull()
            if (defaultTrack != null) {
                playTrack(defaultTrack)
                return
            }
        }
        if (isPlayingFromYouTube.value && youTubeWebView != null) {
            youTubeWebView?.post {
                youTubeWebView?.evaluateJavascript(
                    """
                    (function(){ 
                        var v = document.querySelector('video'); 
                        if (v) { 
                            window.__auraUserPaused = false;
                            v.play(); 
                        } else { 
                            var btn = document.querySelector('[aria-label="Play"]') || 
                                      document.querySelector('.play-pause-button') || 
                                      document.querySelector('.ytp-play-button'); 
                            if (btn) btn.click(); 
                        } 
                    })()
                    """.trimIndent(),
                    null
                )
            }
            this.isPlaying.value = true
            currentTrack.value?.let { track ->
                playbackService?.updateMediaMetadataFromExternal(track, true)
            }
        } else {
            playbackService?.resume()
        }
    }

    fun pausePlayback() {
        if (isPlayingFromYouTube.value && youTubeWebView != null) {
            youTubeWebView?.post {
                youTubeWebView?.evaluateJavascript(
                    """
                    (function(){ 
                        var v = document.querySelector('video'); 
                        if (v) { 
                            window.__auraUserPaused = true;
                            v.pause(); 
                        } else { 
                            var btn = document.querySelector('[aria-label="Pause"]') || 
                                      document.querySelector('.play-pause-button') || 
                                      document.querySelector('.ytp-play-button'); 
                            if (btn) btn.click(); 
                        } 
                    })()
                    """.trimIndent(),
                    null
                )
            }
            this.isPlaying.value = false
            currentTrack.value?.let { track ->
                playbackService?.updateMediaMetadataFromExternal(track, false)
            }
        } else {
            playbackService?.pause()
        }
    }

    fun togglePlayPause() {
        if (this.isPlaying.value) {
            pausePlayback()
        } else {
            playPlayback()
        }
    }

    fun skipNext() {
        if (isPlayingFromYouTube.value && youTubeWebView != null) {
            youTubeWebView?.post {
                youTubeWebView?.evaluateJavascript(
                    """
                    (function(){ 
                        window.__auraUserPaused = false;
                        var nextBtn = document.querySelector('.next-button') || 
                                      document.querySelector('[aria-label="Next song"]') || 
                                      document.querySelector('.ytmusic-player-bar .next-button') ||
                                      document.querySelector('.ytp-next-button'); 
                        if (nextBtn) {
                            nextBtn.click();
                        } else {
                            var v = document.querySelector('video');
                            if (v && !isNaN(v.duration)) {
                                v.currentTime = v.duration - 0.5;
                            }
                        }
                    })()
                    """.trimIndent(),
                    null
                )
            }
        } else {
            playbackService?.skipNext()
        }
    }

    fun skipPrevious() {
        if (isPlayingFromYouTube.value && youTubeWebView != null) {
            youTubeWebView?.post {
                youTubeWebView?.evaluateJavascript(
                    """
                    (function(){ 
                        window.__auraUserPaused = false;
                        var prevBtn = document.querySelector('.previous-button') || 
                                      document.querySelector('[aria-label="Previous song"]') || 
                                      document.querySelector('.ytmusic-player-bar .previous-button') ||
                                      document.querySelector('.ytp-prev-button'); 
                        if (prevBtn) {
                            prevBtn.click();
                        } else {
                            var v = document.querySelector('video');
                            if (v) v.currentTime = 0;
                        }
                    })()
                    """.trimIndent(),
                    null
                )
            }
        } else {
            playbackService?.skipPrevious()
        }
    }

    fun seekTo(positionMs: Long) {
        playbackService?.seekTo(positionMs)
    }

    fun togglePlaybackMode() {
        val nextMode = when (playbackMode.value) {
            PlaybackMode.REPEAT_ALL -> PlaybackMode.REPEAT_ONE
            PlaybackMode.REPEAT_ONE -> PlaybackMode.SHUFFLE
            PlaybackMode.SHUFFLE -> PlaybackMode.REPEAT_ALL
        }
        playbackMode.value = nextMode
        playbackService?.setPlaybackMode(nextMode)
    }

    fun toggleFavorite(track: Track) {
        viewModelScope.launch {
            repository.toggleFavorite(track)
        }
    }

    fun downloadTrack(track: Track) {
        viewModelScope.launch {
            downloadProgressMap.value = downloadProgressMap.value + (track.id to 0.05f)
            val result = repository.downloadTrack(track) { progress ->
                downloadProgressMap.value = downloadProgressMap.value + (track.id to progress)
            }
            if (result.isSuccess) {
                downloadProgressMap.value = downloadProgressMap.value - track.id
            } else {
                downloadProgressMap.value = downloadProgressMap.value - track.id
            }
        }
    }

    fun deleteDownloadedTrack(trackId: String) {
        viewModelScope.launch {
            repository.deleteDownload(trackId)
        }
    }

    fun scanDeviceMusic() {
        viewModelScope.launch {
            val tracks = repository.scanLocalDeviceAudio()
            localDeviceTracks.value = tracks
        }
    }

    fun applyPreset(presetName: String) {
        val newBands = when (presetName) {
            "Chetak Helmet Ride" -> listOf(700, 300, 200, 500, 800)
            "Bass Maximizer" -> listOf(900, 700, 200, 100, 300)
            "Vocal Clarity" -> listOf(-100, 100, 600, 700, 300)
            "Electronic Punch" -> listOf(600, 400, -100, 300, 700)
            "Rock Drive" -> listOf(500, 200, -100, 400, 600)
            else -> listOf(200, 100, 0, 200, 400) // Aura Clean
        }

        val newGain = when (presetName) {
            "Chetak Helmet Ride" -> 800 // +8dB amplifier boost for wind noise
            "Bass Maximizer" -> 600
            else -> 400
        }

        val newBass = when (presetName) {
            "Chetak Helmet Ride" -> 800
            "Bass Maximizer" -> 950
            else -> 400
        }

        val updated = equalizerState.value.copy(
            selectedPresetName = presetName,
            masterGainMb = newGain,
            bassBoostStrength = newBass,
            bandLevelsMb = newBands
        )
        equalizerState.value = updated
        playbackService?.updateEqualizer(updated)
    }

    fun updateMasterGain(gainMb: Int) {
        val updated = equalizerState.value.copy(masterGainMb = gainMb)
        equalizerState.value = updated
        playbackService?.updateEqualizer(updated)
    }

    fun updateBandLevel(bandIndex: Int, levelMb: Int) {
        val levels = equalizerState.value.bandLevelsMb.toMutableList()
        if (bandIndex in levels.indices) {
            levels[bandIndex] = levelMb
            val updated = equalizerState.value.copy(
                bandLevelsMb = levels,
                selectedPresetName = "Custom"
            )
            equalizerState.value = updated
            playbackService?.updateEqualizer(updated)
        }
    }

    fun updateBassBoost(strength: Int) {
        val updated = equalizerState.value.copy(bassBoostStrength = strength)
        equalizerState.value = updated
        playbackService?.updateEqualizer(updated)
    }

    fun updateVirtualizer(strength: Int) {
        val updated = equalizerState.value.copy(virtualizerStrength = strength)
        equalizerState.value = updated
        playbackService?.updateEqualizer(updated)
    }

    fun toggleHelmetBoost() {
        val enable = !isHelmetBoostEnabled.value
        isHelmetBoostEnabled.value = enable
        if (enable) {
            applyPreset("Chetak Helmet Ride")
        } else {
            applyPreset("Aura Clean")
        }
    }

    override fun onCleared() {
        resetYouTubeWebView()
        if (isBound) {
            getApplication<Application>().unbindService(serviceConnection)
            isBound = false
        }
        super.onCleared()
    }
}
