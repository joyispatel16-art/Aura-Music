package com.example.data.repository

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import com.example.data.local.AuraDatabase
import com.example.data.local.TrackEntity
import com.example.data.model.Track
import com.example.data.model.TrackSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

class MusicRepository(private val context: Context) {

    private val db = AuraDatabase.getInstance(context)
    private val trackDao = db.trackDao()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    // Pre-curated high-fidelity ad-free audio catalog (featuring copyright-free & open audio streams)
    val curatedCatalog: List<Track> = listOf(
        Track(
            id = "aura_trk_01",
            title = "Midnight Rider",
            artist = "Aura Wave",
            album = "Chetak Electric Rides",
            durationMs = 214000L,
            audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3",
            artworkUrl = "https://images.unsplash.com/photo-1511671782779-c97d3d27a1d4?w=500&q=80",
            genre = "Chetak Ride",
            isFavorite = true
        ),
        Track(
            id = "aura_trk_02",
            title = "Neon Velocity",
            artist = "Cyber Pulse",
            album = "Urban Cruise Vol. 1",
            durationMs = 195000L,
            audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-2.mp3",
            artworkUrl = "https://images.unsplash.com/photo-1470225620780-dba8ba36b745?w=500&q=80",
            genre = "EDM",
            isFavorite = false
        ),
        Track(
            id = "aura_trk_03",
            title = "Smooth Throttle",
            artist = "Echo Horizon",
            album = "EV Soundscapes",
            durationMs = 240000L,
            audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-3.mp3",
            artworkUrl = "https://images.unsplash.com/photo-1514525253161-7a46d19cd819?w=500&q=80",
            genre = "Chetak Ride",
            isFavorite = true
        ),
        Track(
            id = "aura_trk_04",
            title = "Subway Mirage",
            artist = "Luna Silver",
            album = "Monochrome Dreams",
            durationMs = 188000L,
            audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-4.mp3",
            artworkUrl = "https://images.unsplash.com/photo-1493225457124-a3eb161ffa5f?w=500&q=80",
            genre = "Chill",
            isFavorite = false
        ),
        Track(
            id = "aura_trk_05",
            title = "Bass Overdrive",
            artist = "Sonic Boost",
            album = "Amplifier Essentials",
            durationMs = 230000L,
            audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-5.mp3",
            artworkUrl = "https://images.unsplash.com/photo-1465847899084-d164df4dedc6?w=500&q=80",
            genre = "Bass Boost",
            isFavorite = true
        ),
        Track(
            id = "aura_trk_06",
            title = "Golden Hour Highway",
            artist = "Aura Collective",
            album = "Open Roads",
            durationMs = 205000L,
            audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-6.mp3",
            artworkUrl = "https://images.unsplash.com/photo-1508700115892-45ecd05ae2ad?w=500&q=80",
            genre = "Chetak Ride",
            isFavorite = false
        ),
        Track(
            id = "aura_trk_07",
            title = "Acoustic Serenade",
            artist = "Miles Bennett",
            album = "Unplugged Sessions",
            durationMs = 222000L,
            audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-7.mp3",
            artworkUrl = "https://images.unsplash.com/photo-1445985543469-221e5744637f?w=500&q=80",
            genre = "Acoustic",
            isFavorite = false
        ),
        Track(
            id = "aura_trk_08",
            title = "Starlight Lo-Fi",
            artist = "Komorebi",
            album = "Night Owl Café",
            durationMs = 176000L,
            audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-8.mp3",
            artworkUrl = "https://images.unsplash.com/photo-1518609878373-06d740f60d8b?w=500&q=80",
            genre = "Lo-Fi",
            isFavorite = true
        )
    )

    fun getDownloadedTracksFlow(): Flow<List<Track>> {
        return trackDao.getDownloadedTracks().map { entities ->
            entities.map { it.toTrack() }
        }
    }

    fun getFavoritesFlow(): Flow<List<Track>> {
        return trackDao.getFavoriteTracks().map { entities ->
            entities.map { it.toTrack() }
        }
    }

    suspend fun toggleFavorite(track: Track) {
        withContext(Dispatchers.IO) {
            val existing = trackDao.getTrackById(track.id)
            if (existing != null) {
                trackDao.updateFavorite(track.id, !existing.isFavorite)
            } else {
                trackDao.insertOrUpdate(TrackEntity.fromTrack(track.copy(isFavorite = true)))
            }
        }
    }

    suspend fun downloadTrack(track: Track, onProgress: (Float) -> Unit): Result<File> = withContext(Dispatchers.IO) {
        try {
            val downloadDir = File(context.filesDir, "downloads").apply { if (!exists()) mkdirs() }
            val sanitizedName = track.id.replace(Regex("[^a-zA-Z0-9_]"), "_")
            val targetFile = File(downloadDir, "$sanitizedName.mp3")

            // If already downloaded, verify existence
            if (targetFile.exists() && targetFile.length() > 1024) {
                trackDao.insertOrUpdate(
                    TrackEntity.fromTrack(
                        track.copy(
                            isDownloaded = true,
                            localFilePath = targetFile.absolutePath,
                            source = TrackSource.DOWNLOADED
                        )
                    )
                )
                onProgress(1.0f)
                return@withContext Result.success(targetFile)
            }

            val request = Request.Builder().url(track.audioUrl).build()
            val response = httpClient.newCall(request).execute()

            if (!response.isSuccessful || response.body == null) {
                return@withContext Result.failure(Exception("Failed to download audio stream: HTTP ${response.code}"))
            }

            val body = response.body!!
            val contentLength = body.contentLength()
            var downloadedBytes = 0L

            FileOutputStream(targetFile).use { output ->
                body.byteStream().use { input ->
                    val buffer = ByteArray(8192)
                    var bytesRead: Int
                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        output.write(buffer, 0, bytesRead)
                        downloadedBytes += bytesRead
                        if (contentLength > 0) {
                            onProgress((downloadedBytes.toFloat() / contentLength).coerceIn(0f, 1f))
                        }
                    }
                }
            }

            trackDao.insertOrUpdate(
                TrackEntity.fromTrack(
                    track.copy(
                        isDownloaded = true,
                        localFilePath = targetFile.absolutePath,
                        source = TrackSource.DOWNLOADED
                    )
                )
            )

            onProgress(1.0f)
            Result.success(targetFile)
        } catch (e: Exception) {
            Log.e("MusicRepository", "Download failed for ${track.title}: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun deleteDownload(trackId: String) = withContext(Dispatchers.IO) {
        val entity = trackDao.getTrackById(trackId)
        if (entity != null) {
            entity.localFilePath?.let { path ->
                val file = File(path)
                if (file.exists()) file.delete()
            }
            trackDao.updateDownloadStatus(trackId, false, null)
        }
    }

    suspend fun scanLocalDeviceAudio(): List<Track> = withContext(Dispatchers.IO) {
        val localTracks = mutableListOf<Track>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA
        )

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

        try {
            val cursor = context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                sortOrder
            )

            cursor?.use {
                val idCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durationCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val dataCol = it.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)

                while (it.moveToNext()) {
                    val id = it.getLong(idCol)
                    val title = it.getString(titleCol) ?: "Unknown Track"
                    val artist = it.getString(artistCol) ?: "Unknown Artist"
                    val album = it.getString(albumCol) ?: "Device Audio"
                    val duration = it.getLong(durationCol)
                    val filePath = it.getString(dataCol)
                    val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)

                    localTracks.add(
                        Track(
                            id = "device_trk_$id",
                            title = title,
                            artist = if (artist == "<unknown>") "Local Artist" else artist,
                            album = album,
                            durationMs = if (duration > 0) duration else 180000L,
                            audioUrl = contentUri.toString(),
                            artworkUrl = "",
                            isDownloaded = true,
                            localFilePath = filePath,
                            source = TrackSource.LOCAL_DEVICE,
                            genre = "Device Audio"
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Log.w("MusicRepository", "Local scan exception (normal if permission not granted yet): ${e.message}")
        }

        localTracks
    }
}
