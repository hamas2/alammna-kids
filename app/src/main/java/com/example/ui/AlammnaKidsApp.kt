package com.example.ui

import android.Manifest
import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.data.model.CartoonItem
import com.example.data.model.ContentType
import com.example.download.DownloadHelper
import com.example.player.PlayerLaunchHolder
import com.example.player.PlayerLaunchPayload
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MovieDetailScreen
import com.example.ui.screens.MoviesScreen
import com.example.ui.screens.MyListScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SeriesDetailScreen
import com.example.ui.screens.SeriesScreen
import com.example.ui.theme.BgDark
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarmAmber
import com.example.ui.viewmodel.DetailViewModel
import com.example.ui.viewmodel.MainViewModel

private enum class MainTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String,
) {
    HOME(R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home, "tab_home"),
    SERIES(R.string.nav_series, Icons.Filled.LiveTv, Icons.Outlined.LiveTv, "tab_series"),
    MOVIES(R.string.nav_movies, Icons.Filled.Movie, Icons.Outlined.Movie, "tab_movies"),
    SEARCH(R.string.nav_search, Icons.Filled.Search, Icons.Outlined.Search, "tab_search"),
    MY_LIST(R.string.nav_my_list, Icons.Filled.Bookmark, Icons.Outlined.BookmarkBorder, "tab_my_list"),
}

private sealed interface ActiveDetail {
    data class Series(val url: String, val title: String, val poster: String) : ActiveDetail
    data class Movie(val url: String, val title: String, val poster: String) : ActiveDetail
}

@Composable
fun AlammnaKidsApp(
    mainViewModel: MainViewModel = viewModel(),
    detailViewModel: DetailViewModel = viewModel(),
) {
    val context = LocalContext.current
    var currentTab by rememberSaveable { mutableStateOf(MainTab.HOME) }
    var activeDetail by remember { mutableStateOf<ActiveDetail?>(null) }

    val homeState by mainViewModel.homeState.collectAsStateWithLifecycle()
    val seriesState by mainViewModel.seriesState.collectAsStateWithLifecycle()
    val moviesState by mainViewModel.moviesState.collectAsStateWithLifecycle()
    val searchState by mainViewModel.searchState.collectAsStateWithLifecycle()
    val favorites by mainViewModel.favorites.collectAsStateWithLifecycle()
    val watchHistory by mainViewModel.watchHistory.collectAsStateWithLifecycle()
    val downloads by mainViewModel.downloads.collectAsStateWithLifecycle()

    var pendingDownloadAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        pendingDownloadAction?.invoke()
        pendingDownloadAction = null
    }

    fun runWithNotificationPermission(action: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                pendingDownloadAction = action
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        action()
    }

    val openSeriesDetail: (CartoonItem) -> Unit = { item ->
        activeDetail = ActiveDetail.Series(item.url, item.title, item.posterUrl)
    }
    val openMovieDetail: (CartoonItem) -> Unit = { item ->
        activeDetail = ActiveDetail.Movie(item.url, item.title, item.posterUrl)
    }
    val playEpisodeDirect: (CartoonItem) -> Unit = { item ->
        PlayerLaunchHolder.launch(
            context,
            PlayerLaunchPayload(
                title = item.title,
                contentUrl = item.url,
                episodeTitle = item.subtitle.ifBlank {
                    item.episodeNumber?.let { "الحلقة $it" } ?: item.title
                },
                posterUrl = item.posterUrl,
                seriesUrl = item.seriesUrl,
                contentType = ContentType.EPISODE.name,
            ),
        )
    }

    val isTvDevice = remember(context) {
        val uiMode = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        uiMode?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark),
    ) {
        val useSideRail = isTvDevice || maxWidth >= 680.dp

        val detail = activeDetail
        if (detail != null) {
            Scaffold(
                containerColor = BgDark,
                contentWindowInsets = WindowInsets.safeDrawing,
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    when (detail) {
                        is ActiveDetail.Series -> SeriesDetailScreen(
                            seriesUrl = detail.url,
                            fallbackTitle = detail.title,
                            fallbackPoster = detail.poster,
                            viewModel = detailViewModel,
                            onBack = { activeDetail = null },
                            onPlayEpisode = { series, startIndex ->
                                val ep = series.episodes.getOrNull(startIndex) ?: return@SeriesDetailScreen
                                PlayerLaunchHolder.launch(
                                    context,
                                    PlayerLaunchPayload(
                                        title = series.title,
                                        contentUrl = ep.url,
                                        episodeTitle = ep.title,
                                        posterUrl = series.posterUrl.ifBlank { detail.poster },
                                        seriesUrl = series.url,
                                        contentType = ContentType.EPISODE.name,
                                        episodes = series.episodes,
                                        startIndex = startIndex,
                                    ),
                                )
                            },
                            onDownloadEpisode = { series, ep ->
                                runWithNotificationPermission {
                                    DownloadHelper.startDownload(
                                        context = context,
                                        contentUrl = ep.url,
                                        seriesUrl = series.url,
                                        title = series.title,
                                        episodeTitle = ep.title,
                                        posterUrl = series.posterUrl.ifBlank { detail.poster },
                                    )
                                    Toast.makeText(context, "بدأ تحميل: ${ep.title}", Toast.LENGTH_SHORT).show()
                                }
                            },
                        )

                        is ActiveDetail.Movie -> MovieDetailScreen(
                            movieUrl = detail.url,
                            fallbackTitle = detail.title,
                            fallbackPoster = detail.poster,
                            viewModel = detailViewModel,
                            onBack = { activeDetail = null },
                            onPlayMovie = { movie ->
                                PlayerLaunchHolder.launch(
                                    context,
                                    PlayerLaunchPayload(
                                        title = movie.title,
                                        contentUrl = movie.url,
                                        episodeTitle = "فيلم كامل",
                                        posterUrl = movie.posterUrl.ifBlank { detail.poster },
                                        seriesUrl = null,
                                        contentType = ContentType.MOVIE.name,
                                        directMp4Url = movie.videoUrl,
                                    ),
                                )
                            },
                            onDownloadMovie = { movie ->
                                runWithNotificationPermission {
                                    DownloadHelper.startDownload(
                                        context = context,
                                        contentUrl = movie.url,
                                        seriesUrl = null,
                                        title = movie.title,
                                        episodeTitle = "فيلم كامل",
                                        posterUrl = movie.posterUrl.ifBlank { detail.poster },
                                        directMp4Url = movie.videoUrl,
                                    )
                                    Toast.makeText(context, "بدأ تحميل الفيلم", Toast.LENGTH_SHORT).show()
                                }
                            },
                        )
                    }
                }
            }
        } else if (useSideRail) {
            Scaffold(
                containerColor = BgDark,
                contentWindowInsets = WindowInsets.safeDrawing,
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    NavigationRail(
                        modifier = Modifier
                            .fillMaxHeight()
                            .widthIn(min = 84.dp),
                        containerColor = SurfaceDark,
                        contentColor = TextPrimary,
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                modifier = Modifier.testTag(tab.tag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = Color(0xFF041C2C),
                                    selectedTextColor = SkyBlue,
                                    indicatorColor = SkyBlue,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary,
                                ),
                            )
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        TabContentHost(
                            currentTab = currentTab,
                            mainViewModel = mainViewModel,
                            homeState = homeState,
                            seriesState = seriesState,
                            moviesState = moviesState,
                            searchState = searchState,
                            favorites = favorites,
                            watchHistory = watchHistory,
                            downloads = downloads,
                            onSwitchTab = { currentTab = it },
                            onOpenSeries = openSeriesDetail,
                            onOpenMovie = openMovieDetail,
                            onPlayEpisode = playEpisodeDirect,
                        )
                    }
                }
            }
        } else {
            Scaffold(
                containerColor = BgDark,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    NavigationBar(
                        containerColor = SurfaceDark,
                        tonalElevation = 6.dp,
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                modifier = Modifier.testTag(tab.tag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Color(0xFF041C2C),
                                    selectedTextColor = SkyBlue,
                                    indicatorColor = SkyBlue,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary,
                                ),
                            )
                        }
                    }
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    TabContentHost(
                        currentTab = currentTab,
                        mainViewModel = mainViewModel,
                        homeState = homeState,
                        seriesState = seriesState,
                        moviesState = moviesState,
                        searchState = searchState,
                        favorites = favorites,
                        watchHistory = watchHistory,
                        downloads = downloads,
                        onSwitchTab = { currentTab = it },
                        onOpenSeries = openSeriesDetail,
                        onOpenMovie = openMovieDetail,
                        onPlayEpisode = playEpisodeDirect,
                    )
                }
            }
        }
    }
}

@Composable
private fun TabContentHost(
    currentTab: MainTab,
    mainViewModel: MainViewModel,
    homeState: com.example.data.model.UiState<com.example.data.model.HomeFeed>,
    seriesState: com.example.ui.viewmodel.CatalogUiState,
    moviesState: com.example.ui.viewmodel.CatalogUiState,
    searchState: com.example.ui.viewmodel.SearchUiState,
    favorites: List<com.example.data.local.FavoriteEntity>,
    watchHistory: List<com.example.data.local.WatchProgressEntity>,
    downloads: List<com.example.data.local.DownloadEntity>,
    onSwitchTab: (MainTab) -> Unit,
    onOpenSeries: (CartoonItem) -> Unit,
    onOpenMovie: (CartoonItem) -> Unit,
    onPlayEpisode: (CartoonItem) -> Unit,
) {
    val context = LocalContext.current

    when (currentTab) {
        MainTab.HOME -> HomeScreen(
            homeState = homeState,
            watchHistory = watchHistory,
            onRetry = { mainViewModel.loadHome(forceRefresh = true) },
            onOpenSeries = onOpenSeries,
            onOpenMovie = onOpenMovie,
            onPlayEpisodeDirect = onPlayEpisode,
            onResumeProgress = { progress ->
                PlayerLaunchHolder.launch(
                    context,
                    PlayerLaunchPayload(
                        title = progress.title,
                        contentUrl = progress.episodeUrl,
                        episodeTitle = progress.episodeTitle,
                        posterUrl = progress.posterUrl,
                        seriesUrl = progress.seriesUrl,
                        contentType = progress.type,
                    ),
                )
            },
            onSeeAllSeries = { onSwitchTab(MainTab.SERIES) },
            onSeeAllMovies = { onSwitchTab(MainTab.MOVIES) },
        )

        MainTab.SERIES -> SeriesScreen(
            state = seriesState,
            onSelectFilter = mainViewModel::selectSeriesFilter,
            onLoadMore = mainViewModel::loadMoreSeries,
            onRetry = { mainViewModel.loadSeriesInitial(seriesState.selectedFilter, forceRefresh = true) },
            onSeriesClick = onOpenSeries,
        )

        MainTab.MOVIES -> MoviesScreen(
            state = moviesState,
            onLoadMore = mainViewModel::loadMoreMovies,
            onRetry = { mainViewModel.loadMoviesInitial(forceRefresh = true) },
            onMovieClick = onOpenMovie,
        )

        MainTab.SEARCH -> SearchScreen(
            state = searchState,
            onQueryChange = mainViewModel::onSearchQueryChanged,
            onOpenSeries = onOpenSeries,
            onOpenMovie = onOpenMovie,
            onPlayEpisode = onPlayEpisode,
        )

        MainTab.MY_LIST -> MyListScreen(
            favorites = favorites,
            watchHistory = watchHistory,
            downloads = downloads,
            onOpenSeries = onOpenSeries,
            onOpenMovie = onOpenMovie,
            onRemoveFavorite = mainViewModel::removeFavorite,
            onResumeProgress = { progress ->
                PlayerLaunchHolder.launch(
                    context,
                    PlayerLaunchPayload(
                        title = progress.title,
                        contentUrl = progress.episodeUrl,
                        episodeTitle = progress.episodeTitle,
                        posterUrl = progress.posterUrl,
                        seriesUrl = progress.seriesUrl,
                        contentType = progress.type,
                    ),
                )
            },
            onRemoveProgress = mainViewModel::removeWatchHistory,
            onPlayOfflineDownload = { dl ->
                PlayerLaunchHolder.launch(
                    context,
                    PlayerLaunchPayload(
                        title = dl.title,
                        contentUrl = dl.contentUrl,
                        episodeTitle = dl.episodeTitle,
                        posterUrl = dl.posterUrl,
                        seriesUrl = dl.seriesUrl,
                        contentType = if (dl.seriesUrl != null) ContentType.EPISODE.name else ContentType.MOVIE.name,
                    ),
                )
            },
            onDeleteDownload = mainViewModel::deleteDownload,
            onCancelDownload = mainViewModel::cancelDownload,
        )
    }
}
