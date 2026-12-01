package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.Track
import com.example.data.model.TrackSource

@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val audioUrl: String,
    val artworkUrl: String,
    val isDownloaded: Boolean,
    val localFilePath: String?,
    val source: String,
    val genre: String,
    val isFavorite: Boolean,
    val addedTimestamp: Long
) {
    fun toTrack(): Track {
        return Track(
            id = id,
            title = title,
            artist = artist,
            album = album,
            durationMs = durationMs,
            audioUrl = audioUrl,
            artworkUrl = artworkUrl,
            isDownloaded = isDownloaded,
            localFilePath = localFilePath,
            source = try { TrackSource.valueOf(source) } catch (_: Exception) { TrackSource.STREAM },
            genre = genre,
            isFavorite = isFavorite,
            addedTimestamp = addedTimestamp
        )
    }

    companion object {
        fun fromTrack(track: Track): TrackEntity {
            return TrackEntity(
                id = track.id,
                title = track.title,
                artist = track.artist,
                album = track.album,
                durationMs = track.durationMs,
                audioUrl = track.audioUrl,
                artworkUrl = track.artworkUrl,
                isDownloaded = track.isDownloaded,
                localFilePath = track.localFilePath,
                source = track.source.name,
                genre = track.genre,
                isFavorite = track.isFavorite,
                addedTimestamp = track.addedTimestamp
            )
        }
    }
}
