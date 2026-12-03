package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.CategoryType
import com.example.data.model.MediaItem
import com.example.data.model.WatchHistoryItem
import com.example.data.remote.CatalogRepository
import com.example.ui.components.ContinueWatchingCard
import com.example.ui.components.GlassContainer
import com.example.ui.components.GlassPillButton
import com.example.ui.components.MediaPosterCard
import com.example.ui.components.StaggeredReveal
import com.example.ui.components.rememberScrollMotionBlur
import com.example.ui.components.scrollMotionBlur
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.GoldStar
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.HomeViewModel

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenDetails: (id: Int, type: String, season: Int?, episode: Int?) -> Unit,
    onSelectCategory: (CategoryType) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val continueWatching by viewModel.continueWatching.collectAsStateWithLifecycle()
    val gridState = rememberLazyGridState()

    val shouldLoadMore by remember {
        derivedStateOf {
            val total = gridState.layoutInfo.totalItemsCount
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 4
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) {
            viewModel.loadMoreFeed()
        }
    }

    if (state.isLoading) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(color = CrimsonPrimary, strokeWidth = 3.dp)
        }
        return
    }

    if (state.errorMessage != null && state.trending.isEmpty() && state.popularMovies.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            GlassContainer(strong = true, modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = state.errorMessage ?: "Erro de conexão",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                    )
                    Button(
                        onClick = { viewModel.loadHome(initial = true) },
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                        shape = CircleShape,
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Tentar novamente")
                    }
                }
            }
        }
        return
    }

    val scrollMotionBlur by rememberScrollMotionBlur(gridState)

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 128.dp),
        state = gridState,
        modifier = modifier
            .fillMaxSize()
            .scrollMotionBlur(scrollMotionBlur),
        contentPadding = PaddingValues(bottom = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Hero Banner + Quick Category Glass Strip
        state.heroItem?.let { hero ->
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    HeroBanner(
                        item = hero,
                        onWatchClick = { onOpenDetails(hero.id, hero.mediaType, null, null) },
                    )
                    QuickCategoryGlassStrip(
                        onSelectCategory = onSelectCategory,
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .offset(y = (-24).dp),
                    )
                }
            }
        } ?: item(span = { GridItemSpan(maxLineSpan) }) {
            QuickCategoryGlassStrip(
                onSelectCategory = onSelectCategory,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }

        // Continuar Assistindo (Synced from Firestore!)
        if (continueWatching.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                ContinueWatchingRow(
                    items = continueWatching,
                    onItemClick = { hist ->
                        onOpenDetails(hist.tmdbId, hist.type, hist.seasonNumber, hist.episodeNumber)
                    },
                    onRemoveItem = { hist ->
                        viewModel.removeFromHistory(hist.id)
                    },
                )
            }
        }

        if (state.latestMovies.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                MediaCarouselSection(
                    title = "Últimos Lançamentos nos Cinemas",
                    icon = Icons.Filled.AutoAwesome,
                    items = state.latestMovies,
                    onOpenDetails = onOpenDetails,
                )
            }
        }

        if (state.trending.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                MediaCarouselSection(
                    title = "Em Alta Esta Semana",
                    icon = Icons.Filled.LocalFireDepartment,
                    items = state.trending,
                    onOpenDetails = onOpenDetails,
                )
            }
        }

        if (state.popularMovies.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                MediaCarouselSection(
                    title = "Filmes Populares",
                    icon = Icons.Filled.Movie,
                    items = state.popularMovies,
                    onOpenDetails = onOpenDetails,
                )
            }
        }

        if (state.popularSeries.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                MediaCarouselSection(
                    title = "Séries em Alta",
                    icon = Icons.Filled.Tv,
                    items = state.popularSeries,
                    onOpenDetails = onOpenDetails,
                )
            }
        }

        if (state.topRatedMovies.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                MediaCarouselSection(
                    title = "Mais Recomendados pelo Público",
                    icon = Icons.Filled.Star,
                    items = state.topRatedMovies,
                    onOpenDetails = onOpenDetails,
                )
            }
        }

        if (state.animes.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                MediaCarouselSection(
                    title = "Animes Populares",
                    icon = Icons.Filled.TrendingUp,
                    items = state.animes,
                    onOpenDetails = onOpenDetails,
                )
            }
        }

        if (state.cartoons.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                MediaCarouselSection(
                    title = "Desenhos Animados",
                    icon = Icons.Filled.Palette,
                    items = state.cartoons,
                    onOpenDetails = onOpenDetails,
                )
            }
        }

        // Infinite scroll feed header
        item(span = { GridItemSpan(maxLineSpan) }) {
            StaggeredReveal(delayMillis = 20) {
                Text(
                    text = "Mais para descobrir",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
                )
            }
        }

        items(
            items = state.feedItems,
            key = { "feed_${it.mediaType}_${it.id}" },
        ) { item ->
            Box(modifier = Modifier.padding(horizontal = 4.dp)) {
                MediaPosterCard(
                    item = item,
                    onClick = { onOpenDetails(item.id, item.mediaType, null, null) },
                    width = null,
                )
            }
        }

        if (state.isLoadingMore) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        color = CrimsonPrimary,
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.5.dp,
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroBanner(
    item: MediaItem,
    onWatchClick: () -> Unit,
) {
    val kenBurnsTransition = rememberInfiniteTransition(label = "heroKenBurns")
    val heroScale by kenBurnsTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(11000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "heroScale",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(470.dp)
            .clipToBounds(),
    ) {
        AsyncImage(
            model = CatalogRepository.imageUrl(item.backdropPath ?: item.posterPath, "w780"),
            contentDescription = item.displayTitle,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = heroScale
                    scaleY = heroScale
                },
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            ObsidianBg.copy(alpha = 0.55f),
                            Color.Transparent,
                            ObsidianBg.copy(alpha = 0.65f),
                            ObsidianBg,
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            ObsidianBg.copy(alpha = 0.85f),
                            Color.Transparent,
                        )
                    )
                )
        )

        StaggeredReveal(
            delayMillis = 50,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 16.dp, end = 16.dp, bottom = 46.dp),
        ) {
            GlassContainer(
                strong = true,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = CrimsonPrimary.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, CrimsonPrimary.copy(alpha = 0.45f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = null,
                                tint = GoldStar,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = "${String.format("%.1f", item.voteAverage)} · EM ALTA",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                            )
                        }
                    }

                    Text(
                        text = item.displayTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    if (item.overview.isNotBlank()) {
                        Text(
                            text = item.overview,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(Modifier.height(2.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            onClick = onWatchClick,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = Color.Black,
                            ),
                            modifier = Modifier.testTag("hero_watch_button"),
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Assistir", fontWeight = FontWeight.Bold)
                        }

                        GlassPillButton(onClick = onWatchClick) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    Icons.Filled.Info,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "Detalhes",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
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
private fun QuickCategoryGlassStrip(
    onSelectCategory: (CategoryType) -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassContainer(
        strong = true,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CategoryPill(
                label = "Filmes",
                icon = Icons.Filled.LocalFireDepartment,
                tint = CrimsonPrimary,
                onClick = { onSelectCategory(CategoryType.MOVIES) },
            )
            CategoryPill(
                label = "Séries",
                icon = Icons.Filled.TrendingUp,
                tint = Color(0xFF818CF8),
                onClick = { onSelectCategory(CategoryType.SERIES) },
            )
            CategoryPill(
                label = "Animes",
                icon = Icons.Filled.AutoAwesome,
                tint = Color(0xFFFBBF24),
                onClick = { onSelectCategory(CategoryType.ANIMES) },
            )
            CategoryPill(
                label = "Desenhos",
                icon = Icons.Filled.Palette,
                tint = Color(0xFF34D399),
                onClick = { onSelectCategory(CategoryType.CARTOONS) },
            )
        }
    }
}

@Composable
private fun CategoryPill(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
) {
    GlassPillButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
            )
        }
    }
}

@Composable
private fun ContinueWatchingRow(
    items: List<WatchHistoryItem>,
    onItemClick: (WatchHistoryItem) -> Unit,
    onRemoveItem: (WatchHistoryItem) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StaggeredReveal(delayMillis = 20) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.History,
                    contentDescription = null,
                    tint = CrimsonPrimary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "Continuar Assistindo",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                )
            }
        }
        StaggeredReveal(delayMillis = 50, blurAmount = 0.dp) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(items, key = { it.id }) { item ->
                    ContinueWatchingCard(
                        item = item,
                        onClick = { onItemClick(item) },
                        onRemove = { onRemoveItem(item) },
                    )
                }
            }
        }
    }
}

@Composable
private fun MediaCarouselSection(
    title: String,
    icon: ImageVector,
    items: List<MediaItem>,
    onOpenDetails: (id: Int, type: String, season: Int?, episode: Int?) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StaggeredReveal(delayMillis = 20) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = CrimsonPrimary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                )
            }
        }
        StaggeredReveal(delayMillis = 50, blurAmount = 0.dp) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(items, key = { "${it.mediaType}_${it.id}" }) { media ->
                    MediaPosterCard(
                        item = media,
                        onClick = { onOpenDetails(media.id, media.mediaType, null, null) },
                    )
                }
            }
        }
    }
}
