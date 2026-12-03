package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.MediaPlayer
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.util.Log
import com.example.MainActivity
import com.example.audio.SoundAmplifierController
import com.example.data.model.EqualizerState
import com.example.data.model.PlaybackMode
import com.example.data.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

class MusicPlaybackService : Service(), AudioManager.OnAudioFocusChangeListener {

    private val binder = MusicBinder()
    private val serviceScope = CoroutineScope(Dispatchers.Main + Job())

    private var mediaPlayer: MediaPlayer? = null
    private var mediaSession: MediaSession? = null
    private val amplifierController = SoundAmplifierController()

    private val _currentTrack = MutableStateFlow<Track?>(null)
    val currentTrack: StateFlow<Track?> = _currentTrack.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentPosition = MutableStateFlow(0L)
    val currentPosition: StateFlow<Long> = _currentPosition.asStateFlow()

    private val _duration = MutableStateFlow(0L)
    val duration: StateFlow<Long> = _duration.asStateFlow()

    private val _isBuffering = MutableStateFlow(false)
    val isBuffering: StateFlow<Boolean> = _isBuffering.asStateFlow()

    private var playlist: List<Track> = emptyList()
    private var currentIndex: Int = -1
    private var playbackMode: PlaybackMode = PlaybackMode.REPEAT_ALL

    private var progressJob: Job? = null
    private var audioManager: AudioManager? = null
    private var wakeLock: android.os.PowerManager.WakeLock? = null
    private var silentAudioTrack: android.media.AudioTrack? = null
    private var silentAudioJob: Job? = null

    companion object {
        const val CHANNEL_ID = "aura_music_playback_channel"
        const val NOTIFICATION_ID = 1001

        const val ACTION_PLAY = "com.example.auramusic.ACTION_PLAY"
        const val ACTION_PAUSE = "com.example.auramusic.ACTION_PAUSE"
        const val ACTION_TOGGLE = "com.example.auramusic.ACTION_TOGGLE"
        const val ACTION_NEXT = "com.example.auramusic.ACTION_NEXT"
        const val ACTION_PREV = "com.example.auramusic.ACTION_PREV"
        const val ACTION_STOP = "com.example.auramusic.ACTION_STOP"
    }

    inner class MusicBinder : Binder() {
        fun getService(): MusicPlaybackService = this@MusicPlaybackService
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val pm = getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
        wakeLock = pm?.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "AuraMusic:PlaybackWakeLock")

        createNotificationChannel()
        setupMediaSession()
        startProgressTracking()

        val initialTrack = Track(
            id = "aura_service_ready",
            title = "Aura Music Ready",
            artist = "YouTube & Chetak EV Connected",
            album = "Tap to Play",
            audioUrl = "",
            artworkUrl = ""
        )
        _currentTrack.value = initialTrack
        startForegroundWithNotification(initialTrack, false)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Aura Music Playback",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Foreground playback controls and Chetak EV Bluetooth display"
                setShowBadge(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    interface ExternalMediaActionListener {
        fun onPlay()
        fun onPause()
        fun onNext()
        fun onPrevious()
    }

    var externalMediaActionListener: ExternalMediaActionListener? = null

    fun refreshNotification() {
        val track = _currentTrack.value ?: Track(
            id = "aura_service_ready",
            title = "Aura Music Ready",
            artist = "YouTube & Chetak EV Connected",
            album = "Tap to Play",
            audioUrl = "",
            artworkUrl = ""
        )
        startForegroundWithNotification(track, _isPlaying.value)
    }

    fun startForegroundWithNotification(track: Track, isPlaying: Boolean) {
        val notification = buildNotification(track, isPlaying)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            Log.e("MusicPlaybackService", "startForeground error: ${e.message}")
        }
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, notification)
    }

    private fun startSilentAudioKeeper() {
        if (silentAudioTrack != null) return
        try {
            val sampleRate = 8000
            val minBuf = android.media.AudioTrack.getMinBufferSize(
                sampleRate,
                android.media.AudioFormat.CHANNEL_OUT_MONO,
                android.media.AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(1024)
            val buffer = ShortArray(minBuf) // all zeros = silence

            silentAudioTrack = android.media.AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    android.media.AudioFormat.Builder()
                        .setEncoding(android.media.AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(android.media.AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(android.media.AudioTrack.MODE_STREAM)
                .build()

            silentAudioTrack?.play()
            silentAudioJob?.cancel()
            silentAudioJob = serviceScope.launch(Dispatchers.IO) {
                while (isActive && silentAudioTrack != null) {
                    silentAudioTrack?.write(buffer, 0, buffer.size)
                    delay(300)
                }
            }
        } catch (e: Exception) {
            Log.w("MusicPlaybackService", "Silent audio keeper init: ${e.message}")
        }
    }

    private fun stopSilentAudioKeeper() {
        silentAudioJob?.cancel()
        silentAudioJob = null
        try {
            silentAudioTrack?.stop()
            silentAudioTrack?.release()
        } catch (_: Exception) {}
        silentAudioTrack = null
    }

    private fun acquireWakeLock() {
        try {
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire(8 * 60 * 60 * 1000L) // 8 hours max
            }
        } catch (_: Exception) {}
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Exception) {}
    }

    private fun setupMediaSession() {
        mediaSession = MediaSession(this, "AuraMusicSession").apply {
            setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS or MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS)

            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    if (externalMediaActionListener != null) externalMediaActionListener?.onPlay()
                    else resume()
                }

                override fun onPause() {
                    if (externalMediaActionListener != null) externalMediaActionListener?.onPause()
                    else pause()
                }

                override fun onSkipToNext() {
                    if (externalMediaActionListener != null) externalMediaActionListener?.onNext()
                    else skipNext()
                }

                override fun onSkipToPrevious() {
                    if (externalMediaActionListener != null) externalMediaActionListener?.onPrevious()
                    else skipPrevious()
                }

                override fun onSeekTo(pos: Long) {
                    seekTo(pos)
                }

                override fun onStop() {
                    if (externalMediaActionListener != null) externalMediaActionListener?.onPause()
                    else pause()
                    stopForeground(STOP_FOREGROUND_DETACH)
                }
            })

            isActive = true
        }
    }

    fun setPlaylist(tracks: List<Track>, startIndex: Int, autoPlay: Boolean = true) {
        playlist = tracks
        currentIndex = startIndex.coerceIn(0, (tracks.size - 1).coerceAtLeast(0))
        if (autoPlay && playlist.isNotEmpty()) {
            playTrack(playlist[currentIndex])
        }
    }

    fun playTrack(track: Track) {
        stopSilentAudioKeeper()
        _currentTrack.value = track
        _isBuffering.value = true
        requestAudioFocus()
        acquireWakeLock()

        try {
            mediaPlayer?.release()
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )

                if (track.isDownloaded && track.localFilePath != null && File(track.localFilePath).exists()) {
                    setDataSource(track.localFilePath)
                } else if (track.audioUrl.startsWith("content://") || track.audioUrl.startsWith("file://")) {
                    setDataSource(this@MusicPlaybackService, Uri.parse(track.audioUrl))
                } else {
                    setDataSource(track.audioUrl)
                }

                setOnPreparedListener { mp ->
                    _isBuffering.value = false
                    _duration.value = mp.duration.toLong().coerceAtLeast(track.durationMs)
                    mp.start()
                    _isPlaying.value = true

                    // Attach amplifier & equalizer to active audio session
                    amplifierController.attachToSession(mp.audioSessionId, currentEqualizerState)

                    updateMediaSessionState(PlaybackState.STATE_PLAYING, mp.currentPosition.toLong())
                    updateMediaSessionMetadata(track)
                    startForegroundWithNotification(track, true)
                }

                setOnCompletionListener {
                    handleTrackCompletion()
                }

                setOnErrorListener { _, what, extra ->
                    Log.e("MusicPlaybackService", "MediaPlayer error: what=$what extra=$extra")
                    _isBuffering.value = false
                    _isPlaying.value = false
                    updateMediaSessionState(PlaybackState.STATE_PAUSED, 0L)
                    true
                }

                prepareAsync()
            }
        } catch (e: Exception) {
            Log.e("MusicPlaybackService", "Error initiating playback: ${e.message}")
            _isBuffering.value = false
        }
    }

    private fun handleTrackCompletion() {
        when (playbackMode) {
            PlaybackMode.REPEAT_ONE -> {
                seekTo(0)
                resume()
            }
            PlaybackMode.REPEAT_ALL -> {
                skipNext()
            }
            PlaybackMode.SHUFFLE -> {
                if (playlist.isNotEmpty()) {
                    val next = (0 until playlist.size).random()
                    currentIndex = next
                    playTrack(playlist[currentIndex])
                }
            }
        }
    }

    fun resume() {
        mediaPlayer?.let { mp ->
            if (!mp.isPlaying) {
                requestAudioFocus()
                acquireWakeLock()
                mp.start()
                _isPlaying.value = true
                updateMediaSessionState(PlaybackState.STATE_PLAYING, mp.currentPosition.toLong())
                _currentTrack.value?.let {
                    startForegroundWithNotification(it, true)
                }
            }
        } ?: run {
            _currentTrack.value?.let { playTrack(it) }
        }
    }

    fun pause() {
        mediaPlayer?.let { mp ->
            if (mp.isPlaying) {
                mp.pause()
                _isPlaying.value = false
                releaseWakeLock()
                updateMediaSessionState(PlaybackState.STATE_PAUSED, mp.currentPosition.toLong())
                _currentTrack.value?.let {
                    startForegroundWithNotification(it, false)
                }
            }
        }
    }

    fun togglePlayPause() {
        if (_isPlaying.value) {
            pause()
        } else {
            resume()
        }
    }

    fun skipNext() {
        if (playlist.isEmpty()) return
        currentIndex = (currentIndex + 1) % playlist.size
        playTrack(playlist[currentIndex])
    }

    fun updateMediaMetadataFromExternal(track: Track, isPlaying: Boolean) {
        _currentTrack.value = track
        _isPlaying.value = isPlaying
        if (isPlaying) {
            requestAudioFocus()
            acquireWakeLock()
            startSilentAudioKeeper()
        } else {
            stopSilentAudioKeeper()
            releaseWakeLock()
        }
        val state = if (isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
        updateMediaSessionState(state, _currentPosition.value)
        updateMediaSessionMetadata(track)
        startForegroundWithNotification(track, isPlaying)
    }

    fun skipPrevious() {
        if (playlist.isEmpty()) return
        val currentPos = mediaPlayer?.currentPosition ?: 0
        if (currentPos > 3000) {
            seekTo(0)
            return
        }
        currentIndex = if (currentIndex - 1 < 0) playlist.size - 1 else currentIndex - 1
        playTrack(playlist[currentIndex])
    }

    fun seekTo(positionMs: Long) {
        mediaPlayer?.let { mp ->
            mp.seekTo(positionMs.toInt())
            _currentPosition.value = positionMs
            val state = if (mp.isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
            updateMediaSessionState(state, positionMs)
        }
    }

    fun setPlaybackMode(mode: PlaybackMode) {
        playbackMode = mode
    }

    private var currentEqualizerState: EqualizerState = EqualizerState()

    fun updateEqualizer(state: EqualizerState) {
        currentEqualizerState = state
        amplifierController.applyState(state)
    }

    private fun updateMediaSessionState(state: Int, positionMs: Long) {
        val actions = PlaybackState.ACTION_PLAY or
                PlaybackState.ACTION_PAUSE or
                PlaybackState.ACTION_PLAY_PAUSE or
                PlaybackState.ACTION_SKIP_TO_NEXT or
                PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                PlaybackState.ACTION_SEEK_TO or
                PlaybackState.ACTION_STOP

        val playbackState = PlaybackState.Builder()
            .setActions(actions)
            .setState(state, positionMs, 1.0f)
            .build()

        mediaSession?.setPlaybackState(playbackState)
    }

    private fun updateMediaSessionMetadata(track: Track) {
        val placeholderBitmap = generateArtworkBitmap(track.title)

        val metadata = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, track.title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, track.artist)
            .putString(MediaMetadata.METADATA_KEY_ALBUM, track.album)
            .putLong(MediaMetadata.METADATA_KEY_DURATION, track.durationMs)
            .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, placeholderBitmap)
            .putBitmap(MediaMetadata.METADATA_KEY_ART, placeholderBitmap)
            .build()

        // Sync metadata with Android system & Bajaj Chetak EV Bluetooth cluster
        mediaSession?.setMetadata(metadata)
    }

    private fun buildNotification(track: Track, isPlaying: Boolean): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            this, 0, openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevIntent = Intent(this, MusicPlaybackService::class.java).apply { action = ACTION_PREV }
        val prevPending = PendingIntent.getService(
            this, 1, prevIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val playPauseAction = if (isPlaying) ACTION_PAUSE else ACTION_PLAY
        val playPauseIntent = Intent(this, MusicPlaybackService::class.java).apply { action = playPauseAction }
        val playPausePending = PendingIntent.getService(
            this, 2, playPauseIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val nextIntent = Intent(this, MusicPlaybackService::class.java).apply { action = ACTION_NEXT }
        val nextPending = PendingIntent.getService(
            this, 3, nextIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, MusicPlaybackService::class.java).apply { action = ACTION_STOP }
        val stopPending = PendingIntent.getService(
            this, 4, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val playPauseIcon = if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play

        val builder = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle(track.title)
            .setContentText("${track.artist} • ${track.album}")
            .setSubText("Aura Music • Chetak Connected")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setLargeIcon(generateArtworkBitmap(track.title))
            .setContentIntent(openAppPendingIntent)
            .setOngoing(isPlaying)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .addAction(Notification.Action.Builder(android.R.drawable.ic_media_previous, "Previous", prevPending).build())
            .addAction(Notification.Action.Builder(playPauseIcon, if (isPlaying) "Pause" else "Play", playPausePending).build())
            .addAction(Notification.Action.Builder(android.R.drawable.ic_media_next, "Next", nextPending).build())
            .addAction(Notification.Action.Builder(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPending).build())
            .setStyle(
                Notification.MediaStyle()
                    .setMediaSession(mediaSession?.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )

        return builder.build()
    }

    private fun generateArtworkBitmap(title: String): Bitmap {
        val bitmap = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val bgPaint = Paint().apply { color = Color.parseColor("#14151F") }
        canvas.drawRect(0f, 0f, 128f, 128f, bgPaint)

        val textPaint = Paint().apply {
            color = Color.parseColor("#38BDF8")
            textSize = 54f
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }
        val letter = title.firstOrNull()?.uppercase() ?: "A"
        canvas.drawText(letter, 64f, 80f, textPaint)
        return bitmap
    }

    private fun startProgressTracking() {
        progressJob?.cancel()
        progressJob = serviceScope.launch {
            while (isActive) {
                mediaPlayer?.let { mp ->
                    if (mp.isPlaying) {
                        _currentPosition.value = mp.currentPosition.toLong()
                        if (_duration.value == 0L && mp.duration > 0) {
                            _duration.value = mp.duration.toLong()
                        }
                    }
                }
                delay(500)
            }
        }
    }

    private fun requestAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val focusRequest = android.media.AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setOnAudioFocusChangeListener(this)
                .build()
            audioManager?.requestAudioFocus(focusRequest)
        } else {
            @Suppress("DEPRECATION")
            audioManager?.requestAudioFocus(this, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
        }
    }

    override fun onAudioFocusChange(focusChange: Int) {
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                if (externalMediaActionListener != null) externalMediaActionListener?.onPause()
                else pause()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                if (externalMediaActionListener != null) externalMediaActionListener?.onPause()
                else pause()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> mediaPlayer?.setVolume(0.2f, 0.2f)
            AudioManager.AUDIOFOCUS_GAIN -> {
                mediaPlayer?.setVolume(1.0f, 1.0f)
                if (externalMediaActionListener != null) externalMediaActionListener?.onPlay()
                else resume()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY -> {
                if (externalMediaActionListener != null) externalMediaActionListener?.onPlay()
                else resume()
            }
            ACTION_PAUSE -> {
                if (externalMediaActionListener != null) externalMediaActionListener?.onPause()
                else pause()
            }
            ACTION_TOGGLE -> {
                if (externalMediaActionListener != null) {
                    if (_isPlaying.value) externalMediaActionListener?.onPause()
                    else externalMediaActionListener?.onPlay()
                } else {
                    togglePlayPause()
                }
            }
            ACTION_NEXT -> {
                if (externalMediaActionListener != null) externalMediaActionListener?.onNext()
                else skipNext()
            }
            ACTION_PREV -> {
                if (externalMediaActionListener != null) externalMediaActionListener?.onPrevious()
                else skipPrevious()
            }
            ACTION_STOP -> {
                if (externalMediaActionListener != null) externalMediaActionListener?.onPause()
                else pause()
                stopForeground(STOP_FOREGROUND_DETACH)
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        progressJob?.cancel()
        stopSilentAudioKeeper()
        releaseWakeLock()
        amplifierController.release()
        mediaPlayer?.release()
        mediaPlayer = null
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }
}
