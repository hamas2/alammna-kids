package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val contentKey: String,
    val title: String,
    val url: String,
    val posterUrl: String,
    val type: String, // "SERIES" or "MOVIE"
    val addedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "watch_progress")
data class WatchProgressEntity(
    @PrimaryKey val episodeKey: String,
    val episodeUrl: String,
    val seriesUrl: String?,
    val title: String,
    val episodeTitle: String,
    val posterUrl: String,
    val type: String, // "SERIES", "MOVIE", "EPISODE"
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long = System.currentTimeMillis(),
)

object DownloadStatus {
    const val QUEUED = "QUEUED"
    const val DOWNLOADING = "DOWNLOADING"
    const val COMPLETED = "COMPLETED"
    const val FAILED = "FAILED"
}

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val contentKey: String,
    val contentUrl: String,
    val seriesUrl: String?,
    val title: String,
    val episodeTitle: String,
    val posterUrl: String,
    val remoteMp4Url: String,
    val localFilePath: String,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val status: String = DownloadStatus.QUEUED,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val progressPercent: Int
        get() = if (totalBytes > 0L) {
            ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
        } else if (status == DownloadStatus.COMPLETED) {
            100
        } else {
            0
        }
}
