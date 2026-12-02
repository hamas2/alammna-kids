package com.example

import android.app.Application
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.example.data.local.AlammnaDatabase
import com.example.data.local.WatchResumeManager
import com.example.data.network.NetworkClient
import java.io.File

@UnstableApi
class AlammnaApp : Application(), ImageLoaderFactory {

    val database: AlammnaDatabase by lazy { AlammnaDatabase.getInstance(this) }
    val watchResumeManager: WatchResumeManager by lazy { WatchResumeManager(this) }

    val mediaCache: SimpleCache by lazy {
        val cacheDir = File(cacheDir, "exo_media_cache")
        val evictor = LeastRecentlyUsedCacheEvictor(150L * 1024L * 1024L)
        val dbProvider = StandaloneDatabaseProvider(this)
        SimpleCache(cacheDir, evictor, dbProvider)
    }

    override fun newImageLoader(): ImageLoader {
        return NetworkClient.createImageLoader(this)
    }
}
