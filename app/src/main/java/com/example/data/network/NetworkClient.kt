package com.example.data.network

import android.content.Context
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

object NetworkClient {
    const val BASE_URL = "https://www.arabic-toons.com/"
    const val REFERER_HEADER = "https://www.arabic-toons.com/"
    const val USER_AGENT_HEADER =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"

    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(ConnectionPool(10, 5, TimeUnit.MINUTES))
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val original = chain.request()
                val builder = original.newBuilder()
                    .header("Referer", REFERER_HEADER)
                    .header("User-Agent", USER_AGENT_HEADER)
                    .header("Accept-Language", "ar,en-US;q=0.9,en;q=0.8")
                if (original.header("Accept") == null) {
                    builder.header(
                        "Accept",
                        "text/html,application/xhtml+xml,application/xml;q=0.9,image/webp,*/*;q=0.8"
                    )
                }
                chain.proceed(builder.build())
            }
            .build()
    }

    fun newMediaStreamClient(): OkHttpClient = okHttpClient

    fun buildRequest(url: String, isAjax: Boolean = false): Request {
        val builder = Request.Builder()
            .url(url)
            .header("Referer", REFERER_HEADER)
            .header("User-Agent", USER_AGENT_HEADER)
        if (isAjax) {
            builder.header("X-Requested-With", "XMLHttpRequest")
            builder.header("Accept", "application/json, text/javascript, */*; q=0.01")
        }
        return builder.build()
    }

    fun createImageLoader(context: Context): ImageLoader {
        return ImageLoader.Builder(context.applicationContext)
            .okHttpClient(okHttpClient)
            .crossfade(true)
            .memoryCache {
                MemoryCache.Builder(context.applicationContext)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve("image_cache"))
                    .maxSizeBytes(80L * 1024L * 1024L)
                    .build()
            }
            .build()
    }
}
