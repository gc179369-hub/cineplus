package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.CategoryType
import com.example.data.model.MediaItem
import com.example.data.model.SortOption
import com.example.data.remote.CatalogRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CategoryUiState(
    val category: CategoryType = CategoryType.MOVIES,
    val sort: SortOption = SortOption.POPULAR,
    val items: List<MediaItem> = emptyList(),
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = true,
)

class CategoryViewModel(
    private val catalogRepository: CatalogRepository,
    initialCategory: CategoryType,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CategoryUiState(category = initialCategory))
    val uiState: StateFlow<CategoryUiState> = _uiState.asStateFlow()

    private var page = 1

    init {
        load(reset = true)
    }

    fun setCategory(category: CategoryType) {
        if (_uiState.value.category == category) return
        _uiState.update { it.copy(category = category, items = emptyList(), hasMore = true) }
        load(reset = true)
    }

    fun setSort(sort: SortOption) {
        if (_uiState.value.sort == sort) return
        _uiState.update { it.copy(sort = sort, items = emptyList(), hasMore = true) }
        load(reset = true)
    }

    fun loadMore() {
        val s = _uiState.value
        if (s.isLoading || s.isLoadingMore || !s.hasMore) return
        load(reset = false)
    }

    private fun load(reset: Boolean) {
        val current = _uiState.value
        val targetPage = if (reset) 1 else page + 1
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = reset,
                    isLoadingMore = !reset,
                )
            }
            try {
                val fetched = when (current.category) {
                    CategoryType.MOVIES -> catalogRepository.getPopularMovies(targetPage, current.sort)
                    CategoryType.SERIES -> catalogRepository.getPopularSeries(targetPage, current.sort)
                    CategoryType.ANIMES -> catalogRepository.getAnimes(targetPage, current.sort)
                    CategoryType.CARTOONS -> catalogRepository.getCartoons(targetPage, current.sort)
                }
                page = targetPage
                _uiState.update { state ->
                    val merged = if (reset) {
                        fetched
                    } else {
                        val seen = state.items.mapTo(HashSet()) { it.id }
                        state.items + fetched.filter { seen.add(it.id) }
                    }
                    state.copy(
                        items = merged,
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
}
