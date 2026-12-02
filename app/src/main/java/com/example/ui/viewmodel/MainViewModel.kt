package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AlammnaApp
import com.example.data.local.DownloadEntity
import com.example.data.local.FavoriteEntity
import com.example.data.local.WatchProgressEntity
import com.example.data.model.AlphabetFilter
import com.example.data.model.AlphabetFilters
import com.example.data.model.CartoonItem
import com.example.data.model.ContentType
import com.example.data.model.HomeFeed
import com.example.data.model.UiState
import com.example.data.parser.ArabicToonsParser
import com.example.data.repository.CartoonRepository
import com.example.download.DownloadHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CatalogUiState(
    val items: List<CartoonItem> = emptyList(),
    val selectedFilter: AlphabetFilter = AlphabetFilters.ALL,
    val currentPage: Int = 1,
    val hasMore: Boolean = true,
    val isLoadingInitial: Boolean = true,
    val isLoadingMore: Boolean = false,
    val error: String? = null,
)

data class SearchUiState(
    val query: String = "",
    val results: List<CartoonItem> = emptyList(),
    val isSearching: Boolean = false,
    val hasSearched: Boolean = false,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as AlammnaApp
    private val dao = app.database.alammnaDao()

    private val _homeState = MutableStateFlow<UiState<HomeFeed>>(UiState.Loading)
    val homeState: StateFlow<UiState<HomeFeed>> = _homeState.asStateFlow()

    private val _seriesState = MutableStateFlow(CatalogUiState())
    val seriesState: StateFlow<CatalogUiState> = _seriesState.asStateFlow()

    private val _moviesState = MutableStateFlow(CatalogUiState())
    val moviesState: StateFlow<CatalogUiState> = _moviesState.asStateFlow()

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    val favorites: StateFlow<List<FavoriteEntity>> = dao.observeFavorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val watchHistory: StateFlow<List<WatchProgressEntity>> = app.watchResumeManager.observeHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val downloads: StateFlow<List<DownloadEntity>> = dao.observeDownloads()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var searchJob: Job? = null

    init {
        loadHome()
        loadSeriesInitial(AlphabetFilters.ALL)
        loadMoviesInitial()
    }

    fun loadHome(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            if (_homeState.value !is UiState.Success || forceRefresh) {
                _homeState.value = UiState.Loading
            }
            try {
                val feed = CartoonRepository.getHomeFeed(forceRefresh)
                _homeState.value = UiState.Success(feed)
            } catch (e: Exception) {
                _homeState.value = UiState.Error(e.message ?: "تعذر تحميل الصفحة الرئيسية")
            }
        }
    }

    fun selectSeriesFilter(filter: AlphabetFilter) {
        if (filter == _seriesState.value.selectedFilter && _seriesState.value.items.isNotEmpty()) return
        loadSeriesInitial(filter)
    }

    fun loadSeriesInitial(filter: AlphabetFilter = _seriesState.value.selectedFilter, forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _seriesState.update {
                it.copy(
                    selectedFilter = filter,
                    items = if (forceRefresh) it.items else emptyList(),
                    currentPage = 1,
                    hasMore = true,
                    isLoadingInitial = true,
                    isLoadingMore = false,
                    error = null,
                )
            }
            try {
                val res = CartoonRepository.getSeriesPage(1, filter.path, forceRefresh)
                _seriesState.update {
                    it.copy(
                        items = res.items,
                        currentPage = 1,
                        hasMore = res.hasMore,
                        isLoadingInitial = false,
                        error = null,
                    )
                }
            } catch (e: Exception) {
                _seriesState.update {
                    it.copy(
                        isLoadingInitial = false,
                        error = e.message ?: "تعذر تحميل المسلسلات",
                    )
                }
            }
        }
    }

    fun loadMoreSeries() {
        val current = _seriesState.value
        if (current.isLoadingInitial || current.isLoadingMore || !current.hasMore) return
        val nextPage = current.currentPage + 1
        viewModelScope.launch {
            _seriesState.update { it.copy(isLoadingMore = true) }
            try {
                val res = CartoonRepository.getSeriesPage(nextPage, current.selectedFilter.path)
                val merged = ArabicToonsParser.deduplicateItems(current.items + res.items)
                _seriesState.update {
                    it.copy(
                        items = merged,
                        currentPage = nextPage,
                        hasMore = res.hasMore && merged.size > current.items.size,
                        isLoadingMore = false,
                    )
                }
            } catch (_: Exception) {
                _seriesState.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    fun loadMoviesInitial(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _moviesState.update {
                it.copy(
                    items = if (forceRefresh) it.items else emptyList(),
                    currentPage = 1,
                    hasMore = true,
                    isLoadingInitial = true,
                    isLoadingMore = false,
                    error = null,
                )
            }
            try {
                val res = CartoonRepository.getMoviesPage(1, forceRefresh)
                _moviesState.update {
                    it.copy(
                        items = res.items,
                        currentPage = 1,
                        hasMore = res.hasMore,
                        isLoadingInitial = false,
                        error = null,
                    )
                }
            } catch (e: Exception) {
                _moviesState.update {
                    it.copy(
                        isLoadingInitial = false,
                        error = e.message ?: "تعذر تحميل الأفلام",
                    )
                }
            }
        }
    }

    fun loadMoreMovies() {
        val current = _moviesState.value
        if (current.isLoadingInitial || current.isLoadingMore || !current.hasMore) return
        val nextPage = current.currentPage + 1
        viewModelScope.launch {
            _moviesState.update { it.copy(isLoadingMore = true) }
            try {
                val res = CartoonRepository.getMoviesPage(nextPage)
                val merged = ArabicToonsParser.deduplicateItems(current.items + res.items)
                _moviesState.update {
                    it.copy(
                        items = merged,
                        currentPage = nextPage,
                        hasMore = res.hasMore && merged.size > current.items.size,
                        isLoadingMore = false,
                    )
                }
            } catch (_: Exception) {
                _moviesState.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        val localInstant = CartoonRepository.getInstantLocalSearch(query)
        _searchState.update {
            it.copy(
                query = query,
                results = if (query.isBlank()) emptyList() else localInstant,
                isSearching = query.isNotBlank(),
                hasSearched = query.isNotBlank(),
            )
        }
        searchJob?.cancel()
        if (query.isBlank()) return

        searchJob = viewModelScope.launch {
            delay(320L)
            try {
                val combined = CartoonRepository.search(query)
                _searchState.update {
                    if (it.query == query) {
                        it.copy(results = combined, isSearching = false, hasSearched = true)
                    } else {
                        it
                    }
                }
            } catch (_: Exception) {
                _searchState.update { it.copy(isSearching = false) }
            }
        }
    }

    fun observeIsFavorite(url: String): Flow<Boolean> {
        return dao.observeIsFavorite(ArabicToonsParser.canonicalKey(url))
    }

    fun toggleFavorite(title: String, url: String, posterUrl: String, type: ContentType) {
        val key = ArabicToonsParser.canonicalKey(url)
        viewModelScope.launch {
            val exists = favorites.value.any { it.contentKey == key }
            if (exists) {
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

    fun removeFavorite(contentKey: String) {
        viewModelScope.launch { dao.deleteFavorite(contentKey) }
    }

    fun removeWatchHistory(episodeUrl: String) {
        viewModelScope.launch { app.watchResumeManager.removeProgress(episodeUrl) }
    }

    fun deleteDownload(download: DownloadEntity) {
        viewModelScope.launch { DownloadHelper.deleteOfflineFile(app, download) }
    }

    fun cancelDownload(contentKey: String) {
        DownloadHelper.cancelDownload(app, contentKey)
    }
}
