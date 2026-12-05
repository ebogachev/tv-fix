package com.tvflix.ui.search

import com.tvflix.shared.catalog.CatalogRepository
import com.tvflix.shared.mock.MockCatalogRepository
import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.ContentType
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
    val contentType: ContentType? = null,
    val year: Int? = null,
    val years: List<Int> = emptyList(),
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
    private var allResults: List<CatalogItem> = emptyList()

    fun updateQuery(query: String) {
        mutableState.value = state.value.copy(query = query)
    }

    fun search() {
        searchJob?.cancel()
        generation++
        val requestGeneration = generation
        val query = state.value.query.trim()
        if (query.isEmpty()) {
            allResults = emptyList()
            mutableState.value = state.value.copy(
                years = emptyList(),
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
                val results = repository.enrichPeers(
                    repository.search(query, state.value.contentType)
                ).distinctBy { it.id }
                if (requestGeneration != generation) return@launch
                allResults = results
                val years = results.mapNotNull { it.year }.distinct().sortedDescending()
                val year = state.value.year?.takeIf { it in years }
                mutableState.value = state.value.copy(
                    year = year,
                    years = years,
                    results = filterByYear(results, year),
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

    fun selectContentType(type: ContentType?) {
        if (type == state.value.contentType) return
        mutableState.value = state.value.copy(contentType = type, year = null)
        search()
    }

    fun selectYear(year: Int?) {
        if (year == state.value.year) return
        mutableState.value = state.value.copy(
            year = year,
            results = filterByYear(allResults, year),
            focusedIndex = 0
        )
    }

    private fun filterByYear(items: List<CatalogItem>, year: Int?): List<CatalogItem> =
        if (year == null) items else items.filter { it.year == year }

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
