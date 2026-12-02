package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AlphabetFilter
import com.example.data.model.AlphabetFilters
import com.example.data.model.CartoonItem
import com.example.ui.components.CartoonPosterCard
import com.example.ui.components.EmptyArtworkState
import com.example.ui.components.ErrorStateView
import com.example.ui.components.GridSkeletonLoader
import com.example.ui.components.SectionHeader
import com.example.ui.theme.BgDark
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.WarmAmber
import com.example.ui.viewmodel.CatalogUiState

@Composable
fun SeriesScreen(
    state: CatalogUiState,
    onSelectFilter: (AlphabetFilter) -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onSeriesClick: (CartoonItem) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark),
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        SectionHeader(
            title = stringResource(R.string.nav_series),
            accentColor = SkyBlue,
        )

        // Horizontal Alphabet Filter Chips (الكل + ا..ي)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(AlphabetFilters.items, key = { it.id }) { filter ->
                val isSelected = filter.id == state.selectedFilter.id
                var isFocused by remember { mutableStateOf(false) }

                Surface(
                    modifier = Modifier
                        .height(48.dp)
                        .onFocusChanged { isFocused = it.isFocused }
                        .focusable()
                        .clickable { onSelectFilter(filter) }
                        .testTag("filter_chip_${filter.id}"),
                    shape = RoundedCornerShape(14.dp),
                    color = when {
                        isSelected -> SkyBlue
                        isFocused -> SurfaceElevated
                        else -> SurfaceDark
                    },
                    border = BorderStroke(
                        width = if (isFocused) 2.dp else 1.dp,
                        color = when {
                            isFocused -> WarmAmber
                            isSelected -> SkyBlue
                            else -> SurfaceBorder
                        },
                    ),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = filter.label,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) Color(0xFF041C2C) else TextPrimary,
                        )
                    }
                }
            }
        }

        CatalogGridBody(
            state = state,
            emptyMessage = "لا توجد مسلسلات في هذا التصنيف حالياً",
            onLoadMore = onLoadMore,
            onRetry = onRetry,
            onItemClick = onSeriesClick,
        )
    }
}

@Composable
fun MoviesScreen(
    state: CatalogUiState,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onMovieClick: (CartoonItem) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark),
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        SectionHeader(
            title = stringResource(R.string.nav_movies),
            accentColor = WarmAmber,
        )

        CatalogGridBody(
            state = state,
            emptyMessage = "لا توجد أفلام متاحة حالياً",
            onLoadMore = onLoadMore,
            onRetry = onRetry,
            onItemClick = onMovieClick,
        )
    }
}

@Composable
private fun CatalogGridBody(
    state: CatalogUiState,
    emptyMessage: String,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onItemClick: (CartoonItem) -> Unit,
) {
    when {
        state.isLoadingInitial && state.items.isEmpty() -> {
            GridSkeletonLoader()
        }

        state.error != null && state.items.isEmpty() -> {
            ErrorStateView(message = state.error, onRetry = onRetry)
        }

        state.items.isEmpty() -> {
            EmptyArtworkState(message = emptyMessage)
        }

        else -> {
            val gridState = rememberLazyGridState()
            val shouldLoadMore by remember(state.hasMore, state.isLoadingMore, state.items.size) {
                derivedStateOf {
                    val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                    state.hasMore && !state.isLoadingMore && lastVisible >= (state.items.size - 8).coerceAtLeast(0)
                }
            }

            LaunchedEffect(shouldLoadMore) {
                if (shouldLoadMore) {
                    onLoadMore()
                }
            }

            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Adaptive(minSize = 136.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(state.items, key = { it.id }) { item ->
                    CartoonPosterCard(
                        item = item,
                        onClick = { onItemClick(item) },
                    )
                }

                if (state.isLoadingMore) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                color = SkyBlue,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
