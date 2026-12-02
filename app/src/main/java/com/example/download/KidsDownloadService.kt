package com.example.download

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Environment
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.AlammnaDatabase
import com.example.data.local.DownloadEntity
import com.example.data.local.DownloadStatus
import com.example.data.network.NetworkClient
import com.example.data.parser.ArabicToonsParser
import com.example.data.repository.CartoonRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

class KidsDownloadService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val dao by lazy { AlammnaDatabase.getInstance(this).alammnaDao() }
    private val notificationManager by lazy {
        getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_DOWNLOAD -> {
                val contentUrl = intent.getStringExtra(EXTRA_CONTENT_URL).orEmpty()
                val seriesUrl = intent.getStringExtra(EXTRA_SERIES_URL)
                val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
                val episodeTitle = intent.getStringExtra(EXTRA_EPISODE_TITLE).orEmpty()
                val posterUrl = intent.getStringExtra(EXTRA_POSTER_URL).orEmpty()
                val directMp4 = intent.getStringExtra(EXTRA_MP4_URL)
                if (contentUrl.isNotBlank()) {
                    enqueueDownload(contentUrl, seriesUrl, title, episodeTitle, posterUrl, directMp4)
                }
            }

            ACTION_CANCEL_DOWNLOAD -> {
                val key = intent.getStringExtra(EXTRA_CONTENT_KEY).orEmpty()
                activeJobs.remove(key)?.cancel()
                serviceScope.launch {
                    val existing = dao.getDownloadByKey(key)
                    if (existing != null) {
                        File("${existing.localFilePath}.part").delete()
                        dao.deleteDownload(key)
                    }
                    checkStopSelf()
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun enqueueDownload(
        contentUrl: String,
        seriesUrl: String?,
        title: String,
        episodeTitle: String,
        posterUrl: String,
        directMp4: String?,
    ) {
        val contentKey = ArabicToonsParser.canonicalKey(contentUrl)
        if (activeJobs.containsKey(contentKey)) return

        val notification = buildProgressNotification(
            title = title,
            subtitle = "جاري تحضير التحميل...",
            progress = 0,
            indeterminate = true,
            contentKey = contentKey,
        )
        startForegroundCompat(NOTIFICATION_ID, notification)

        val job = serviceScope.launch {
            val dir = File(
                getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: filesDir,
                "alammna_downloads",
            ).apply { mkdirs() }

            val safeFileName = "${contentKey.hashCode().toUInt()}_${System.currentTimeMillis()}.mp4"
            val destFile = File(dir, safeFileName)
            val partFile = File(dir, "$safeFileName.part")

            try {
                dao.upsertDownload(
                    DownloadEntity(
                        contentKey = contentKey,
                        contentUrl = contentUrl,
                        seriesUrl = seriesUrl,
                        title = title,
                        episodeTitle = episodeTitle,
                        posterUrl = posterUrl,
                        remoteMp4Url = directMp4.orEmpty(),
                        localFilePath = destFile.absolutePath,
                        downloadedBytes = 0L,
                        totalBytes = 0L,
                        status = DownloadStatus.DOWNLOADING,
                    )
                )

                val mp4Url = directMp4?.takeIf { it.isNotBlank() }
                    ?: CartoonRepository.resolveVideoUrl(contentUrl)
                    ?: throw IllegalStateException("No MP4 link found")

                dao.upsertDownload(
                    DownloadEntity(
                        contentKey = contentKey,
                        contentUrl = contentUrl,
                        seriesUrl = seriesUrl,
                        title = title,
                        episodeTitle = episodeTitle,
                        posterUrl = posterUrl,
                        remoteMp4Url = mp4Url,
                        localFilePath = destFile.absolutePath,
                        downloadedBytes = 0L,
                        totalBytes = 0L,
                        status = DownloadStatus.DOWNLOADING,
                    )
                )

                val request = Request.Builder()
                    .url(mp4Url)
                    .header("Referer", NetworkClient.REFERER_HEADER)
                    .header("User-Agent", NetworkClient.USER_AGENT_HEADER)
                    .build()

                NetworkClient.okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("HTTP ${response.code}")
                    }
                    val body = response.body ?: throw IllegalStateException("Empty body")
                    val totalBytes = body.contentLength()
                    var downloaded = 0L
                    var lastNotifyMs = 0L

                    body.byteStream().use { input ->
                        FileOutputStream(partFile).use { output ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read

                                val now = System.currentTimeMillis()
                                if (now - lastNotifyMs >= 450L) {
                                    lastNotifyMs = now
                                    dao.updateDownloadProgress(
                                        key = contentKey,
                                        downloaded = downloaded,
                                        total = totalBytes,
                                        status = DownloadStatus.DOWNLOADING,
                                    )
                                    val pct = if (totalBytes > 0L) {
                                        ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                    } else {
                                        0
                                    }
                                    notificationManager.notify(
                                        NOTIFICATION_ID,
                                        buildProgressNotification(
                                            title = title,
                                            subtitle = if (totalBytes > 0L) "جاري التحميل $pct%" else "جاري التحميل...",
                                            progress = pct,
                                            indeterminate = totalBytes <= 0L,
                                            contentKey = contentKey,
                                        ),
                                    )
                                }
                            }
                            output.flush()
                        }
                    }

                    if (partFile.exists()) {
                        if (destFile.exists()) destFile.delete()
                        partFile.renameTo(destFile)
                    }

                    val finalSize = destFile.length()
                    dao.updateDownloadProgress(
                        key = contentKey,
                        downloaded = finalSize,
                        total = finalSize.coerceAtLeast(totalBytes),
                        status = DownloadStatus.COMPLETED,
                    )
                    showCompletionNotification(title, episodeTitle, contentKey.hashCode())
                }
            } catch (e: CancellationException) {
                partFile.delete()
                throw e
            } catch (_: Exception) {
                partFile.delete()
                dao.updateDownloadProgress(
                    key = contentKey,
                    downloaded = 0L,
                    total = 0L,
                    status = DownloadStatus.FAILED,
                )
            } finally {
                activeJobs.remove(contentKey)
                checkStopSelf()
            }
        }
        activeJobs[contentKey] = job
    }

    private fun checkStopSelf() {
        if (activeJobs.isEmpty()) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun startForegroundCompat(id: Int, notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(id, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(id, notification)
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.download_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.download_channel_desc)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun buildProgressNotification(
        title: String,
        subtitle: String,
        progress: Int,
        indeterminate: Boolean,
        contentKey: String,
    ): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val cancelIntent = PendingIntent.getService(
            this,
            contentKey.hashCode(),
            Intent(this, KidsDownloadService::class.java).apply {
                action = ACTION_CANCEL_DOWNLOAD
                putExtra(EXTRA_CONTENT_KEY, contentKey)
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title.ifBlank { getString(R.string.app_name) })
            .setContentText(subtitle)
            .setProgress(100, progress, indeterminate)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "إلغاء", cancelIntent)
            .build()
    }

    private fun showCompletionNotification(title: String, episodeTitle: String, id: Int) {
        val openIntent = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notif = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("اكتمل التحميل: $title")
            .setContentText(episodeTitle.ifBlank { "جاهز للمشاهدة بدون إنترنت" })
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()
        notificationManager.notify(2000 + (id and 0x0FFF), notif)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "alammna_downloads"
        const val NOTIFICATION_ID = 1001
        const val ACTION_START_DOWNLOAD = "com.example.action.START_DOWNLOAD"
        const val ACTION_CANCEL_DOWNLOAD = "com.example.action.CANCEL_DOWNLOAD"
        const val EXTRA_CONTENT_URL = "extra_content_url"
        const val EXTRA_SERIES_URL = "extra_series_url"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_EPISODE_TITLE = "extra_episode_title"
        const val EXTRA_POSTER_URL = "extra_poster_url"
        const val EXTRA_MP4_URL = "extra_mp4_url"
        const val EXTRA_CONTENT_KEY = "extra_content_key"
    }
}
