package com.tvflix.ui.catalog

import com.tvflix.shared.catalog.CatalogRepository
import com.tvflix.shared.mock.MockCatalogRepository
import com.tvflix.shared.model.CatalogFilter
import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.ContentType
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
    val filter: CatalogFilter = CatalogFilter.New,
    val years: List<Int> = emptyList(),
    val items: List<CatalogItem> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
    val focusedIndex: Int = 0
)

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
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
) {
    private val mutableState = MutableStateFlow(CatalogUiState())
    val state: StateFlow<CatalogUiState> = mutableState.asStateFlow()
    private var loadJob: Job? = null

    init {
        reload()
    }

    fun selectContentType(type: ContentType) {
        if (type == state.value.contentType) return
        mutableState.value = state.value.copy(
            contentType = type,
            filter = CatalogFilter.New,
            focusedIndex = 0
        )
        reload()
    }

    fun selectFilter(filter: CatalogFilter) {
        if (filter == state.value.filter) return
        mutableState.value = state.value.copy(filter = filter, focusedIndex = 0)
        reload()
    }

    fun moveFocus(direction: GridDirection, columns: Int = 4) {
        val current = state.value
        mutableState.value = current.copy(
            focusedIndex = moveGridFocus(current.focusedIndex, direction, current.items.size, columns)
        )
    }

    fun reload() {
        loadJob?.cancel()
        val contentType = state.value.contentType
        val filter = state.value.filter
        loadJob = scope.launch {
            mutableState.value = state.value.copy(isLoading = true, error = null)
            try {
                val years = repository.years(contentType).sortedDescending()
                val items = repository.items(contentType, filter)
                mutableState.value = state.value.copy(
                    years = years,
                    items = items,
                    isLoading = false,
                    focusedIndex = state.value.focusedIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
                )
            } catch (error: Exception) {
                mutableState.value = state.value.copy(
                    isLoading = false,
                    error = error.message ?: "Не удалось загрузить каталог"
                )
            }
        }
    }

    fun close() {
        scope.cancel()
    }
}
