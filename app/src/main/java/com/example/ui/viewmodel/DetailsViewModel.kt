package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.DirectStream
import com.example.data.model.Episode
import com.example.data.model.MediaDetails
import com.example.data.model.MediaItem
import com.example.data.model.WatchHistoryItem
import com.example.data.remote.CatalogRepository
import com.example.data.remote.StreamService
import com.example.data.repository.WatchHistoryRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class PlayerServer {
    SERVER_1,
    SERVER_2,
}

enum class AudioFilter(val label: String) {
    ALL("Todas"),
    DUBBED_PT_BR("Dublado"),
    SUBBED("Outras / Leg."),
}

data class DetailsUiState(
    val isLoadingDetails: Boolean = true,
    val details: MediaDetails? = null,
    val selectedSeason: Int = 1,
    val selectedEpisode: Int = 1,
    val episodes: List<Episode> = emptyList(),
    val isLoadingEpisodes: Boolean = false,
    val recommendations: List<MediaItem> = emptyList(),
    val isLoadingRecommendations: Boolean = true,
    val streams: List<DirectStream> = emptyList(),
    val audioFilter: AudioFilter = AudioFilter.ALL,
    val selectedStreamIndex: Int = 0,
    val isSearchingStreams: Boolean = true,
    val streamError: String? = null,
    val activeServer: PlayerServer = PlayerServer.SERVER_1,
    val showResumeBanner: Boolean = true,
    val savedStartAtSeconds: Double = 0.0,
    val failedUrlsSnapshot: Set<String> = emptySet(),
    val hasPlaybackStarted: Boolean = false,
) {
    val filteredStreams: List<DirectStream>
        get() = when (audioFilter) {
            AudioFilter.ALL -> streams
            AudioFilter.DUBBED_PT_BR -> streams.filter { it.isDubbed }
            AudioFilter.SUBBED -> streams.filter { !it.isDubbed }
        }

    val playableActiveStream: DirectStream?
        get() {
            val selected = filteredStreams.getOrNull(selectedStreamIndex)
            if (selected != null && selected.url !in failedUrlsSnapshot) return selected
            val unfailedFiltered = filteredStreams.firstOrNull { it.url !in failedUrlsSnapshot }
            if (unfailedFiltered != null) return unfailedFiltered
            val unfailedAny = streams.firstOrNull { it.url !in failedUrlsSnapshot }
            if (unfailedAny != null) return unfailedAny
            return if (isSearchingStreams) null else (selected ?: streams.firstOrNull())
        }

    val dubbedCount: Int get() = streams.count { it.isDubbed }
    val subbedCount: Int get() = streams.count { !it.isDubbed }
}

class DetailsViewModel(
    private val catalogRepository: CatalogRepository,
    private val streamService: StreamService,
    private val watchHistoryRepository: WatchHistoryRepository,
    private val currentUserId: String,
    private val tmdbId: Int,
    private val mediaType: String,
    initialSeason: Int?,
    initialEpisode: Int?,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        DetailsUiState(
            selectedSeason = initialSeason ?: 1,
            selectedEpisode = initialEpisode ?: 1,
        )
    )
    val uiState: StateFlow<DetailsUiState> = _uiState.asStateFlow()

    val historyMap: StateFlow<Map<String, WatchHistoryItem>> = watchHistoryRepository
        .observeWatchHistory(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence<Throwable>(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing watch history in DetailsVM", firestoreError ?: error)
            emit(emptyList())
        }
        .let { flow ->
            kotlinx.coroutines.flow.flow {
                flow.collect { list ->
                    emit(list.associateBy { it.id })
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyMap(),
        )

    private var streamJob: Job? = null
    private var episodesJob: Job? = null
    private var hasSyncedInitialSavedPosition = false
    private val failedStreamUrls = mutableSetOf<String>()

    init {
        loadDetails()
        observeInitialResumePosition()
    }

    private fun observeInitialResumePosition() {
        viewModelScope.launch {
            historyMap.collect { map ->
                if (!hasSyncedInitialSavedPosition && map.isNotEmpty()) {
                    val s = _uiState.value
                    val key = WatchHistoryRepository.historyId(
                        tmdbId = tmdbId,
                        type = mediaType,
                        season = if (mediaType == "tv") s.selectedSeason else null,
                        episode = if (mediaType == "tv") s.selectedEpisode else null,
                    )
                    val saved = map[key]
                    if (saved != null && saved.percentage < 95.0 && saved.progress > 0.0) {
                        hasSyncedInitialSavedPosition = true
                        _uiState.update {
                            it.copy(
                                savedStartAtSeconds = saved.progress,
                                showResumeBanner = saved.progress > 30.0,
                            )
                        }
                    }
                }
            }
        }
    }

    private fun loadDetails() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingDetails = true, isLoadingRecommendations = true) }
            val detailsDef = async { catalogRepository.getDetails(tmdbId, mediaType) }
            val details = detailsDef.await()
            if (details == null) {
                _uiState.update {
                    it.copy(
                        isLoadingDetails = false,
                        isLoadingRecommendations = false,
                        isSearchingStreams = false,
                        streamError = "Título não encontrado.",
                    )
                }
                return@launch
            }

            val resolvedSeason = if (mediaType == "tv") {
                val seasons = details.seasons
                val requested = _uiState.value.selectedSeason
                if (seasons.any { it.seasonNumber == requested }) {
                    requested
                } else {
                    seasons.firstOrNull { it.seasonNumber >= 1 }?.seasonNumber
                        ?: seasons.firstOrNull()?.seasonNumber
                        ?: 1
                }
            } else {
                1
            }

            _uiState.update {
                it.copy(
                    isLoadingDetails = false,
                    details = details,
                    selectedSeason = resolvedSeason,
                )
            }

            if (mediaType == "tv") {
                loadEpisodes(resolvedSeason)
            }
            searchStreams(resolvedSeason, _uiState.value.selectedEpisode)

            val recs = catalogRepository.getRecommendations(tmdbId, mediaType, details.title)
            _uiState.update { it.copy(recommendations = recs, isLoadingRecommendations = false) }
        }
    }

    fun selectSeason(seasonNumber: Int) {
        if (_uiState.value.selectedSeason == seasonNumber) return
        updateResumeFromHistory(seasonNumber, 1)
        _uiState.update {
            it.copy(
                selectedSeason = seasonNumber,
                selectedEpisode = 1,
                audioFilter = AudioFilter.ALL,
                hasPlaybackStarted = false,
            )
        }
        loadEpisodes(seasonNumber)
        searchStreams(seasonNumber, 1)
    }

    fun selectEpisode(episodeNumber: Int) {
        val season = _uiState.value.selectedSeason
        updateResumeFromHistory(season, episodeNumber)
        _uiState.update {
            it.copy(
                selectedEpisode = episodeNumber,
                audioFilter = AudioFilter.ALL,
                hasPlaybackStarted = false,
            )
        }
        searchStreams(season, episodeNumber)
    }

    fun selectNextEpisode(): Boolean {
        val state = _uiState.value
        val idx = state.episodes.indexOfFirst { it.episodeNumber == state.selectedEpisode }
        if (idx >= 0 && idx + 1 < state.episodes.size) {
            selectEpisode(state.episodes[idx + 1].episodeNumber)
            return true
        }
        return false
    }

    private fun updateResumeFromHistory(season: Int, episode: Int) {
        val key = WatchHistoryRepository.historyId(
            tmdbId = tmdbId,
            type = mediaType,
            season = if (mediaType == "tv") season else null,
            episode = if (mediaType == "tv") episode else null,
        )
        val saved = historyMap.value[key]
        val startAt = if (saved != null && saved.percentage < 95.0) saved.progress else 0.0
        _uiState.update {
            it.copy(
                savedStartAtSeconds = startAt,
                showResumeBanner = startAt > 30.0,
            )
        }
    }

    private fun loadEpisodes(seasonNumber: Int) {
        episodesJob?.cancel()
        episodesJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingEpisodes = true) }
            val eps = catalogRepository.getSeasonEpisodes(tmdbId, seasonNumber)
            _uiState.update { it.copy(episodes = eps, isLoadingEpisodes = false) }
        }
    }

    fun searchStreams(
        season: Int = _uiState.value.selectedSeason,
        episode: Int = _uiState.value.selectedEpisode,
        deepDubbedSearch: Boolean = false,
    ) {
        streamJob?.cancel()
        failedStreamUrls.clear()
        streamJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    streams = emptyList(),
                    audioFilter = AudioFilter.ALL,
                    selectedStreamIndex = 0,
                    isSearchingStreams = true,
                    streamError = null,
                    failedUrlsSnapshot = emptySet(),
                    hasPlaybackStarted = false,
                )
            }
            try {
                val (finalStreams, _) = streamService.findDirectStreams(
                    tmdbId = tmdbId,
                    type = mediaType,
                    season = season,
                    episode = episode,
                    deepDubbedSearch = deepDubbedSearch,
                    onPartial = { partial ->
                        _uiState.update { current ->
                            val currentStream = current.filteredStreams.getOrNull(current.selectedStreamIndex)
                            val currentUrl = currentStream?.url
                            val nextFilter = when (current.audioFilter) {
                                AudioFilter.DUBBED_PT_BR ->
                                    if (partial.any { it.isDubbed }) AudioFilter.DUBBED_PT_BR else AudioFilter.ALL
                                AudioFilter.SUBBED ->
                                    if (partial.any { !it.isDubbed }) AudioFilter.SUBBED else AudioFilter.ALL
                                AudioFilter.ALL -> AudioFilter.ALL
                            }
                            val nextList = when (nextFilter) {
                                AudioFilter.ALL -> partial
                                AudioFilter.DUBBED_PT_BR -> partial.filter { it.isDubbed }
                                AudioFilter.SUBBED -> partial.filter { !it.isDubbed }
                            }
                            val firstUnfailedIdx = nextList.indexOfFirst { it.url !in failedStreamUrls }
                                .takeIf { it >= 0 } ?: 0
                            val firstUnfailedStream = nextList.getOrNull(firstUnfailedIdx)
                            // If playback hasn't started yet and a dubbed stream just arrived while current wasn't dubbed, upgrade to dubbed;
                            // otherwise preserve the current stream so nothing jumps unnecessarily.
                            val shouldUpgradeToDubbed = !current.hasPlaybackStarted &&
                                currentStream != null &&
                                !currentStream.isDubbed &&
                                firstUnfailedStream?.isDubbed == true
                            val preservedIndex = if (!shouldUpgradeToDubbed && currentUrl != null && currentUrl !in failedStreamUrls) {
                                nextList.indexOfFirst { it.url == currentUrl }.takeIf { it >= 0 }
                            } else {
                                null
                            }
                            current.copy(
                                streams = partial,
                                audioFilter = nextFilter,
                                selectedStreamIndex = preservedIndex ?: firstUnfailedIdx,
                                streamError = null,
                            )
                        }
                    },
                )
                _uiState.update { current ->
                    val currentStream = current.filteredStreams.getOrNull(current.selectedStreamIndex)
                    val currentUrl = currentStream?.url
                    val resolvedFilter = when (current.audioFilter) {
                        AudioFilter.DUBBED_PT_BR ->
                            if (finalStreams.any { it.isDubbed && it.url !in failedStreamUrls }) AudioFilter.DUBBED_PT_BR else AudioFilter.ALL
                        AudioFilter.SUBBED ->
                            if (finalStreams.any { !it.isDubbed && it.url !in failedStreamUrls }) AudioFilter.SUBBED else AudioFilter.ALL
                        AudioFilter.ALL -> AudioFilter.ALL
                    }
                    val targetList = when (resolvedFilter) {
                        AudioFilter.ALL -> finalStreams
                        AudioFilter.DUBBED_PT_BR -> finalStreams.filter { it.isDubbed }
                        AudioFilter.SUBBED -> finalStreams.filter { !it.isDubbed }
                    }
                    val preservedIndex = if (currentUrl != null && currentUrl !in failedStreamUrls && current.streamError == null) {
                        targetList.indexOfFirst { it.url == currentUrl }.takeIf { it >= 0 }
                    } else {
                        null
                    }
                    val firstUnfailed = targetList.indexOfFirst { it.url !in failedStreamUrls }.takeIf { it >= 0 } ?: 0
                    val allFailed = finalStreams.isNotEmpty() && finalStreams.all { it.url in failedStreamUrls }
                    current.copy(
                        streams = finalStreams,
                        audioFilter = resolvedFilter,
                        selectedStreamIndex = preservedIndex ?: firstUnfailed,
                        isSearchingStreams = false,
                        failedUrlsSnapshot = failedStreamUrls.toSet(),
                        streamError = when {
                            finalStreams.isEmpty() ->
                                "Nenhuma fonte direta encontrada no Servidor 1 agora. Experimente o Servidor 2."
                            allFailed ->
                                "Todas as fontes do Servidor 1 falharam. Tente o Servidor 2."
                            else -> null
                        },
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { current ->
                    if (current.streams.isNotEmpty()) {
                        current.copy(isSearchingStreams = false)
                    } else {
                        current.copy(
                            isSearchingStreams = false,
                            streamError = "Falha ao consultar rotas de reprodução. Experimente o Servidor 2.",
                        )
                    }
                }
            }
        }
    }

    fun onPlaybackStarted() {
        if (!_uiState.value.hasPlaybackStarted) {
            _uiState.update { it.copy(hasPlaybackStarted = true, streamError = null) }
        }
    }

    fun setAudioFilter(filter: AudioFilter) {
        _uiState.update { current ->
            val currentUrl = current.filteredStreams.getOrNull(current.selectedStreamIndex)?.url
            val nextList = when (filter) {
                AudioFilter.ALL -> current.streams
                AudioFilter.DUBBED_PT_BR -> current.streams.filter { it.isDubbed }
                AudioFilter.SUBBED -> current.streams.filter { !it.isDubbed }
            }
            val nextIdx = if (currentUrl != null) {
                nextList.indexOfFirst { it.url == currentUrl }.takeIf { it >= 0 } ?: 0
            } else {
                0
            }
            current.copy(audioFilter = filter, selectedStreamIndex = nextIdx)
        }
    }

    fun selectStreamIndex(index: Int) {
        val list = _uiState.value.filteredStreams
        if (index in list.indices) {
            failedStreamUrls.remove(list[index].url)
            _uiState.update {
                it.copy(
                    selectedStreamIndex = index,
                    streamError = null,
                    hasPlaybackStarted = false,
                    failedUrlsSnapshot = failedStreamUrls.toSet(),
                )
            }
        }
    }

    fun advanceToNextStream(codecError: Boolean = false): Boolean {
        val state = _uiState.value
        val currentList = state.filteredStreams
        val failedStream = state.playableActiveStream
            ?: currentList.getOrNull(state.selectedStreamIndex)
            ?: state.streams.firstOrNull()
        if (failedStream != null) {
            failedStreamUrls.add(failedStream.url)
            if (codecError) {
                // Skip Worker Relay twin or same 4K stream that will hit the exact same MediaCodec limit
                state.streams
                    .filter {
                        (it.label == failedStream.label && it.quality == failedStream.quality) ||
                            (failedStream.qualityRank <= 2 && it.qualityRank <= 2)
                    }
                    .forEach { failedStreamUrls.add(it.url) }
            }
        }

        val failedSnapshot = failedStreamUrls.toSet()

        val nextCompatible = if (codecError) {
            currentList.indexOfFirst { it.url !in failedStreamUrls && it.qualityRank >= 3 }
        } else -1
        val nextInFiltered = if (nextCompatible >= 0) {
            nextCompatible
        } else {
            currentList.indexOfFirst { it.url !in failedStreamUrls }
        }
        if (nextInFiltered >= 0) {
            _uiState.update {
                it.copy(
                    selectedStreamIndex = nextInFiltered,
                    failedUrlsSnapshot = failedSnapshot,
                    hasPlaybackStarted = false,
                )
            }
            return true
        }
        // Never refuse to play if other audio sources exist outside the active filter!
        if (state.audioFilter != AudioFilter.ALL) {
            val nextInAll = state.streams.indexOfFirst { it.url !in failedStreamUrls }
            if (nextInAll >= 0) {
                _uiState.update {
                    it.copy(
                        audioFilter = AudioFilter.ALL,
                        selectedStreamIndex = nextInAll,
                        failedUrlsSnapshot = failedSnapshot,
                        hasPlaybackStarted = false,
                    )
                }
                return true
            }
        }
        // Still waiting on slower providers to return streams; clear active broken stream cleanly
        if (state.isSearchingStreams) {
            _uiState.update {
                it.copy(
                    failedUrlsSnapshot = failedSnapshot,
                    hasPlaybackStarted = false,
                )
            }
            return true
        }
        _uiState.update {
            it.copy(
                failedUrlsSnapshot = failedSnapshot,
                hasPlaybackStarted = false,
                streamError = "Todas as fontes do Servidor 1 falharam. Tente o Servidor 2.",
            )
        }
        return false
    }

    fun switchServer(server: PlayerServer) {
        _uiState.update { it.copy(activeServer = server) }
    }

    fun dismissResumeBanner() {
        _uiState.update { it.copy(showResumeBanner = false) }
    }

    fun resetProgressToStart() {
        _uiState.update { it.copy(savedStartAtSeconds = 0.0, showResumeBanner = false) }
        saveProgress(0.0, fallbackDurationSeconds())
    }

    fun fallbackDurationSeconds(): Double {
        val details = _uiState.value.details
        val ep = _uiState.value.episodes.firstOrNull { it.episodeNumber == _uiState.value.selectedEpisode }
        val mins = if (mediaType == "movie") {
            details?.runtimeMinutes ?: 110
        } else {
            ep?.runtime ?: details?.runtimeMinutes ?: 45
        }
        return mins * 60.0
    }

    fun saveProgress(progressSeconds: Double, durationSeconds: Double) {
        val details = _uiState.value.details ?: return
        val season = _uiState.value.selectedSeason
        val episode = _uiState.value.selectedEpisode
        val ep = _uiState.value.episodes.firstOrNull { it.episodeNumber == episode }
        val safeDuration = if (durationSeconds > 0.0) durationSeconds else fallbackDurationSeconds()
        if (progressSeconds < 0.0) return

        viewModelScope.launch {
            watchHistoryRepository.saveProgress(
                userId = currentUserId,
                tmdbId = tmdbId,
                type = mediaType,
                title = details.title,
                posterPath = details.posterPath,
                backdropPath = details.backdropPath,
                seasonNumber = if (mediaType == "tv") season else null,
                episodeNumber = if (mediaType == "tv") episode else null,
                episodeTitle = if (mediaType == "tv") (ep?.name ?: "Episódio $episode") else null,
                progress = progressSeconds,
                duration = safeDuration,
            )
        }
    }

    private companion object {
        const val TAG = "DetailsVM"
    }
}
