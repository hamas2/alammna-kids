package com.example.data.model

import androidx.compose.runtime.Immutable

enum class ContentType {
    SERIES,
    MOVIE,
    EPISODE,
}

@Immutable
data class CartoonItem(
    val id: String,
    val title: String,
    val url: String,
    val posterUrl: String,
    val backdropUrl: String = posterUrl,
    val type: ContentType,
    val subtitle: String = "",
    val episodeNumber: Int? = null,
    val seriesUrl: String? = null,
)

@Immutable
data class HomeFeed(
    val heroItems: List<CartoonItem>,
    val newEpisodes: List<CartoonItem>,
    val newSeries: List<CartoonItem>,
    val newMovies: List<CartoonItem>,
)

@Immutable
data class EpisodeItem(
    val id: String,
    val numberLabel: String,
    val title: String,
    val url: String,
    val thumbnailUrl: String = "",
    val episodeIndex: Int = 0,
)

@Immutable
data class SeriesDetail(
    val title: String,
    val url: String,
    val posterUrl: String,
    val story: String,
    val episodesCountLabel: String,
    val episodes: List<EpisodeItem>,
    val genres: List<String> = emptyList(),
)

@Immutable
data class MovieDetail(
    val title: String,
    val url: String,
    val posterUrl: String,
    val story: String,
    val videoUrl: String? = null,
    val genres: List<String> = emptyList(),
)

@Immutable
data class PagedResult(
    val items: List<CartoonItem>,
    val page: Int,
    val hasMore: Boolean,
)

@Immutable
data class AlphabetFilter(
    val id: String,
    val label: String,
    val path: String,
)

object AlphabetFilters {
    val ALL = AlphabetFilter(id = "all", label = "الكل", path = "all-tri.html")

    private val letters = listOf(
        "ا", "ب", "ت", "ث", "ج", "ح", "خ", "د", "ذ", "ر",
        "ز", "س", "ش", "ص", "ض", "ط", "ظ", "ع", "غ", "ف",
        "ق", "ك", "ل", "م", "ن", "ه", "و",
    )

    val items: List<AlphabetFilter> = buildList {
        add(ALL)
        letters.forEachIndexed { index, letter ->
            add(
                AlphabetFilter(
                    id = "tri_$index",
                    label = letter,
                    path = "$index-tri.html",
                )
            )
        }
        add(
            AlphabetFilter(
                id = "tri_27",
                label = "ي",
                path = "26-tri.html",
            )
        )
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
