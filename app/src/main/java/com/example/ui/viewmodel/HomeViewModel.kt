package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.MediaItem
import com.example.data.model.SortOption
import com.example.data.model.UserProfile
import com.example.data.model.WatchHistoryItem
import com.example.data.remote.CatalogRepository
import com.example.data.repository.UserRepository
import com.example.data.repository.WatchHistoryRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val heroItem: MediaItem? = null,
    val latestMovies: List<MediaItem> = emptyList(),
    val trending: List<MediaItem> = emptyList(),
    val popularMovies: List<MediaItem> = emptyList(),
    val popularSeries: List<MediaItem> = emptyList(),
    val topRatedMovies: List<MediaItem> = emptyList(),
    val animes: List<MediaItem> = emptyList(),
    val cartoons: List<MediaItem> = emptyList(),
    val feedItems: List<MediaItem> = emptyList(),
    val isLoadingMore: Boolean = false,
    val hasMoreFeed: Boolean = true,
    val errorMessage: String? = null,
)

class HomeViewModel(
    private val catalogRepository: CatalogRepository,
    private val watchHistoryRepository: WatchHistoryRepository,
    private val userRepository: UserRepository,
    private val currentUserId: String,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _historyError = MutableStateFlow<String?>(null)
    val historyError: StateFlow<String?> = _historyError.asStateFlow()

    val userProfile: StateFlow<UserProfile?> = userRepository.observeUserProfile(currentUserId)
        .catch { error ->
            if (error is CancellationException &&
                generateSequence<Throwable>(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().none()
            ) throw error
            Log.w(TAG, "Error observing user profile", error)
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null,
        )

    val allHistory: StateFlow<List<WatchHistoryItem>> = watchHistoryRepository.observeWatchHistory(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing watch history", rootError)
            _historyError.value = rootError.message ?: "Erro ao sincronizar histórico"
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList(),
        )

    val continueWatching: StateFlow<List<WatchHistoryItem>> = allHistory
        .map { items ->
            val seen = HashSet<String>()
            items
                .filter { it.percentage < 95.0 }
                .sortedByDescending { it.lastWatched }
                .filter { seen.add("${it.type}_${it.tmdbId}") }
                .take(15)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList(),
        )

    private var currentFeedPage = 1

    init {
        viewModelScope.launch {
            userRepository.ensureCurrentUserProfile()
        }
        loadHome(initial = true)
    }

    fun loadHome(initial: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = initial && it.trending.isEmpty(),
                    isRefreshing = !initial,
                    errorMessage = null,
                )
            }
            try {
                coroutineScope {
                    val trendingDef = async { catalogRepository.getTrending(1) }
                    val moviesDef = async { catalogRepository.getPopularMovies(1, SortOption.POPULAR) }
                    val seriesDef = async { catalogRepository.getPopularSeries(1, SortOption.POPULAR) }
                    val animesDef = async { catalogRepository.getAnimes(1, SortOption.POPULAR) }
                    val cartoonsDef = async { catalogRepository.getCartoons(1, SortOption.POPULAR) }
                    val latestDef = async { catalogRepository.getPopularMovies(1, SortOption.LATEST) }
                    val topRatedDef = async { catalogRepository.getPopularMovies(1, SortOption.TOP_RATED) }

                    val trending = trendingDef.await()
                    val movies = moviesDef.await()
                    val series = seriesDef.await()
                    val animes = animesDef.await()
                    val cartoons = cartoonsDef.await()
                    val latest = latestDef.await()
                    val topRated = topRatedDef.await()

                    val heroCandidate = trending.take(5).randomOrNull()
                        ?: movies.firstOrNull()
                        ?: latest.firstOrNull()

                    currentFeedPage = if (trending.isNotEmpty()) 1 else 0

                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            heroItem = heroCandidate,
                            latestMovies = latest,
                            trending = trending,
                            popularMovies = movies,
                            popularSeries = series,
                            topRatedMovies = topRated,
                            animes = animes,
                            cartoons = cartoons,
                            feedItems = emptyList(),
                            hasMoreFeed = true,
                            errorMessage = if (trending.isEmpty() && movies.isEmpty()) {
                                "Não foi possível carregar o catálogo. Verifique sua conexão."
                            } else null,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        errorMessage = e.localizedMessage ?: "Falha ao carregar catálogo.",
                    )
                }
            }
        }
    }

    fun loadMoreFeed() {
        val state = _uiState.value
        if (state.isLoading || state.isLoadingMore || !state.hasMoreFeed) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true) }
            val nextPage = currentFeedPage + 1
            try {
                val nextItems = catalogRepository.getTrending(nextPage)
                if (nextItems.isEmpty()) {
                    _uiState.update { it.copy(isLoadingMore = false, hasMoreFeed = false) }
                    return@launch
                }
                currentFeedPage = nextPage
                _uiState.update { current ->
                    val existingKeys = current.feedItems.mapTo(HashSet()) { "${it.mediaType}:${it.id}" }
                    val unique = nextItems.filter { existingKeys.add("${it.mediaType}:${it.id}") }
                    current.copy(
                        feedItems = current.feedItems + unique,
                        isLoadingMore = false,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(isLoadingMore = false) }
            }
        }
    }

    fun removeFromHistory(historyId: String) {
        viewModelScope.launch {
            watchHistoryRepository.removeFromHistory(currentUserId, historyId)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            watchHistoryRepository.clearHistory(currentUserId)
        }
    }

    private companion object {
        const val TAG = "HomeVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
