package com.example.data.parser

import com.example.data.model.CartoonItem
import com.example.data.model.ContentType
import com.example.data.model.EpisodeItem
import com.example.data.model.HomeFeed
import com.example.data.model.MovieDetail
import com.example.data.model.PagedResult
import com.example.data.model.SeriesDetail
import com.example.data.network.NetworkClient
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.net.URI
import java.util.Locale

object ArabicToonsParser {

    private const val BASE = "https://www.arabic-toons.com"

    private val EPISODE_URL_REGEX = Regex(""".*-(\d+)\.html(#.*)?$""", RegexOption.IGNORE_CASE)
    private val MP4_FOUPIX_REGEX =
        Regex("""https?://[^"'\s<>]*stream\.foupix\.com[^"'\s<>]+\.mp4[^"'\s<>]*""", RegexOption.IGNORE_CASE)
    private val MP4_GENERIC_REGEX =
        Regex("""https?://[^"'\s<>]+\.mp4(?:\?[^"'\s<>]*)?""", RegexOption.IGNORE_CASE)
    private val SCRIPT_VIDEO_REGEX =
        Regex("""(?:file|src|source|video_url|url)\s*[:=]\s*["']([^"']+\.mp4[^"']*)["']""", RegexOption.IGNORE_CASE)

    fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        return when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            trimmed.startsWith("//") -> "https:$trimmed"
            trimmed.startsWith("/") -> "$BASE$trimmed"
            trimmed.startsWith("./") -> "$BASE/${trimmed.removePrefix("./")}"
            else -> "$BASE/$trimmed"
        }
    }

    fun canonicalKey(rawUrl: String): String {
        return normalizeUrl(rawUrl)
            .substringBefore("#")
            .trimEnd('/')
            .lowercase(Locale.ROOT)
    }

    private fun isSeriesUrl(url: String): Boolean {
        val clean = canonicalKey(url)
        return clean.contains("-anime-streaming.html")
    }

    private fun isMovieUrl(url: String): Boolean {
        val clean = canonicalKey(url)
        return clean.contains("-movies-streaming.html")
    }

    private fun isEpisodeUrl(url: String): Boolean {
        val clean = canonicalKey(url)
        if (clean.endsWith("-tri.html") || isSeriesUrl(clean) || isMovieUrl(clean)) return false
        return EPISODE_URL_REGEX.matches(clean)
    }

    private fun extractImageFromElement(el: Element?): String {
        if (el == null) return ""
        val img = if (el.tagName().equals("img", ignoreCase = true)) el else el.selectFirst("img")
        if (img != null) {
            val candidates = listOf(
                img.attr("data-src"),
                img.attr("data-original"),
                img.attr("data-lazy-src"),
                img.attr("data-echo"),
                img.attr("src"),
            )
            val best = candidates.firstOrNull { it.isNotBlank() && !it.startsWith("data:") }
            if (!best.isNullOrBlank()) return normalizeUrl(best)
        }
        val styleAttr = el.attr("style")
        if (styleAttr.contains("url(", ignoreCase = true)) {
            val match = Regex("""url\(['"]?([^'")]+)['"]?\)""").find(styleAttr)
            if (match != null) return normalizeUrl(match.groupValues[1])
        }
        return ""
    }

    private fun extractTitleFromAnchor(anchor: Element): String {
        val attrs = listOf(
            anchor.attr("title"),
            anchor.attr("data-title"),
            anchor.selectFirst("img")?.attr("alt").orEmpty(),
            anchor.selectFirst("img")?.attr("title").orEmpty(),
            anchor.selectFirst("h1,h2,h3,h4,h5,.title,.name,.movie-title,.caption")?.text().orEmpty(),
            anchor.text(),
        )
        return attrs.firstOrNull { it.isNotBlank() }
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
            ?: ""
    }

    private fun extractItemFromContainer(container: Element, fallbackType: ContentType? = null): CartoonItem? {
        val anchor = if (container.tagName().equals("a", ignoreCase = true)) {
            container
        } else {
            container.selectFirst("a[href]") ?: return null
        }
        val href = normalizeUrl(anchor.attr("href"))
        if (href.isBlank() || href == BASE || href == "$BASE/") return null

        val type = when {
            isSeriesUrl(href) -> ContentType.SERIES
            isMovieUrl(href) -> ContentType.MOVIE
            isEpisodeUrl(href) -> ContentType.EPISODE
            fallbackType != null -> fallbackType
            else -> return null
        }

        val title = extractTitleFromAnchor(anchor).ifBlank {
            extractTitleFromAnchor(container)
        }
        if (title.isBlank() || title.length < 2) return null

        val poster = extractImageFromElement(anchor).ifBlank {
            extractImageFromElement(container)
        }

        val epNumber = if (type == ContentType.EPISODE) {
            Regex("""(\d+)""").findAll(title).lastOrNull()?.groupValues?.get(1)?.toIntOrNull()
                ?: EPISODE_URL_REGEX.find(href)?.groupValues?.get(1)?.toIntOrNull()
        } else {
            null
        }

        val subtitle = container.selectFirst(".ep,.episode,.badge,.label,.quality,.year,.subtitle")?.text()
            ?.trim()
            .orEmpty()

        return CartoonItem(
            id = canonicalKey(href),
            title = cleanDisplayTitle(title),
            url = href,
            posterUrl = poster,
            backdropUrl = poster,
            type = type,
            subtitle = subtitle,
            episodeNumber = epNumber,
        )
    }

    private fun cleanDisplayTitle(raw: String): String {
        return raw
            .replace("مشاهدة و تحميل", "")
            .replace("مشاهدة وتحميل", "")
            .replace("اون لاين", "")
            .replace("أون لاين", "")
            .replace("مترجم", "")
            .replace("مدبلج", "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { raw.trim() }
    }

    fun parseHome(html: String): HomeFeed {
        val doc: Document = Jsoup.parse(html, BASE)

        // 1. Hero Carousel items
        val heroSelectors = listOf(
            ".carousel-item",
            ".carousel-inner .item",
            ".swiper-slide",
            ".hero-slider .item",
            "#myCarousel .item",
            ".slider-item",
            ".owl-carousel .item",
        )
        val heroList = mutableListOf<CartoonItem>()
        for (selector in heroSelectors) {
            val nodes = doc.select(selector)
            if (nodes.isNotEmpty()) {
                nodes.forEach { el ->
                    extractItemFromContainer(el)?.let { item ->
                        if (item.posterUrl.isNotBlank()) heroList.add(item)
                    }
                }
                if (heroList.isNotEmpty()) break
            }
        }

        // 2. Collect all categorized links cleanly by inspecting sections & URL patterns
        val allAnchors = doc.select("a[href]")
        val episodes = mutableListOf<CartoonItem>()
        val series = mutableListOf<CartoonItem>()
        val movies = mutableListOf<CartoonItem>()

        // Try semantic sections first by headings
        doc.select("section, .panel, .box, .row, .container, div").forEach { block ->
            val heading = block.select("> h1, > h2, > h3, > h4, > .panel-heading, > .section-title, > .title")
                .firstOrNull()?.text().orEmpty()
            if (heading.isNotBlank() && block.select("a[href]").size in 2..60) {
                val targetList = when {
                    heading.contains("حلقات") || heading.contains("الحلقات") -> episodes
                    heading.contains("أفلام") || heading.contains("افلام") -> movies
                    heading.contains("مسلسلات") || heading.contains("انمي") || heading.contains("كرتون") -> series
                    else -> null
                }
                if (targetList != null) {
                    block.select(".movie-box, .movies_box, .cartoon-box, .item, .card, li, a[href]")
                        .forEach { card ->
                            extractItemFromContainer(card)?.let { targetList.add(it) }
                        }
                }
            }
        }

        // Fill/augment from all anchors by URL pattern so no section is ever missed
        for (anchor in allAnchors) {
            val href = normalizeUrl(anchor.attr("href"))
            val parent = anchor.parent()
            val card = if (parent != null && parent.select("a[href]").size <= 2) parent else anchor
            when {
                isEpisodeUrl(href) -> extractItemFromContainer(card, ContentType.EPISODE)?.let { episodes.add(it) }
                isSeriesUrl(href) -> extractItemFromContainer(card, ContentType.SERIES)?.let { series.add(it) }
                isMovieUrl(href) -> extractItemFromContainer(card, ContentType.MOVIE)?.let { movies.add(it) }
            }
        }

        val uniqueEpisodes = deduplicateItems(episodes).filter { it.posterUrl.isNotBlank() }.ifEmpty { deduplicateItems(episodes) }
        val uniqueSeries = deduplicateItems(series).filter { it.posterUrl.isNotBlank() }.ifEmpty { deduplicateItems(series) }
        val uniqueMovies = deduplicateItems(movies).filter { it.posterUrl.isNotBlank() }.ifEmpty { deduplicateItems(movies) }

        val finalHero = deduplicateItems(heroList).ifEmpty {
            (uniqueSeries.take(3) + uniqueMovies.take(3)).take(5)
        }.take(8)

        return HomeFeed(
            heroItems = finalHero,
            newEpisodes = uniqueEpisodes.take(30),
            newSeries = uniqueSeries.take(30),
            newMovies = uniqueMovies.take(30),
        )
    }

    fun parseCatalogPage(html: String, defaultType: ContentType, page: Int): PagedResult {
        val doc = Jsoup.parse(html, BASE)
        val collected = mutableListOf<CartoonItem>()

        val cardNodes = doc.select(".movies_box, .movie-box, .cartoon-box, .col-md-2, .col-md-3, .col-xs-6, .item, .card")
        cardNodes.forEach { card ->
            extractItemFromContainer(card, defaultType)?.let { item ->
                if (item.type == defaultType || defaultType == ContentType.SERIES && item.type == ContentType.SERIES) {
                    collected.add(item)
                }
            }
        }

        // Fallback scanning all anchors matching expected content type
        doc.select("a[href]").forEach { anchor ->
            val href = normalizeUrl(anchor.attr("href"))
            val matches = when (defaultType) {
                ContentType.SERIES -> isSeriesUrl(href)
                ContentType.MOVIE -> isMovieUrl(href)
                ContentType.EPISODE -> isEpisodeUrl(href)
            }
            if (matches) {
                extractItemFromContainer(anchor, defaultType)?.let { collected.add(it) }
            }
        }

        val deduped = deduplicateItems(collected)
        val hasNext = doc.select(".pagination a[href], a[href*=next=], a[rel=next]").any { link ->
            val href = link.attr("href")
            val text = link.text().trim()
            val nextPageNum = Regex("""next=(\d+)""").find(href)?.groupValues?.get(1)?.toIntOrNull()
            (nextPageNum != null && nextPageNum > page) ||
                text.contains("التالي") ||
                text == "»" ||
                text == ">"
        }

        return PagedResult(
            items = deduped,
            page = page,
            hasMore = hasNext && deduped.isNotEmpty(),
        )
    }

    fun parseSeriesDetail(html: String, url: String): SeriesDetail {
        val doc = Jsoup.parse(html, BASE)
        val ogTitle = doc.selectFirst("meta[property=og:title]")?.attr("content").orEmpty()
        val h1Title = doc.selectFirst("h1, .movie-title, .anime-title, .panel-title")?.text().orEmpty()
        val title = cleanDisplayTitle(h1Title.ifBlank { ogTitle }.ifBlank { doc.title() })

        val poster = listOf(
            doc.selectFirst("meta[property=og:image]")?.attr("content").orEmpty(),
            extractImageFromElement(doc.selectFirst(".poster, .movie-poster, .anime-img, .thumbnail, .col-md-4 img, .col-md-3 img")),
        ).firstOrNull { it.isNotBlank() }?.let { normalizeUrl(it) }.orEmpty()

        val story = extractStory(doc)

        val genres = doc.select("a[href*=-cat-], a[href*=genre], .genre, .badge, .tag")
            .map { it.text().trim() }
            .filter { it.length in 2..24 }
            .distinct()
            .take(5)

        val episodeAnchors = doc.select("a[href]")
            .filter { a -> isEpisodeUrl(normalizeUrl(a.attr("href"))) }

        val rawEpisodes = mutableListOf<EpisodeItem>()
        episodeAnchors.forEachIndexed { idx, anchor ->
            val epHref = normalizeUrl(anchor.attr("href")).substringBefore("#")
            val rawLabel = anchor.attr("title").ifBlank { anchor.text() }
                .replace(Regex("\\s+"), " ")
                .trim()
            val epNum = Regex("""(\d+)""").findAll(rawLabel).lastOrNull()?.groupValues?.get(1)?.toIntOrNull()
                ?: (idx + 1)
            val epLabel = if (rawLabel.isNotBlank()) rawLabel else "الحلقة $epNum"
            val thumb = extractImageFromElement(anchor).ifBlank { poster }
            rawEpisodes.add(
                EpisodeItem(
                    id = canonicalKey(epHref),
                    numberLabel = "ح $epNum",
                    title = epLabel,
                    url = epHref,
                    thumbnailUrl = thumb,
                    episodeIndex = epNum,
                )
            )
        }

        val uniqueEpisodes = rawEpisodes
            .distinctBy { canonicalKey(it.url) }
            .sortedBy { it.episodeIndex }

        return SeriesDetail(
            title = title,
            url = normalizeUrl(url),
            posterUrl = poster,
            story = story.ifBlank { "استمتع بمشاهدة حلقات $title بجودة عالية ومناسبة للأطفال." },
            episodesCountLabel = "عدد الحلقات: ${uniqueEpisodes.size}",
            episodes = uniqueEpisodes,
            genres = genres,
        )
    }

    fun parseMovieDetail(html: String, url: String): MovieDetail {
        val doc = Jsoup.parse(html, BASE)
        val ogTitle = doc.selectFirst("meta[property=og:title]")?.attr("content").orEmpty()
        val h1Title = doc.selectFirst("h1, .movie-title, .panel-title")?.text().orEmpty()
        val title = cleanDisplayTitle(h1Title.ifBlank { ogTitle }.ifBlank { doc.title() })

        val poster = listOf(
            doc.selectFirst("meta[property=og:image]")?.attr("content").orEmpty(),
            extractImageFromElement(doc.selectFirst(".poster, .movie-poster, .thumbnail, .col-md-4 img, .col-md-3 img")),
        ).firstOrNull { it.isNotBlank() }?.let { normalizeUrl(it) }.orEmpty()

        val story = extractStory(doc)
        val genres = doc.select("a[href*=-cat-], a[href*=genre], .genre, .badge, .tag")
            .map { it.text().trim() }
            .filter { it.length in 2..24 }
            .distinct()
            .take(5)

        val videoUrl = extractVideoUrl(html)

        return MovieDetail(
            title = title,
            url = normalizeUrl(url),
            posterUrl = poster,
            story = story.ifBlank { "استمتع بمشاهدة فيلم الكرتون $title بجودة عالية وبدون إعلانات." },
            videoUrl = videoUrl,
            genres = genres,
        )
    }

    fun extractVideoUrl(html: String): String? {
        // 1. Prioritize direct stream.foupix.com MP4 links
        MP4_FOUPIX_REGEX.find(html)?.value?.let { return normalizeStreamUrl(it) }

        val doc = Jsoup.parse(html, BASE)
        // 2. Check <video> and <source> tags
        doc.select("video source[src], video[src], source[src]").forEach { el ->
            val src = el.attr("src").trim()
            if (src.contains(".mp4", ignoreCase = true) || src.contains("foupix", ignoreCase = true)) {
                return normalizeStreamUrl(src)
            }
        }

        // 3. Check download links
        doc.select("a[href]").forEach { a ->
            val href = a.attr("href").trim()
            if (href.contains(".mp4", ignoreCase = true)) {
                return normalizeStreamUrl(href)
            }
        }

        // 4. Check JS variables inside <script>
        SCRIPT_VIDEO_REGEX.find(html)?.groupValues?.getOrNull(1)?.let {
            return normalizeStreamUrl(it)
        }

        // 5. Any generic .mp4 link in raw HTML
        MP4_GENERIC_REGEX.find(html)?.value?.let { return normalizeStreamUrl(it) }

        return null
    }

    fun extractPlayerIframeUrl(html: String): String? {
        val doc = Jsoup.parse(html, BASE)
        val iframe = doc.selectFirst("iframe[src]") ?: return null
        val src = iframe.attr("src").trim()
        if (src.isBlank() || src.contains("facebook") || src.contains("google") || src.contains("ads")) {
            return null
        }
        return normalizeUrl(src)
    }

    fun extractParentSeriesUrlFromEpisodePage(html: String): String? {
        val doc = Jsoup.parse(html, BASE)
        val seriesAnchor = doc.select("a[href*=-anime-streaming.html]").firstOrNull()
        return seriesAnchor?.let { normalizeUrl(it.attr("href")) }
    }

    fun parseSearchResults(raw: String): List<CartoonItem> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return emptyList()

        val items = mutableListOf<CartoonItem>()
        if (trimmed.startsWith("[") || trimmed.startsWith("{")) {
            try {
                val array = if (trimmed.startsWith("[")) {
                    JSONArray(trimmed)
                } else {
                    val obj = JSONObject(trimmed)
                    obj.optJSONArray("results")
                        ?: obj.optJSONArray("data")
                        ?: obj.optJSONArray("items")
                        ?: JSONArray()
                }
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val rawUrl = obj.optString("url")
                        .ifBlank { obj.optString("link") }
                        .ifBlank { obj.optString("href") }
                    val url = normalizeUrl(rawUrl)
                    val title = cleanDisplayTitle(
                        obj.optString("title")
                            .ifBlank { obj.optString("name") }
                            .ifBlank { obj.optString("label") }
                    )
                    val poster = normalizeUrl(
                        obj.optString("img")
                            .ifBlank { obj.optString("image") }
                            .ifBlank { obj.optString("poster") }
                            .ifBlank { obj.optString("thumb") }
                    )
                    if (url.isNotBlank() && title.isNotBlank()) {
                        val type = when {
                            isMovieUrl(url) -> ContentType.MOVIE
                            isEpisodeUrl(url) -> ContentType.EPISODE
                            else -> ContentType.SERIES
                        }
                        items.add(
                            CartoonItem(
                                id = canonicalKey(url),
                                title = title,
                                url = url,
                                posterUrl = poster,
                                type = type,
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                // Fall through to HTML parsing
            }
        }

        if (items.isEmpty()) {
            val doc = Jsoup.parse(raw, BASE)
            doc.select("a[href]").forEach { anchor ->
                val href = normalizeUrl(anchor.attr("href"))
                if (isSeriesUrl(href) || isMovieUrl(href)) {
                    extractItemFromContainer(anchor)?.let { items.add(it) }
                }
            }
        }

        return deduplicateItems(items)
    }

    private fun normalizeStreamUrl(raw: String): String {
        val unescaped = raw.replace("\\/", "/").replace("&amp;", "&").trim()
        return if (unescaped.startsWith("//")) "https:$unescaped" else normalizeUrl(unescaped)
    }

    private fun extractStory(doc: Document): String {
        val selectors = listOf(
            ".story",
            ".anime-story",
            ".movie-story",
            ".description",
            ".desc",
            ".summary",
            "p.lead",
        )
        for (selector in selectors) {
            val text = doc.selectFirst(selector)?.text()?.trim().orEmpty()
            if (text.length > 20) return text
        }
        val metaDesc = doc.selectFirst("meta[name=description]")?.attr("content")?.trim().orEmpty()
        if (metaDesc.length > 15) return metaDesc
        return doc.select("p")
            .map { it.text().trim() }
            .firstOrNull { it.length > 35 && !it.contains("حقوق") && !it.contains("cookie", ignoreCase = true) }
            .orEmpty()
    }

    fun deduplicateItems(items: List<CartoonItem>): List<CartoonItem> {
        val seenKeys = HashSet<String>()
        val seenTitles = HashSet<String>()
        val result = mutableListOf<CartoonItem>()
        for (item in items) {
            val urlKey = canonicalKey(item.url)
            val titleKey = "${item.type.name}:${item.title.lowercase(Locale.ROOT).replace(Regex("\\s+"), " ").trim()}"
            if (seenKeys.add(urlKey) && seenTitles.add(titleKey)) {
                result.add(item)
            }
        }
        return result
    }
}
