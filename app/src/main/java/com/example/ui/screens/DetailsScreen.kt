package com.example.ui.screens

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RotateLeft
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.Episode
import com.example.data.model.WatchHistoryItem
import com.example.data.remote.CatalogRepository
import com.example.data.repository.WatchHistoryRepository
import com.example.ui.components.CinePlayerHost
import com.example.ui.components.GlassContainer
import com.example.ui.components.GlassPillButton
import com.example.ui.components.MediaPosterCard
import com.example.ui.components.StaggeredReveal
import com.example.ui.components.formatSeconds
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GoldStar
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.DetailsViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailsScreen(
    viewModel: DetailsViewModel,
    onBack: () -> Unit,
    onOpenDetails: (id: Int, type: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val historyMap by viewModel.historyMap.collectAsStateWithLifecycle()

    if (state.isLoadingDetails) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(ObsidianBg),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(color = CrimsonPrimary, strokeWidth = 3.dp)
        }
        return
    }

    val details = state.details
    if (details == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(ObsidianBg)
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            GlassContainer(strong = true) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Título não encontrado.", color = Color.White, style = MaterialTheme.typography.titleMedium)
                    GlassPillButton(onClick = onBack) {
                        Text("Voltar", color = Color.White)
                    }
                }
            }
        }
        return
    }

    val configuration = LocalConfiguration.current
    val isPhonePhysicalLandscape =
        configuration.orientation == Configuration.ORIENTATION_LANDSCAPE &&
            configuration.smallestScreenWidthDp < 600
    var manualFullscreen by rememberSaveable { mutableStateOf(false) }
    var dismissedAutoLandscape by rememberSaveable { mutableStateOf(false) }
    var forceExitPortrait by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(configuration.orientation) {
        if (configuration.orientation == Configuration.ORIENTATION_PORTRAIT && !forceExitPortrait) {
            dismissedAutoLandscape = false
        }
    }

    val isFullscreen = manualFullscreen || (isPhonePhysicalLandscape && !dismissedAutoLandscape && !forceExitPortrait)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg),
    ) {
        if (!isFullscreen) {
            // Atmospheric blurred backdrop (hidden in landscape fullscreen for true pure-black cinema frame)
            AsyncImage(
                model = CatalogRepository.imageUrl(details.backdropPath ?: details.posterPath, "w780"),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.22f),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                ObsidianBg.copy(alpha = 0.65f),
                                ObsidianBg.copy(alpha = 0.88f),
                                ObsidianBg,
                            )
                        )
                    )
            )
        }

        CinePlayerHost(
            title = details.title,
            posterUrl = CatalogRepository.imageUrl(details.backdropPath ?: details.posterPath, "w780"),
            tmdbId = details.id,
            mediaType = details.type,
            seasonNumber = if (details.type == "tv") state.selectedSeason else null,
            episodeNumber = if (details.type == "tv") state.selectedEpisode else null,
            seasons = details.seasons,
            episodes = state.episodes,
            historyMap = historyMap,
            allStreams = state.streams,
            filteredStreams = state.filteredStreams,
            activeStream = state.playableActiveStream,
            audioFilter = state.audioFilter,
            selectedStreamIndex = state.selectedStreamIndex,
            isSearchingStreams = state.isSearchingStreams,
            streamError = state.streamError,
            activeServer = state.activeServer,
            startAtSeconds = state.savedStartAtSeconds,
            fallbackDurationSeconds = viewModel.fallbackDurationSeconds(),
            isFullscreen = isFullscreen,
            forceExitPortrait = forceExitPortrait,
            onFullscreenChange = { enter ->
                if (enter) {
                    forceExitPortrait = false
                    dismissedAutoLandscape = false
                    manualFullscreen = true
                } else {
                    manualFullscreen = false
                    dismissedAutoLandscape = true
                    forceExitPortrait = true
                }
            },
            onSwitchServer = viewModel::switchServer,
            onSelectAudioFilter = viewModel::setAudioFilter,
            onSelectStream = viewModel::selectStreamIndex,
            onPlaybackStarted = viewModel::onPlaybackStarted,
            onAutoAdvanceStream = { codecErr -> viewModel.advanceToNextStream(codecErr) },
            onRetrySearch = { deep -> viewModel.searchStreams(deepDubbedSearch = deep) },
            onSelectSeason = viewModel::selectSeason,
            onSelectEpisode = viewModel::selectEpisode,
            onNextEpisode = viewModel::selectNextEpisode,
            onSaveProgress = viewModel::saveProgress,
            inlineHeader = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassPillButton(
                        onClick = onBack,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("details_back_button"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Voltar",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                            Text("Voltar", color = Color.White, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            },
            inlineBelowContent = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    // Resume Banner if saved progress > 30s
                    if (state.savedStartAtSeconds > 30.0 && state.showResumeBanner) {
                        StaggeredReveal(delayMillis = 40) {
                            GlassContainer(
                                redAccent = true,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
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
                                            text = "Você parou em ${formatSeconds(state.savedStartAtSeconds)}" +
                                                if (details.type == "tv") " · T${state.selectedSeason}E${state.selectedEpisode}" else "",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = Color.White,
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = viewModel::dismissResumeBanner,
                                            shape = CircleShape,
                                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        ) {
                                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Continuar", style = MaterialTheme.typography.labelMedium)
                                        }
                                        GlassPillButton(
                                            onClick = viewModel::resetProgressToStart,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Icon(Icons.Filled.RotateLeft, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                                Text("Do início", style = MaterialTheme.typography.labelMedium, color = Color.White)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Seasons & Episodes Selector for TV Series
                    if (details.type == "tv") {
                        StaggeredReveal(delayMillis = 70) {
                            GlassContainer(
                                strong = true,
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column {
                                    Text(
                                        text = "Temporadas e episódios",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White,
                                    )
                                    Text(
                                        text = "Escolha a temporada e toque no episódio.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted,
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = CrimsonPrimary.copy(alpha = 0.18f),
                                    border = BorderStroke(1.dp, CrimsonPrimary.copy(alpha = 0.4f)),
                                ) {
                                    Text(
                                        text = "T${state.selectedSeason} · E${state.selectedEpisode}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                    )
                                }
                            }

                            if (details.seasons.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    details.seasons.forEach { season ->
                                        GlassPillButton(
                                            onClick = { viewModel.selectSeason(season.seasonNumber) },
                                            selected = state.selectedSeason == season.seasonNumber,
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                        ) {
                                            Text(
                                                text = season.name,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = Color.White,
                                            )
                                        }
                                    }
                                }
                            }

                            if (state.isLoadingEpisodes) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 18.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(
                                        color = CrimsonPrimary,
                                        modifier = Modifier.size(26.dp),
                                        strokeWidth = 2.5.dp,
                                    )
                                }
                            } else if (state.episodes.isEmpty()) {
                                Text(
                                    text = "Nenhum episódio disponível nesta temporada.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextMuted,
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    state.episodes.forEach { ep ->
                                        val historyKey = WatchHistoryRepository.historyId(
                                            tmdbId = details.id,
                                            type = "tv",
                                            season = state.selectedSeason,
                                            episode = ep.episodeNumber,
                                        )
                                        val epHistory = historyMap[historyKey]
                                        StaggeredReveal(delayMillis = (ep.episodeNumber % 4) * 28) {
                                            EpisodeCard(
                                                episode = ep,
                                                selected = state.selectedEpisode == ep.episodeNumber,
                                                history = epHistory,
                                                onClick = { viewModel.selectEpisode(ep.episodeNumber) },
                                            )
                                        }
                                    }
                                }
                            }
                                }
                            }
                        }
                    }

                    // Recommendations
                    StaggeredReveal(delayMillis = 110) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = CrimsonPrimary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = "Quem assistiu também gostou",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                )
                            }
                            if (state.isLoadingRecommendations) {
                                Text(
                                    text = "Buscando títulos relacionados...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextMuted,
                                )
                            } else if (state.recommendations.isEmpty()) {
                                Text(
                                    text = "Não encontramos títulos relacionados agora.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextMuted,
                                )
                            } else {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    items(state.recommendations, key = { "${it.mediaType}_${it.id}" }) { rec ->
                                        MediaPosterCard(
                                            item = rec,
                                            onClick = { onOpenDetails(rec.id, rec.mediaType) },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Details Glass Card
                    StaggeredReveal(delayMillis = 150) {
                        GlassContainer(
                            strong = true,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = details.title,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White,
                                )

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(Icons.Filled.Star, contentDescription = null, tint = GoldStar, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = String.format("%.1f", details.voteAverage),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = GoldStar,
                                        )
                                    }
                                    if (details.releaseYear.isNotEmpty()) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(Icons.Filled.CalendarToday, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(14.dp))
                                            Text(
                                                text = details.releaseYear,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = TextSecondary,
                                            )
                                        }
                                    }
                                    details.runtimeMinutes?.let { mins ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(Icons.Filled.Schedule, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(14.dp))
                                            Text(
                                                text = "$mins min",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = TextSecondary,
                                            )
                                        }
                                    }
                                }

                                if (details.genres.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        details.genres.forEach { genre ->
                                            Surface(
                                                shape = CircleShape,
                                                color = Color.White.copy(alpha = 0.08f),
                                                border = BorderStroke(1.dp, GlassBorder),
                                            ) {
                                                Text(
                                                    text = genre.name,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = TextSecondary,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                                )
                                            }
                                        }
                                    }
                                }

                                Text(
                                    text = details.overview.ifBlank { "Sinopse não disponível em português." },
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = TextSecondary,
                                )
                            }
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun EpisodeCard(
    episode: Episode,
    selected: Boolean,
    history: WatchHistoryItem?,
    onClick: () -> Unit,
) {
    GlassContainer(
        redAccent = selected,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("episode_card_${episode.episodeNumber}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(114.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianCard)
                    .border(1.dp, GlassBorder, RoundedCornerShape(10.dp)),
            ) {
                val stillUrl = CatalogRepository.imageUrl(episode.stillPath, "w500")
                if (stillUrl != null) {
                    AsyncImage(
                        model = stillUrl,
                        contentDescription = episode.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(28.dp),
                    )
                }
                if (history != null && history.percentage > 0.0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(3.5.dp)
                            .background(Color.White.copy(alpha = 0.25f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((history.percentage / 100.0).toFloat().coerceIn(0.02f, 1f))
                                .height(3.5.dp)
                                .background(CrimsonPrimary),
                        )
                    }
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "${episode.episodeNumber}. ${episode.name}",
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = episode.overview.ifBlank { "Sinopse não disponível." },
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                    color = TextMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
