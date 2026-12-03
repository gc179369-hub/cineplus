package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.MediaItem
import com.example.data.remote.CatalogRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val results: List<MediaItem> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
)

class SearchViewModel(
    private val catalogRepository: CatalogRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private var debounceJob: Job? = null
    private var page = 1

    fun onQueryChange(newQuery: String) {
        _uiState.update { it.copy(query = newQuery) }
        debounceJob?.cancel()
        val trimmed = newQuery.trim()
        if (trimmed.isEmpty()) {
            _uiState.update { it.copy(results = emptyList(), isLoading = false, isLoadingMore = false, hasMore = false) }
            return
        }
        debounceJob = viewModelScope.launch {
            delay(420L)
            executeSearch(trimmed, reset = true)
        }
    }

    fun submitSearch() {
        debounceJob?.cancel()
        val trimmed = _uiState.value.query.trim()
        if (trimmed.isNotEmpty()) {
            viewModelScope.launch {
                executeSearch(trimmed, reset = true)
            }
        }
    }

    fun loadMore() {
        val state = _uiState.value
        val trimmed = state.query.trim()
        if (trimmed.isEmpty() || state.isLoading || state.isLoadingMore || !state.hasMore) return
        viewModelScope.launch {
            executeSearch(trimmed, reset = false)
        }
    }

    private suspend fun executeSearch(query: String, reset: Boolean) {
        val targetPage = if (reset) 1 else page + 1
        _uiState.update {
            it.copy(
                isLoading = reset,
                isLoadingMore = !reset,
            )
        }
        try {
            val fetched = catalogRepository.search(query, targetPage)
            page = targetPage
            _uiState.update { state ->
                val merged = if (reset) {
                    fetched
                } else {
                    val seen = state.results.mapTo(HashSet()) { "${it.mediaType}:${it.id}" }
                    state.results + fetched.filter { seen.add("${it.mediaType}:${it.id}") }
                }
                state.copy(
                    results = merged,
                    isLoading = false,
                    isLoadingMore = false,
                    hasMore = fetched.isNotEmpty(),
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            _uiState.update { it.copy(isLoading = false, isLoadingMore = false) }
        }
    }
}
