package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.DownloadEntity
import com.example.data.local.DownloadStatus
import com.example.data.model.ContentType
import com.example.data.model.EpisodeItem
import com.example.data.model.MovieDetail
import com.example.data.model.SeriesDetail
import com.example.data.model.UiState
import com.example.data.parser.ArabicToonsParser
import com.example.ui.components.ErrorStateView
import com.example.ui.components.HomeSkeletonLoader
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BgDark
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarmAmber
import com.example.ui.viewmodel.DetailViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SeriesDetailScreen(
    seriesUrl: String,
    fallbackTitle: String,
    fallbackPoster: String,
    viewModel: DetailViewModel,
    onBack: () -> Unit,
    onPlayEpisode: (SeriesDetail, Int) -> Unit,
    onDownloadEpisode: (SeriesDetail, EpisodeItem) -> Unit,
) {
    BackHandler(onBack = onBack)

    LaunchedEffect(seriesUrl) {
        viewModel.loadSeries(seriesUrl)
    }

    val state by viewModel.seriesState.collectAsStateWithLifecycle()
    val isFavorite by viewModel.observeIsFavorite(seriesUrl).collectAsStateWithLifecycle(initialValue = false)
    val resumeUrl by viewModel.resumeEpisodeUrl.collectAsStateWithLifecycle()
    val downloads by viewModel.observeAllDownloads().collectAsStateWithLifecycle(initialValue = emptyList())
    val downloadMap = remember(downloads) {
        downloads.associateBy { it.contentKey }
    }

    when (val current = state) {
        is UiState.Loading -> HomeSkeletonLoader()
        is UiState.Error -> {
            Column(modifier = Modifier.fillMaxSize().background(BgDark)) {
                DetailTopBar(title = fallbackTitle, onBack = onBack)
                ErrorStateView(
                    message = current.message,
                    onRetry = { viewModel.loadSeries(seriesUrl, forceRefresh = true) },
                )
            }
        }

        is UiState.Success -> {
            val detail = current.data
            val displayPoster = detail.posterUrl.ifBlank { fallbackPoster }
            val resumeIndex = remember(detail.episodes, resumeUrl) {
                if (resumeUrl.isNullOrBlank()) 0
                else detail.episodes.indexOfFirst {
                    ArabicToonsParser.canonicalKey(it.url) == ArabicToonsParser.canonicalKey(resumeUrl!!)
                }.takeIf { it >= 0 } ?: 0
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(BgDark),
                contentPadding = PaddingValues(bottom = 28.dp),
            ) {
                item {
                    DetailHeaderBanner(
                        title = detail.title.ifBlank { fallbackTitle },
                        posterUrl = displayPoster,
                        badgeText = detail.episodesCountLabel,
                        genres = detail.genres,
                        isFavorite = isFavorite,
                        onBack = onBack,
                        onToggleFavorite = {
                            viewModel.toggleFavorite(
                                title = detail.title.ifBlank { fallbackTitle },
                                url = detail.url,
                                posterUrl = displayPoster,
                                type = ContentType.SERIES,
                            )
                        },
                    )
                }

                item {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        if (detail.episodes.isNotEmpty()) {
                            Button(
                                onClick = { onPlayEpisode(detail, resumeIndex) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("play_series_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SkyBlue,
                                    contentColor = Color(0xFF041C2C),
                                ),
                            ) {
                                Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (!resumeUrl.isNullOrBlank()) {
                                        "متابعة المشاهدة (${detail.episodes[resumeIndex].numberLabel})"
                                    } else {
                                        "شاهد الحلقة الأولى"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                        }

                        Text(
                            text = "القصة",
                            style = MaterialTheme.typography.titleMedium,
                            color = WarmAmber,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = detail.story,
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextSecondary,
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Text(
                            text = "قائمة الحلقات (${detail.episodes.size})",
                            style = MaterialTheme.typography.titleLarge,
                            color = SkyBlue,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }

                itemsIndexed(detail.episodes, key = { _, ep -> ep.id }) { idx, ep ->
                    val dl = downloadMap[ArabicToonsParser.canonicalKey(ep.url)]
                    val isResume = idx == resumeIndex && !resumeUrl.isNullOrBlank()
                    EpisodeRowCard(
                        episode = ep,
                        isHighlighted = isResume,
                        download = dl,
                        onPlay = { onPlayEpisode(detail, idx) },
                        onDownload = { onDownloadEpisode(detail, ep) },
                    )
                }
            }
        }
    }
}

@Composable
fun MovieDetailScreen(
    movieUrl: String,
    fallbackTitle: String,
    fallbackPoster: String,
    viewModel: DetailViewModel,
    onBack: () -> Unit,
    onPlayMovie: (MovieDetail) -> Unit,
    onDownloadMovie: (MovieDetail) -> Unit,
) {
    BackHandler(onBack = onBack)

    LaunchedEffect(movieUrl) {
        viewModel.loadMovie(movieUrl)
    }

    val state by viewModel.movieState.collectAsStateWithLifecycle()
    val isFavorite by viewModel.observeIsFavorite(movieUrl).collectAsStateWithLifecycle(initialValue = false)
    val download by viewModel.observeDownload(movieUrl).collectAsStateWithLifecycle(initialValue = null)

    when (val current = state) {
        is UiState.Loading -> HomeSkeletonLoader()
        is UiState.Error -> {
            Column(modifier = Modifier.fillMaxSize().background(BgDark)) {
                DetailTopBar(title = fallbackTitle, onBack = onBack)
                ErrorStateView(
                    message = current.message,
                    onRetry = { viewModel.loadMovie(movieUrl, forceRefresh = true) },
                )
            }
        }

        is UiState.Success -> {
            val detail = current.data
            val displayPoster = detail.posterUrl.ifBlank { fallbackPoster }
            val isDownloaded = download?.status == DownloadStatus.COMPLETED
            val isDownloading = download?.status == DownloadStatus.DOWNLOADING ||
                download?.status == DownloadStatus.QUEUED

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(BgDark)
                    .verticalScroll(rememberScrollState()),
            ) {
                DetailHeaderBanner(
                    title = detail.title.ifBlank { fallbackTitle },
                    posterUrl = displayPoster,
                    badgeText = if (isDownloaded) "جاهز أوفلاين" else "فيلم كرتون",
                    genres = detail.genres,
                    isFavorite = isFavorite,
                    onBack = onBack,
                    onToggleFavorite = {
                        viewModel.toggleFavorite(
                            title = detail.title.ifBlank { fallbackTitle },
                            url = detail.url,
                            posterUrl = displayPoster,
                            type = ContentType.MOVIE,
                        )
                    },
                )

                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Button(
                        onClick = { onPlayMovie(detail) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("play_movie_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SkyBlue,
                            contentColor = Color(0xFF041C2C),
                        ),
                    ) {
                        Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isDownloaded) "تشغيل أوفلاين" else "تشغيل فوري",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    OutlinedButton(
                        onClick = { if (!isDownloaded && !isDownloading) onDownloadMovie(detail) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("download_movie_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.5.dp,
                            if (isDownloaded) EmeraldGreen else WarmAmber,
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = if (isDownloaded) EmeraldGreen else WarmAmber,
                        ),
                    ) {
                        Icon(
                            imageVector = if (isDownloaded) Icons.Default.DownloadDone else Icons.Default.Download,
                            contentDescription = null,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when {
                                isDownloaded -> stringResource(R.string.downloaded_ready)
                                isDownloading -> stringResource(
                                    R.string.downloading_progress,
                                    download?.progressPercent ?: 0,
                                )
                                else -> stringResource(R.string.download_offline)
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "قصة الفيلم",
                        style = MaterialTheme.typography.titleMedium,
                        color = WarmAmber,
                    )
                    Text(
                        text = detail.story,
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary,
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailTopBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "رجوع",
                tint = TextPrimary,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailHeaderBanner(
    title: String,
    posterUrl: String,
    badgeText: String,
    genres: List<String>,
    isFavorite: Boolean,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(290.dp),
    ) {
        AsyncImage(
            model = posterUrl,
            contentDescription = title,
            contentScale = ContentScale.Crop,
            placeholder = painterResource(R.drawable.img_kids_cinema_hero),
            error = painterResource(R.drawable.img_kids_cinema_hero),
            modifier = Modifier.fillMaxSize(),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x880D1117),
                            Color(0x550D1117),
                            BgDark,
                        )
                    )
                ),
        )

        // Top actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color(0xAA0D1117))
                    .testTag("detail_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "رجوع",
                    tint = TextPrimary,
                )
            }

            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color(0xAA0D1117))
                    .testTag("detail_favorite_button"),
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = if (isFavorite) "إزالة من المفضلة" else "إضافة للمفضلة",
                    tint = if (isFavorite) AlertRed else WarmAmber,
                )
            }
        }

        // Bottom Poster + Title + Chips
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            AsyncImage(
                model = posterUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                placeholder = painterResource(R.drawable.img_kids_cinema_hero),
                error = painterResource(R.drawable.img_kids_cinema_hero),
                modifier = Modifier
                    .size(width = 104.dp, height = 148.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceElevated),
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = WarmAmber,
                ) {
                    Text(
                        text = badgeText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF221400),
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (genres.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        genres.take(3).forEach { g ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = SurfaceElevated,
                                border = BorderStroke(1.dp, SurfaceBorder),
                            ) {
                                Text(
                                    text = g,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SkyBlue,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EpisodeRowCard(
    episode: EpisodeItem,
    isHighlighted: Boolean,
    download: DownloadEntity?,
    onPlay: () -> Unit,
    onDownload: () -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    val isReady = download?.status == DownloadStatus.COMPLETED
    val isDownloading = download?.status == DownloadStatus.DOWNLOADING ||
        download?.status == DownloadStatus.QUEUED

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp)
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .clickable(onClick = onPlay),
        shape = RoundedCornerShape(14.dp),
        color = if (isHighlighted) Color(0x2238BDF8) else SurfaceDark,
        border = BorderStroke(
            width = if (isFocused || isHighlighted) 1.5.dp else 1.dp,
            color = when {
                isFocused -> WarmAmber
                isHighlighted -> SkyBlue
                else -> SurfaceBorder
            },
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(SkyBlue.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = SkyBlue,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = episode.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (isReady) "جاهزة للمشاهدة بدون إنترنت" else episode.numberLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isReady) EmeraldGreen else TextSecondary,
                )
            }

            if (isDownloading) {
                CircularProgressIndicator(
                    progress = { (download?.progressPercent ?: 0) / 100f },
                    modifier = Modifier.size(28.dp),
                    color = WarmAmber,
                    strokeWidth = 3.dp,
                )
            } else {
                IconButton(
                    onClick = { if (!isReady) onDownload() else onPlay() },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = if (isReady) Icons.Default.DownloadDone else Icons.Default.Download,
                        contentDescription = "تحميل الحلقة",
                        tint = if (isReady) EmeraldGreen else WarmAmber,
                    )
                }
            }
        }
    }
}
