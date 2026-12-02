package com.example.player

import android.content.Context
import android.content.Intent
import com.example.data.model.EpisodeItem

data class PlayerLaunchPayload(
    val title: String,
    val contentUrl: String,
    val episodeTitle: String,
    val posterUrl: String,
    val seriesUrl: String?,
    val contentType: String, // "SERIES", "MOVIE", "EPISODE"
    val directMp4Url: String? = null,
    val episodes: List<EpisodeItem> = emptyList(),
    val startIndex: Int = 0,
)

object PlayerLaunchHolder {
    @Volatile
    private var pendingPayload: PlayerLaunchPayload? = null

    fun launch(context: Context, payload: PlayerLaunchPayload) {
        pendingPayload = payload
        val intent = Intent(context, KidsPlayerActivity::class.java).apply {
            putExtra(KidsPlayerActivity.EXTRA_TITLE, payload.title)
            putExtra(KidsPlayerActivity.EXTRA_CONTENT_URL, payload.contentUrl)
            putExtra(KidsPlayerActivity.EXTRA_EPISODE_TITLE, payload.episodeTitle)
            putExtra(KidsPlayerActivity.EXTRA_POSTER_URL, payload.posterUrl)
            putExtra(KidsPlayerActivity.EXTRA_SERIES_URL, payload.seriesUrl)
            putExtra(KidsPlayerActivity.EXTRA_CONTENT_TYPE, payload.contentType)
            putExtra(KidsPlayerActivity.EXTRA_DIRECT_MP4, payload.directMp4Url)
            putExtra(KidsPlayerActivity.EXTRA_START_INDEX, payload.startIndex)
        }
        context.startActivity(intent)
    }

    fun consumePayload(): PlayerLaunchPayload? {
        val current = pendingPayload
        pendingPayload = null
        return current
    }
}
