package com.example.download

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.example.data.local.AlammnaDatabase
import com.example.data.local.DownloadEntity
import com.example.data.local.DownloadStatus
import com.example.data.parser.ArabicToonsParser
import java.io.File

object DownloadHelper {

    fun startDownload(
        context: Context,
        contentUrl: String,
        seriesUrl: String?,
        title: String,
        episodeTitle: String,
        posterUrl: String,
        directMp4Url: String? = null,
    ) {
        val intent = Intent(context, KidsDownloadService::class.java).apply {
            action = KidsDownloadService.ACTION_START_DOWNLOAD
            putExtra(KidsDownloadService.EXTRA_CONTENT_URL, ArabicToonsParser.normalizeUrl(contentUrl))
            putExtra(KidsDownloadService.EXTRA_SERIES_URL, seriesUrl?.let { ArabicToonsParser.normalizeUrl(it) })
            putExtra(KidsDownloadService.EXTRA_TITLE, title)
            putExtra(KidsDownloadService.EXTRA_EPISODE_TITLE, episodeTitle)
            putExtra(KidsDownloadService.EXTRA_POSTER_URL, posterUrl)
            putExtra(KidsDownloadService.EXTRA_MP4_URL, directMp4Url)
        }
        ContextCompat.startForegroundService(context, intent)
    }

    fun cancelDownload(context: Context, contentKey: String) {
        val intent = Intent(context, KidsDownloadService::class.java).apply {
            action = KidsDownloadService.ACTION_CANCEL_DOWNLOAD
            putExtra(KidsDownloadService.EXTRA_CONTENT_KEY, contentKey)
        }
        context.startService(intent)
    }

    suspend fun deleteOfflineFile(context: Context, download: DownloadEntity) {
        runCatching {
            File(download.localFilePath).delete()
            File("${download.localFilePath}.part").delete()
        }
        AlammnaDatabase.getInstance(context).alammnaDao().deleteDownload(download.contentKey)
    }

    suspend fun getPlayableOfflineFile(context: Context, contentUrl: String): File? {
        val key = ArabicToonsParser.canonicalKey(contentUrl)
        val record = AlammnaDatabase.getInstance(context).alammnaDao().getDownloadByKey(key)
        if (record != null && record.status == DownloadStatus.COMPLETED) {
            val file = File(record.localFilePath)
            if (file.exists() && file.length() > 1024L) {
                return file
            }
        }
        return null
    }
}
