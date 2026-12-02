package com.example.data.repository

import com.example.data.model.AlphabetFilters
import com.example.data.model.CartoonItem
import com.example.data.model.ContentType
import com.example.data.model.EpisodeItem
import com.example.data.model.HomeFeed
import com.example.data.model.MovieDetail
import com.example.data.model.PagedResult
import com.example.data.model.SeriesDetail
import com.example.data.network.NetworkClient
import com.example.data.parser.ArabicToonsParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

object CartoonRepository {

    private const val PAGE_CACHE_TTL_MS = 5 * 60 * 1000L
    private const val DETAIL_CACHE_TTL_MS = 10 * 60 * 1000L

    private data class CacheEntry<T>(
        val value: T,
        val expiresAtMs: Long,
    ) {
        fun isValid(): Boolean = System.currentTimeMillis() < expiresAtMs
    }

    private val pageCache = ConcurrentHashMap<String, CacheEntry<Any>>()
    private val detailCache = ConcurrentHashMap<String, CacheEntry<Any>>()
    private val indexedItemsCache = ConcurrentHashMap<String, CartoonItem>()
    private val inFlightRequests = ConcurrentHashMap<String, Deferred<Any?>>()

    private val prefetchScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Suppress("UNCHECKED_CAST")
    private fun <T> getCachedPage(key: String): T? {
        val entry = pageCache[key] ?: return null
        if (entry.isValid()) return entry.value as? T
        pageCache.remove(key)
        return null
    }

    private fun putCachedPage(key: String, value: Any) {
        pageCache[key] = CacheEntry(value, System.currentTimeMillis() + PAGE_CACHE_TTL_MS)
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T> getCachedDetail(key: String): T? {
        val entry = detailCache[key] ?: return null
        if (entry.isValid()) return entry.value as? T
        detailCache.remove(key)
        return null
    }

    private fun putCachedDetail(key: String, value: Any) {
        detailCache[key] = CacheEntry(value, System.currentTimeMillis() + DETAIL_CACHE_TTL_MS)
    }

    private fun indexItems(items: List<CartoonItem>) {
        items.forEach { item ->
            if (item.type != ContentType.EPISODE) {
                indexedItemsCache[ArabicToonsParser.canonicalKey(item.url)] = item
            }
        }
    }

    private suspend fun fetchStringWithRetry(url: String, isAjax: Boolean = false): String =
        withContext(Dispatchers.IO) {
            var lastError: IOException? = null
            val delays = longArrayOf(250L, 600L)
            for (attempt in 0..2) {
                try {
                    val request = NetworkClient.buildRequest(url, isAjax = isAjax)
                    NetworkClient.okHttpClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            throw IOException("HTTP ${response.code} for $url")
                        }
                        return@withContext response.body?.string().orEmpty()
                    }
                } catch (e: IOException) {
                    lastError = e
                    if (attempt < delays.size) {
                        delay(delays[attempt])
                    }
                }
            }
            throw lastError ?: IOException("Network request failed for $url")
        }

    @Suppress("UNCHECKED_CAST")
    private suspend fun <T : Any> deduplicatedCall(
        key: String,
        block: suspend () -> T,
    ): T = withContext(Dispatchers.IO) {
        val existing = inFlightRequests[key] as? Deferred<T>
        if (existing != null && existing.isActive) {
            return@withContext existing.await()
        }
        val deferred = async {
            try {
                block()
            } finally {
                inFlightRequests.remove(key)
            }
        }
        inFlightRequests[key] = deferred
        deferred.await()
    }

    suspend fun getHomeFeed(forceRefresh: Boolean = false): HomeFeed {
        val cacheKey = "home_feed"
        if (!forceRefresh) {
            getCachedPage<HomeFeed>(cacheKey)?.let { return it }
        }
        return deduplicatedCall(cacheKey) {
            val html = fetchStringWithRetry("${NetworkClient.BASE_URL}index.php")
            val feed = ArabicToonsParser.parseHome(html)
            indexItems(feed.heroItems + feed.newSeries + feed.newMovies)
            putCachedPage(cacheKey, feed)
            feed
        }
    }

    suspend fun getSeriesPage(
        page: Int,
        filterPath: String = AlphabetFilters.ALL.path,
        forceRefresh: Boolean = false,
    ): PagedResult {
        val url = if (filterPath == AlphabetFilters.ALL.path && page > 1) {
            "${NetworkClient.BASE_URL}cartoon.php?next=$page"
        } else if (filterPath == AlphabetFilters.ALL.path && page == 1) {
            "${NetworkClient.BASE_URL}cartoon.php?next=1"
        } else if (page <= 1) {
            "${NetworkClient.BASE_URL}$filterPath"
        } else {
            val baseFilter = filterPath.removePrefix("/")
            "${NetworkClient.BASE_URL}$baseFilter?next=$page"
        }
        val cacheKey = "series:$filterPath:$page"
        if (!forceRefresh) {
            getCachedPage<PagedResult>(cacheKey)?.let { return it }
        }
        return deduplicatedCall(cacheKey) {
            val html = fetchStringWithRetry(url)
            val result = ArabicToonsParser.parseCatalogPage(html, ContentType.SERIES, page)
            indexItems(result.items)
            putCachedPage(cacheKey, result)
            result
        }
    }

    suspend fun getMoviesPage(
        page: Int,
        forceRefresh: Boolean = false,
    ): PagedResult {
        val url = if (page <= 1) {
            "${NetworkClient.BASE_URL}movies.php"
        } else {
            "${NetworkClient.BASE_URL}movies.php?next=$page"
        }
        val cacheKey = "movies:$page"
        if (!forceRefresh) {
            getCachedPage<PagedResult>(cacheKey)?.let { return it }
        }
        return deduplicatedCall(cacheKey) {
            val html = fetchStringWithRetry(url)
            val result = ArabicToonsParser.parseCatalogPage(html, ContentType.MOVIE, page)
            indexItems(result.items)
            putCachedPage(cacheKey, result)
            result
        }
    }

    suspend fun getSeriesDetail(seriesUrl: String, forceRefresh: Boolean = false): SeriesDetail {
        val normalized = ArabicToonsParser.normalizeUrl(seriesUrl)
        val cacheKey = "series_detail:${ArabicToonsParser.canonicalKey(normalized)}"
        if (!forceRefresh) {
            getCachedDetail<SeriesDetail>(cacheKey)?.let { cached ->
                cached.episodes.firstOrNull()?.let { prefetchVideoUrl(it.url) }
                return cached
            }
        }
        return deduplicatedCall(cacheKey) {
            val html = fetchStringWithRetry(normalized)
            val detail = ArabicToonsParser.parseSeriesDetail(html, normalized)
            putCachedDetail(cacheKey, detail)
            // Prefetch first episode MP4 in background immediately
            detail.episodes.firstOrNull()?.let { prefetchVideoUrl(it.url) }
            detail
        }
    }

    suspend fun getMovieDetail(movieUrl: String, forceRefresh: Boolean = false): MovieDetail {
        val normalized = ArabicToonsParser.normalizeUrl(movieUrl)
        val cacheKey = "movie_detail:${ArabicToonsParser.canonicalKey(normalized)}"
        if (!forceRefresh) {
            getCachedDetail<MovieDetail>(cacheKey)?.let { return it }
        }
        return deduplicatedCall(cacheKey) {
            val html = fetchStringWithRetry(normalized)
            val parsed = ArabicToonsParser.parseMovieDetail(html, normalized)
            val resolvedVideo = parsed.videoUrl ?: resolveVideoFromHtmlOrIframe(html)
            val finalDetail = parsed.copy(videoUrl = resolvedVideo)
            if (!resolvedVideo.isNullOrBlank()) {
                putCachedDetail("video:${ArabicToonsParser.canonicalKey(normalized)}", resolvedVideo)
            }
            putCachedDetail(cacheKey, finalDetail)
            finalDetail
        }
    }

    suspend fun resolveVideoUrl(pageUrl: String): String? {
        val normalized = ArabicToonsParser.normalizeUrl(pageUrl)
        if (normalized.endsWith(".mp4", ignoreCase = true)) return normalized

        val cacheKey = "video:${ArabicToonsParser.canonicalKey(normalized)}"
        getCachedDetail<String>(cacheKey)?.let { return it }

        return deduplicatedCall(cacheKey) {
            val html = fetchStringWithRetry(normalized)
            val videoUrl = resolveVideoFromHtmlOrIframe(html)
            if (!videoUrl.isNullOrBlank()) {
                putCachedDetail(cacheKey, videoUrl)
            }
            videoUrl ?: ""
        }.takeIf { it.isNotBlank() }
    }

    private suspend fun resolveVideoFromHtmlOrIframe(html: String): String? {
        ArabicToonsParser.extractVideoUrl(html)?.let { return it }
        val iframeUrl = ArabicToonsParser.extractPlayerIframeUrl(html) ?: return null
        return try {
            val iframeHtml = fetchStringWithRetry(iframeUrl)
            ArabicToonsParser.extractVideoUrl(iframeHtml)
        } catch (_: Exception) {
            null
        }
    }

    fun prefetchVideoUrl(pageUrl: String) {
        val normalized = ArabicToonsParser.normalizeUrl(pageUrl)
        val cacheKey = "video:${ArabicToonsParser.canonicalKey(normalized)}"
        if (getCachedDetail<String>(cacheKey) != null) return
        prefetchScope.launch {
            try {
                resolveVideoUrl(normalized)
            } catch (_: Exception) {
                // Silent prefetch
            }
        }
    }

    suspend fun resolveEpisodesForEpisodeUrl(episodeUrl: String): Pair<SeriesDetail?, List<EpisodeItem>> {
        val normalized = ArabicToonsParser.normalizeUrl(episodeUrl)
        return try {
            val html = fetchStringWithRetry(normalized)
            // Extract video immediately if present while we're here!
            ArabicToonsParser.extractVideoUrl(html)?.let { mp4 ->
                putCachedDetail("video:${ArabicToonsParser.canonicalKey(normalized)}", mp4)
            }
            val parentUrl = ArabicToonsParser.extractParentSeriesUrlFromEpisodePage(html)
            if (!parentUrl.isNullOrBlank()) {
                val series = getSeriesDetail(parentUrl)
                series to series.episodes
            } else {
                null to emptyList()
            }
        } catch (_: Exception) {
            null to emptyList()
        }
    }

    suspend fun search(query: String): List<CartoonItem> {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return emptyList()

        val localMatches = indexedItemsCache.values.filter {
            it.title.contains(cleanQuery, ignoreCase = true)
        }

        val cacheKey = "search:${cleanQuery.lowercase()}"
        val remoteCached = getCachedPage<List<CartoonItem>>(cacheKey)
        if (remoteCached != null) {
            return ArabicToonsParser.deduplicateItems(remoteCached + localMatches)
        }

        val remoteResults = try {
            val encoded = URLEncoder.encode(cleanQuery, "UTF-8")
            val ajaxCandidates = listOf(
                "${NetworkClient.BASE_URL}index.php?ajax=1&q=$encoded",
                "${NetworkClient.BASE_URL}index.php?ajax=1&search=$encoded",
                "${NetworkClient.BASE_URL}search.php?q=$encoded",
            )
            val collected = mutableListOf<CartoonItem>()
            for (endpoint in ajaxCandidates) {
                try {
                    val body = fetchStringWithRetry(endpoint, isAjax = endpoint.contains("ajax=1"))
                    val parsed = ArabicToonsParser.parseSearchResults(body)
                    if (parsed.isNotEmpty()) {
                        collected.addAll(parsed)
                        break
                    }
                } catch (_: Exception) {
                    // Try next endpoint pattern
                }
            }
            val dedupedRemote = ArabicToonsParser.deduplicateItems(collected)
            indexItems(dedupedRemote)
            putCachedPage(cacheKey, dedupedRemote)
            dedupedRemote
        } catch (_: Exception) {
            emptyList()
        }

        return ArabicToonsParser.deduplicateItems(remoteResults + localMatches)
    }

    fun getInstantLocalSearch(query: String): List<CartoonItem> {
        val clean = query.trim()
        if (clean.isBlank()) return emptyList()
        return ArabicToonsParser.deduplicateItems(
            indexedItemsCache.values.filter { it.title.contains(clean, ignoreCase = true) }
        )
    }
}
