package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.WatchProgressEntity
import com.example.data.model.CartoonItem
import com.example.data.model.ContentType
import com.example.data.model.HomeFeed
import com.example.data.model.UiState
import com.example.ui.components.CartoonPosterCard
import com.example.ui.components.ErrorStateView
import com.example.ui.components.HomeSkeletonLoader
import com.example.ui.components.SectionHeader
import com.example.ui.theme.BgDark
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarmAmber
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    homeState: UiState<HomeFeed>,
    watchHistory: List<WatchProgressEntity>,
    onRetry: () -> Unit,
    onOpenSeries: (CartoonItem) -> Unit,
    onOpenMovie: (CartoonItem) -> Unit,
    onPlayEpisodeDirect: (CartoonItem) -> Unit,
    onResumeProgress: (WatchProgressEntity) -> Unit,
    onSeeAllSeries: () -> Unit,
    onSeeAllMovies: () -> Unit,
) {
    when (homeState) {
        is UiState.Loading -> HomeSkeletonLoader()
        is UiState.Error -> ErrorStateView(message = homeState.message, onRetry = onRetry)
        is UiState.Success -> {
            val feed = homeState.data
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(BgDark),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Brand Top Strip
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(R.drawable.alammna_kids_icon_fg),
                                contentDescription = stringResource(R.string.app_name),
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = SkyBlue,
                                )
                                Text(
                                    text = "كرتون وأنمي عربي آمن للأطفال",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                )
                            }
                        }

                        IconButton(
                            onClick = onRetry,
                            modifier = Modifier.testTag("home_refresh_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "تحديث",
                                tint = TextSecondary,
                            )
                        }
                    }
                }

                // 1. Hero Slider Carousel
                if (feed.heroItems.isNotEmpty()) {
                    item {
                        HeroCarouselSection(
                            items = feed.heroItems,
                            onItemClick = { item ->
                                when (item.type) {
                                    ContentType.MOVIE -> onOpenMovie(item)
                                    ContentType.EPISODE -> onPlayEpisodeDirect(item)
                                    ContentType.SERIES -> onOpenSeries(item)
                                }
                            },
                        )
                    }
                }

                // 2. Continue Watching (if any)
                if (watchHistory.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = stringResource(R.string.continue_watching),
                            accentColor = WarmAmber,
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(watchHistory.take(12), key = { it.episodeKey }) { progress ->
                                val fraction = if (progress.durationMs > 0L) {
                                    (progress.positionMs.toFloat() / progress.durationMs.toFloat())
                                } else {
                                    0.15f
                                }
                                CartoonPosterCard(
                                    item = CartoonItem(
                                        id = progress.episodeKey,
                                        title = progress.title,
                                        url = progress.episodeUrl,
                                        posterUrl = progress.posterUrl,
                                        type = ContentType.EPISODE,
                                        subtitle = progress.episodeTitle,
                                    ),
                                    badgeText = progress.episodeTitle.ifBlank { "متابعة" },
                                    progressFraction = fraction,
                                    onClick = { onResumeProgress(progress) },
                                    modifier = Modifier.width(142.dp),
                                )
                            }
                        }
                    }
                }

                // 3. New Episodes Slider
                if (feed.newEpisodes.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = stringResource(R.string.new_episodes),
                            accentColor = SkyBlue,
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(feed.newEpisodes, key = { it.id }) { ep ->
                                CartoonPosterCard(
                                    item = ep,
                                    onClick = { onPlayEpisodeDirect(ep) },
                                    modifier = Modifier.width(142.dp),
                                )
                            }
                        }
                    }
                }

                // 4. New Series Slider
                if (feed.newSeries.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = stringResource(R.string.new_series),
                            accentColor = WarmAmber,
                            trailingActionLabel = "عرض الكل",
                            onTrailingClick = onSeeAllSeries,
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(feed.newSeries, key = { it.id }) { series ->
                                CartoonPosterCard(
                                    item = series,
                                    onClick = { onOpenSeries(series) },
                                    modifier = Modifier.width(142.dp),
                                )
                            }
                        }
                    }
                }

                // 5. New Movies Slider
                if (feed.newMovies.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = stringResource(R.string.new_movies),
                            accentColor = SkyBlue,
                            trailingActionLabel = "عرض الكل",
                            onTrailingClick = onSeeAllMovies,
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(feed.newMovies, key = { it.id }) { movie ->
                                CartoonPosterCard(
                                    item = movie,
                                    onClick = { onOpenMovie(movie) },
                                    modifier = Modifier.width(142.dp),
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
private fun HeroCarouselSection(
    items: List<CartoonItem>,
    onItemClick: (CartoonItem) -> Unit,
) {
    val pagerState = rememberPagerState(pageCount = { items.size })

    LaunchedEffect(items.size) {
        if (items.size > 1) {
            while (true) {
                delay(5_500L)
                val next = (pagerState.currentPage + 1) % items.size
                pagerState.animateScrollToPage(next)
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth(),
        ) { page ->
            val item = items[page]
            var isFocused by remember { mutableStateOf(false) }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(236.dp)
                    .onFocusChanged { isFocused = it.isFocused }
                    .focusable()
                    .clickable { onItemClick(item) },
                shape = RoundedCornerShape(18.dp),
                color = SurfaceDark,
                border = BorderStroke(
                    width = if (isFocused) 2.5.dp else 1.dp,
                    color = if (isFocused) SkyBlue else Color(0x33FFFFFF),
                ),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AsyncImage(
                        model = item.backdropUrl.ifBlank { item.posterUrl },
                        contentDescription = item.title,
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
                                        Color(0x220D1117),
                                        Color(0x880D1117),
                                        Color(0xF20D1117),
                                    )
                                )
                            ),
                    )

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(16.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = WarmAmber,
                        ) {
                            Text(
                                text = when (item.type) {
                                    ContentType.MOVIE -> "فيلم مميز"
                                    ContentType.EPISODE -> "حلقة جديدة"
                                    ContentType.SERIES -> "مسلسل مميز"
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF221400),
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Button(
                            onClick = { onItemClick(item) },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("hero_watch_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SkyBlue,
                                contentColor = Color(0xFF041C2C),
                            ),
                        ) {
                            Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.watch_now),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        if (items.size > 1) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(items.size) { index ->
                    val selected = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .height(7.dp)
                            .width(if (selected) 22.dp else 7.dp)
                            .clip(CircleShape)
                            .background(if (selected) WarmAmber else Color(0xFF334155)),
                    )
                }
            }
        }
    }
}
