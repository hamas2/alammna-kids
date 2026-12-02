package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import com.example.data.parser.ArabicToonsParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

class WatchResumeManager(context: Context) {
    private val appContext = context.applicationContext
    private val dao = AlammnaDatabase.getInstance(appContext).alammnaDao()
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences("alammna_watch_resume", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun observeHistory(): Flow<List<WatchProgressEntity>> = dao.observeWatchProgress()

    fun getSavedPositionSync(episodeUrl: String): Long {
        val key = ArabicToonsParser.canonicalKey(episodeUrl)
        return prefs.getLong("pos_$key", 0L)
    }

    fun saveProgress(
        episodeUrl: String,
        seriesUrl: String?,
        title: String,
        episodeTitle: String,
        posterUrl: String,
        type: String,
        positionMs: Long,
        durationMs: Long,
    ) {
        if (positionMs < 2_000L) return
        val key = ArabicToonsParser.canonicalKey(episodeUrl)
        // If near the very end (>95%), reset saved resume position to 0 so replay starts fresh
        val effectivePosition = if (durationMs > 0L && positionMs > (durationMs * 0.96).toLong()) {
            0L
        } else {
            positionMs
        }
        prefs.edit().putLong("pos_$key", effectivePosition).apply()

        scope.launch {
            dao.upsertProgress(
                WatchProgressEntity(
                    episodeKey = key,
                    episodeUrl = episodeUrl,
                    seriesUrl = seriesUrl,
                    title = title,
                    episodeTitle = episodeTitle,
                    posterUrl = posterUrl,
                    type = type,
                    positionMs = effectivePosition,
                    durationMs = durationMs.coerceAtLeast(0L),
                    updatedAt = System.currentTimeMillis(),
                )
            )
        }
    }

    suspend fun getLatestSeriesProgress(seriesUrl: String): WatchProgressEntity? {
        return dao.getLatestProgressForSeries(ArabicToonsParser.normalizeUrl(seriesUrl))
    }

    suspend fun removeProgress(episodeUrl: String) {
        val key = ArabicToonsParser.canonicalKey(episodeUrl)
        prefs.edit().remove("pos_$key").apply()
        dao.deleteProgress(key)
    }
}
