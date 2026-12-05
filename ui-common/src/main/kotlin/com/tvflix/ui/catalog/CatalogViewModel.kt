package com.tvflix.ui.catalog

import com.tvflix.shared.catalog.CatalogRepository
import com.tvflix.shared.mock.MockCatalogRepository
import com.tvflix.shared.model.CatalogCategory
import com.tvflix.shared.model.CatalogFilter
import com.tvflix.shared.model.CatalogGenre
import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.CatalogSource
import com.tvflix.shared.model.ContentType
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

data class CatalogUiState(
    val contentType: ContentType = ContentType.MOVIE,
    val source: CatalogSource = CatalogSource.TORRENTGAMES,
    val filter: CatalogFilter = CatalogFilter.New,
    val years: List<Int> = emptyList(),
    val categories: List<CatalogCategory> = emptyList(),
    val items: List<CatalogItem> = emptyList(),
    val page: Int = 0,
    val hasNext: Boolean = true,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val error: String? = null,
    val focusedIndex: Int = 0
)

internal fun categoryFilter(source: CatalogSource, category: CatalogCategory): CatalogFilter =
    if (source == CatalogSource.RUTOR) {
        CatalogGenre.entries.getOrNull(category.forumId - 1)
            ?.let { CatalogFilter.Genre(it.slug) }
            ?: CatalogFilter.Forum(category.forumId, category.title)
    } else {
        CatalogFilter.Forum(category.forumId, category.title)
    }

enum class GridDirection { LEFT, RIGHT, UP, DOWN }

fun moveGridFocus(
    currentIndex: Int,
    direction: GridDirection,
    itemCount: Int,
    columns: Int = 4
): Int {
    if (itemCount == 0) return 0
    require(columns > 0) { "columns must be positive" }
    val candidate = when (direction) {
        GridDirection.LEFT -> currentIndex - 1
        GridDirection.RIGHT -> currentIndex + 1
        GridDirection.UP -> currentIndex - columns
        GridDirection.DOWN -> currentIndex + columns
    }
    return candidate.coerceIn(0, itemCount - 1)
}

class CatalogViewModel(
    private val repository: CatalogRepository = MockCatalogRepository(),
    initialSource: CatalogSource = CatalogSource.TORRENTGAMES,
    initialContentType: ContentType = ContentType.MOVIE,
    initialFilter: CatalogFilter = CatalogFilter.New,
    private val onSelectionChanged: (ContentType, CatalogFilter) -> Unit = { _, _ -> },
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
) {
    private val mutableState = MutableStateFlow(
        CatalogUiState(
            contentType = initialContentType,
            source = initialSource,
            filter = initialFilter,
            categories = loadCategories(initialSource, initialContentType)
        )
    )
    val state: StateFlow<CatalogUiState> = mutableState.asStateFlow()
    private var loadJob: Job? = null
    private var generation = 0

    init {
        reload()
    }

    fun selectContentType(type: ContentType) {
        if (type == state.value.contentType) return
        val filter = CatalogFilter.New
        mutableState.value = state.value.copy(
            contentType = type,
            filter = filter,
            categories = loadCategories(state.value.source, type)
        )
        onSelectionChanged(type, filter)
        reload()
    }

    fun selectSource(source: CatalogSource) {
        if (source == state.value.source) return
        val filter = CatalogFilter.New
        mutableState.value = state.value.copy(
            source = source,
            filter = filter,
            categories = loadCategories(source, state.value.contentType)
        )
        onSelectionChanged(state.value.contentType, filter)
        reload()
    }

    fun syncSource(source: CatalogSource) {
        if (source == state.value.source) {
            mutableState.value = state.value.copy(
                categories = loadCategories(source, state.value.contentType)
            )
        } else {
            selectSource(source)
        }
    }

    private fun loadCategories(source: CatalogSource, type: ContentType): List<CatalogCategory> =
        when (source) {
            CatalogSource.RUTOR -> CatalogGenre.entries.mapIndexed { index, genre ->
                CatalogCategory(forumId = index + 1, title = genre.displayName)
            }
            CatalogSource.RUTRACKER, CatalogSource.TORRENTGAMES -> repository.categories(type)
        }

    fun selectFilter(filter: CatalogFilter) {
        if (filter == state.value.filter) return
        mutableState.value = state.value.copy(filter = filter)
        onSelectionChanged(state.value.contentType, filter)
        reload()
    }

    fun moveFocus(direction: GridDirection, columns: Int = 4) {
        val current = state.value
        mutableState.value = current.copy(
            focusedIndex = moveGridFocus(current.focusedIndex, direction, current.items.size, columns)
        )
    }

    fun loadNextPage() {
        val current = state.value
        if (current.isLoading || current.isLoadingMore || !current.hasNext || current.items.isEmpty()) return

        val requestGeneration = generation
        val contentType = current.contentType
        val filter = current.filter
        val nextPage = current.page + 1
        mutableState.value = current.copy(isLoadingMore = true, error = null)
        loadJob = scope.launch {
            try {
                val result = repository.itemsPage(contentType, filter, nextPage)
                val enrichedItems = repository.enrichPeers(result.items)
                if (requestGeneration != generation) return@launch
                val items = (state.value.items + enrichedItems).distinctBy { it.id }
                mutableState.value = state.value.copy(
                    items = items,
                    page = result.page,
                    hasNext = result.hasNext,
                    isLoadingMore = false,
                    focusedIndex = state.value.focusedIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (requestGeneration != generation) return@launch
                mutableState.value = state.value.copy(
                    isLoadingMore = false,
                    error = error.message ?: "Не удалось загрузить следующую страницу"
                )
            }
        }
    }

    fun reload() {
        loadJob?.cancel()
        generation++
        val requestGeneration = generation
        val contentType = state.value.contentType
        val filter = state.value.filter
        mutableState.value = state.value.copy(
            items = emptyList(),
            page = 0,
            hasNext = true,
            isLoading = true,
            isLoadingMore = false,
            error = null,
            focusedIndex = 0
        )
        loadJob = scope.launch {
            try {
                val years = repository.years(contentType).sortedDescending()
                val result = repository.itemsPage(contentType, filter, 1)
                val items = repository.enrichPeers(result.items).distinctBy { it.id }
                if (requestGeneration != generation) return@launch
                mutableState.value = state.value.copy(
                    years = years,
                    items = items,
                    page = result.page,
                    hasNext = result.hasNext,
                    isLoading = false,
                    focusedIndex = 0
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (requestGeneration != generation) return@launch
                mutableState.value = state.value.copy(
                    isLoading = false,
                    isLoadingMore = false,
                    error = error.message ?: "Не удалось загрузить каталог"
                )
            }
        }
    }

    fun close() {
        generation++
        loadJob?.cancel()
        scope.cancel()
    }
}
