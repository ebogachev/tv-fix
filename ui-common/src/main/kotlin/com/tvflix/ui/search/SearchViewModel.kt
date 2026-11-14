package com.tvflix.ui.search

import com.tvflix.shared.catalog.CatalogRepository
import com.tvflix.shared.mock.MockCatalogRepository
import com.tvflix.shared.model.CatalogItem
import com.tvflix.ui.catalog.GridDirection
import com.tvflix.ui.catalog.moveGridFocus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val results: List<CatalogItem> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val focusedIndex: Int = 0
)

class SearchViewModel(
    private val repository: CatalogRepository = MockCatalogRepository(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
) {
    private val mutableState = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = mutableState.asStateFlow()
    private var searchJob: Job? = null
    private var generation = 0

    fun updateQuery(query: String) {
        mutableState.value = state.value.copy(query = query)
    }

    fun search() {
        searchJob?.cancel()
        generation++
        val requestGeneration = generation
        val query = state.value.query.trim()
        if (query.isEmpty()) {
            mutableState.value = state.value.copy(
                results = emptyList(),
                isLoading = false,
                error = null,
                focusedIndex = 0
            )
            return
        }
        mutableState.value = state.value.copy(isLoading = true, error = null, focusedIndex = 0)
        searchJob = scope.launch {
            try {
                val results = repository.enrichPeers(repository.search(query)).distinctBy { it.id }
                if (requestGeneration != generation) return@launch
                mutableState.value = state.value.copy(
                    results = results,
                    isLoading = false,
                    focusedIndex = 0
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (requestGeneration != generation) return@launch
                mutableState.value = state.value.copy(
                    isLoading = false,
                    error = error.message ?: "Не удалось выполнить поиск"
                )
            }
        }
    }

    fun moveFocus(direction: GridDirection, columns: Int = 4) {
        val current = state.value
        mutableState.value = current.copy(
            focusedIndex = moveGridFocus(current.focusedIndex, direction, current.results.size, columns)
        )
    }

    fun close() {
        generation++
        searchJob?.cancel()
        scope.cancel()
    }
}
