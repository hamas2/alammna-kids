package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.DownloadEntity
import com.example.data.local.DownloadStatus
import com.example.data.local.FavoriteEntity
import com.example.data.local.WatchProgressEntity
import com.example.data.model.CartoonItem
import com.example.data.model.ContentType
import com.example.ui.components.CartoonPosterCard
import com.example.ui.components.EmptyArtworkState
import com.example.ui.components.SectionHeader
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BgDark
import com.example.ui.theme.EmeraldGreen
import com.example.ui.theme.ProgressTrack
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarmAmber
import com.example.ui.viewmodel.SearchUiState

@Composable
fun SearchScreen(
    state: SearchUiState,
    onQueryChange: (String) -> Unit,
    onOpenSeries: (CartoonItem) -> Unit,
    onOpenMovie: (CartoonItem) -> Unit,
    onPlayEpisode: (CartoonItem) -> Unit,
) {
    var selectedTypeFilter by remember { mutableIntStateOf(0) } // 0=All, 1=Series, 2=Movies
    val filteredResults = remember(state.results, selectedTypeFilter) {
        when (selectedTypeFilter) {
            1 -> state.results.filter { it.type == ContentType.SERIES }
            2 -> state.results.filter { it.type == ContentType.MOVIE }
            else -> state.results
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark),
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        SectionHeader(
            title = stringResource(R.string.nav_search),
            accentColor = SkyBlue,
        )

        OutlinedTextField(
            value = state.query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("search_input"),
            placeholder = {
                Text(
                    text = stringResource(R.string.search_hint),
                    color = TextSecondary,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = SkyBlue,
                )
            },
            trailingIcon = {
                if (state.query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "مسح البحث",
                            tint = TextSecondary,
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = SkyBlue,
                unfocusedBorderColor = SurfaceBorder,
                focusedContainerColor = SurfaceDark,
                unfocusedContainerColor = SurfaceDark,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                cursorColor = SkyBlue,
            ),
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val labels = listOf("الكل", "المسلسلات", "الأفلام")
            items(labels.size) { index ->
                FilterChip(
                    selected = selectedTypeFilter == index,
                    onClick = { selectedTypeFilter = index },
                    label = { Text(labels[index]) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SkyBlue,
                        selectedLabelColor = Color(0xFF041C2C),
                        containerColor = SurfaceDark,
                        labelColor = TextPrimary,
                    ),
                )
            }
        }

        if (state.isSearching && filteredResults.isEmpty()) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                color = SkyBlue,
                trackColor = ProgressTrack,
            )
        }

        when {
            !state.hasSearched && state.query.isBlank() -> {
                EmptyArtworkState(message = stringResource(R.string.empty_search))
            }

            !state.isSearching && filteredResults.isEmpty() -> {
                EmptyArtworkState(message = stringResource(R.string.no_results))
            }

            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 136.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(filteredResults, key = { it.id }) { item ->
                        CartoonPosterCard(
                            item = item,
                            onClick = {
                                when (item.type) {
                                    ContentType.MOVIE -> onOpenMovie(item)
                                    ContentType.EPISODE -> onPlayEpisode(item)
                                    ContentType.SERIES -> onOpenSeries(item)
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MyListScreen(
    favorites: List<FavoriteEntity>,
    watchHistory: List<WatchProgressEntity>,
    downloads: List<DownloadEntity>,
    onOpenSeries: (CartoonItem) -> Unit,
    onOpenMovie: (CartoonItem) -> Unit,
    onRemoveFavorite: (String) -> Unit,
    onResumeProgress: (WatchProgressEntity) -> Unit,
    onRemoveProgress: (String) -> Unit,
    onPlayOfflineDownload: (DownloadEntity) -> Unit,
    onDeleteDownload: (DownloadEntity) -> Unit,
    onCancelDownload: (String) -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        "المفضلة (${favorites.size})",
        "متابعة (${watchHistory.size})",
        "التنزيلات (${downloads.size})",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark),
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        SectionHeader(
            title = stringResource(R.string.nav_my_list),
            accentColor = WarmAmber,
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(tabs.size) { idx ->
                val selected = selectedTab == idx
                var focused by remember { mutableStateOf(false) }
                Surface(
                    modifier = Modifier
                        .height(48.dp)
                        .onFocusChanged { focused = it.isFocused }
                        .focusable()
                        .clickable { selectedTab = idx }
                        .testTag("mylist_tab_$idx"),
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) SkyBlue else SurfaceDark,
                    border = BorderStroke(
                        width = if (focused) 2.dp else 1.dp,
                        color = if (focused) WarmAmber else SurfaceBorder,
                    ),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = tabs[idx],
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) Color(0xFF041C2C) else TextPrimary,
                        )
                    }
                }
            }
        }

        when (selectedTab) {
            0 -> {
                if (favorites.isEmpty()) {
                    EmptyArtworkState(message = stringResource(R.string.empty_favorites))
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 140.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(favorites, key = { it.contentKey }) { fav ->
                            val type = if (fav.type == ContentType.MOVIE.name) {
                                ContentType.MOVIE
                            } else {
                                ContentType.SERIES
                            }
                            val item = CartoonItem(
                                id = fav.contentKey,
                                title = fav.title,
                                url = fav.url,
                                posterUrl = fav.posterUrl,
                                type = type,
                            )
                            Box {
                                CartoonPosterCard(
                                    item = item,
                                    onClick = {
                                        if (type == ContentType.MOVIE) onOpenMovie(item) else onOpenSeries(item)
                                    },
                                )
                                IconButton(
                                    onClick = { onRemoveFavorite(fav.contentKey) },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xAA0D1117)),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Favorite,
                                        contentDescription = "إزالة من المفضلة",
                                        tint = AlertRed,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                if (watchHistory.isEmpty()) {
                    EmptyArtworkState(message = "لم تشاهد أي حلقة أو فيلم بعد!")
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(watchHistory, key = { it.episodeKey }) { item ->
                            WatchHistoryRowCard(
                                item = item,
                                onPlay = { onResumeProgress(item) },
                                onRemove = { onRemoveProgress(item.episodeUrl) },
                            )
                        }
                    }
                }
            }

            2 -> {
                if (downloads.isEmpty()) {
                    EmptyArtworkState(message = stringResource(R.string.empty_downloads))
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(downloads, key = { it.contentKey }) { dl ->
                            OfflineDownloadRowCard(
                                item = dl,
                                onPlay = { onPlayOfflineDownload(dl) },
                                onDelete = { onDeleteDownload(dl) },
                                onCancel = { onCancelDownload(dl.contentKey) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WatchHistoryRowCard(
    item: WatchProgressEntity,
    onPlay: () -> Unit,
    onRemove: () -> Unit,
) {
    val progress = if (item.durationMs > 0L) {
        (item.positionMs.toFloat() / item.durationMs.toFloat()).coerceIn(0.03f, 1f)
    } else {
        0.1f
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .focusable()
            .clickable(onClick = onPlay),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        border = BorderStroke(1.dp, SurfaceBorder),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                model = item.posterUrl,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                placeholder = painterResource(R.drawable.img_kids_cinema_hero),
                error = painterResource(R.drawable.img_kids_cinema_hero),
                modifier = Modifier
                    .size(width = 76.dp, height = 96.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(SurfaceElevated),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.episodeTitle.isNotBlank()) {
                    Text(
                        text = item.episodeTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SkyBlue,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = SkyBlue,
                    trackColor = ProgressTrack,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = formatDurationArabic(item.positionMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                    )
                }
            }
            IconButton(onClick = onPlay) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "استكمال المشاهدة",
                    tint = SkyBlue,
                )
            }
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "إزالة من السجل",
                    tint = TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun OfflineDownloadRowCard(
    item: DownloadEntity,
    onPlay: () -> Unit,
    onDelete: () -> Unit,
    onCancel: () -> Unit,
) {
    val isReady = item.status == DownloadStatus.COMPLETED
    val isDownloading = item.status == DownloadStatus.DOWNLOADING || item.status == DownloadStatus.QUEUED

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .focusable()
            .clickable(enabled = isReady, onClick = onPlay),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        border = BorderStroke(1.dp, if (isReady) EmeraldGreen.copy(alpha = 0.5f) else SurfaceBorder),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                model = item.posterUrl,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                placeholder = painterResource(R.drawable.img_kids_cinema_hero),
                error = painterResource(R.drawable.img_kids_cinema_hero),
                modifier = Modifier
                    .size(width = 76.dp, height = 96.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(SurfaceElevated),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.episodeTitle.isNotBlank()) {
                    Text(
                        text = item.episodeTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SkyBlue,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                when {
                    isReady -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.DownloadDone,
                                contentDescription = null,
                                tint = EmeraldGreen,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.downloaded_ready),
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldGreen,
                            )
                        }
                    }

                    isDownloading -> {
                        LinearProgressIndicator(
                            progress = { (item.progressPercent / 100f).coerceIn(0.02f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = WarmAmber,
                            trackColor = ProgressTrack,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.downloading_progress, item.progressPercent),
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmAmber,
                        )
                    }

                    else -> {
                        Text(
                            text = "تعذر التحميل - يمكنك الحذف والمحاولة مجدداً",
                            style = MaterialTheme.typography.labelSmall,
                            color = AlertRed,
                        )
                    }
                }
            }

            if (isReady) {
                IconButton(onClick = onPlay) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "تشغيل أوفلاين",
                        tint = SkyBlue,
                    )
                }
            }

            if (isDownloading) {
                IconButton(onClick = onCancel) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "إلغاء التحميل",
                        tint = AlertRed,
                    )
                }
            } else {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "حذف الملف",
                        tint = TextSecondary,
                    )
                }
            }
        }
    }
}

private fun formatDurationArabic(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format("%02d:%02d", minutes, seconds)
}
