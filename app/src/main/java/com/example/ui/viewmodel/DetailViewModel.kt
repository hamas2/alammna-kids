package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AlammnaApp
import com.example.data.local.DownloadEntity
import com.example.data.local.FavoriteEntity
import com.example.data.model.ContentType
import com.example.data.model.MovieDetail
import com.example.data.model.SeriesDetail
import com.example.data.model.UiState
import com.example.data.parser.ArabicToonsParser
import com.example.data.repository.CartoonRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class DetailViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as AlammnaApp
    private val dao = app.database.alammnaDao()

    private val _seriesState = MutableStateFlow<UiState<SeriesDetail>>(UiState.Loading)
    val seriesState: StateFlow<UiState<SeriesDetail>> = _seriesState.asStateFlow()

    private val _movieState = MutableStateFlow<UiState<MovieDetail>>(UiState.Loading)
    val movieState: StateFlow<UiState<MovieDetail>> = _movieState.asStateFlow()

    private val _resumeEpisodeUrl = MutableStateFlow<String?>(null)
    val resumeEpisodeUrl: StateFlow<String?> = _resumeEpisodeUrl.asStateFlow()

    fun loadSeries(seriesUrl: String, forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _seriesState.value = UiState.Loading
            try {
                val normalized = ArabicToonsParser.normalizeUrl(seriesUrl)
                val detail = CartoonRepository.getSeriesDetail(normalized, forceRefresh)
                _seriesState.value = UiState.Success(detail)
                val latestProgress = app.watchResumeManager.getLatestSeriesProgress(normalized)
                _resumeEpisodeUrl.value = latestProgress?.episodeUrl
                latestProgress?.episodeUrl?.let { CartoonRepository.prefetchVideoUrl(it) }
            } catch (e: Exception) {
                _seriesState.value = UiState.Error(e.message ?: "تعذر تحميل تفاصيل المسلسل")
            }
        }
    }

    fun loadMovie(movieUrl: String, forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _movieState.value = UiState.Loading
            try {
                val detail = CartoonRepository.getMovieDetail(movieUrl, forceRefresh)
                _movieState.value = UiState.Success(detail)
            } catch (e: Exception) {
                _movieState.value = UiState.Error(e.message ?: "تعذر تحميل تفاصيل الفيلم")
            }
        }
    }

    fun observeIsFavorite(url: String): Flow<Boolean> {
        return dao.observeIsFavorite(ArabicToonsParser.canonicalKey(url))
    }

    fun observeDownload(url: String): Flow<DownloadEntity?> {
        return dao.observeDownloadByKey(ArabicToonsParser.canonicalKey(url))
    }

    fun observeAllDownloads(): Flow<List<DownloadEntity>> = dao.observeDownloads()

    fun toggleFavorite(title: String, url: String, posterUrl: String, type: ContentType) {
        val key = ArabicToonsParser.canonicalKey(url)
        viewModelScope.launch {
            val isFav = dao.observeIsFavorite(key).first()
            if (isFav) {
                dao.deleteFavorite(key)
            } else {
                dao.insertFavorite(
                    FavoriteEntity(
                        contentKey = key,
                        title = title,
                        url = ArabicToonsParser.normalizeUrl(url),
                        posterUrl = posterUrl,
                        type = type.name,
                    )
                )
            }
        }
    }
}
