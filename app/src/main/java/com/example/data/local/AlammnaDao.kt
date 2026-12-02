package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AlammnaDao {

    // Favorites
    @Query("SELECT * FROM favorites ORDER BY addedAt DESC")
    fun observeFavorites(): Flow<List<FavoriteEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE contentKey = :key)")
    fun observeIsFavorite(key: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(item: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE contentKey = :key")
    suspend fun deleteFavorite(key: String)

    // Watch Progress
    @Query("SELECT * FROM watch_progress ORDER BY updatedAt DESC LIMIT 30")
    fun observeWatchProgress(): Flow<List<WatchProgressEntity>>

    @Query("SELECT * FROM watch_progress WHERE episodeKey = :key LIMIT 1")
    suspend fun getProgressByEpisodeKey(key: String): WatchProgressEntity?

    @Query("SELECT * FROM watch_progress WHERE seriesUrl = :seriesUrl ORDER BY updatedAt DESC LIMIT 1")
    suspend fun getLatestProgressForSeries(seriesUrl: String): WatchProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(progress: WatchProgressEntity)

    @Query("DELETE FROM watch_progress WHERE episodeKey = :key")
    suspend fun deleteProgress(key: String)

    // Downloads
    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeDownloads(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE contentKey = :key LIMIT 1")
    fun observeDownloadByKey(key: String): Flow<DownloadEntity?>

    @Query("SELECT * FROM downloads WHERE contentKey = :key LIMIT 1")
    suspend fun getDownloadByKey(key: String): DownloadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDownload(download: DownloadEntity)

    @Query(
        "UPDATE downloads SET downloadedBytes = :downloaded, totalBytes = :total, status = :status WHERE contentKey = :key"
    )
    suspend fun updateDownloadProgress(
        key: String,
        downloaded: Long,
        total: Long,
        status: String,
    )

    @Query("DELETE FROM downloads WHERE contentKey = :key")
    suspend fun deleteDownload(key: String)
}
