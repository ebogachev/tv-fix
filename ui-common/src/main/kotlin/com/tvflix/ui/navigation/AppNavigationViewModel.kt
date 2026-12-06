package com.tvflix.ui.navigation

import com.tvflix.shared.catalog.CatalogRepository
import com.tvflix.shared.mock.MockCatalogRepository
import com.tvflix.shared.model.CatalogItem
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

sealed interface AppScreen {
    data object Home : AppScreen
    data object Search : AppScreen
    data class Details(val item: CatalogItem) : AppScreen
    data object Settings : AppScreen
    data object History : AppScreen
}

data class DetailsUiState(
    val item: CatalogItem,
    val isLoadingDetails: Boolean = false,
    val detailsError: String? = null
)

class AppNavigationViewModel(
    private val repository: CatalogRepository = MockCatalogRepository(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
) {
    private val mutableScreen = MutableStateFlow<AppScreen>(AppScreen.Home)
    val screen: StateFlow<AppScreen> = mutableScreen.asStateFlow()
    private val mutableDetailsState = MutableStateFlow<DetailsUiState?>(null)
    val detailsState: StateFlow<DetailsUiState?> = mutableDetailsState.asStateFlow()
    private val previousScreens = mutableListOf<AppScreen>()
    private var detailsJob: Job? = null
    private var detailsGeneration = 0

    val selectedItem: CatalogItem?
        get() = previousScreens.filterIsInstance<AppScreen.Details>().lastOrNull()?.item
            ?: (screen.value as? AppScreen.Details)?.item

    fun openDetails(item: CatalogItem) {
        navigate(AppScreen.Details(item))
        loadDetails(item)
    }

    fun openSearch() {
        if (screen.value != AppScreen.Search) navigate(AppScreen.Search)
    }

    fun openSettings() {
        if (screen.value != AppScreen.Settings) navigate(AppScreen.Settings)
    }

    fun openHistory() {
        if (screen.value != AppScreen.History) navigate(AppScreen.History)
    }

    fun back(): Boolean {
        val previous = previousScreens.removeLastOrNull() ?: return false
        mutableScreen.value = previous
        if (previous !is AppScreen.Details) clearDetails()
        return true
    }

    fun close() {
        clearDetails()
        scope.cancel()
    }

    private fun navigate(screen: AppScreen) {
        previousScreens += mutableScreen.value
        mutableScreen.value = screen
    }

    private fun loadDetails(item: CatalogItem) {
        detailsJob?.cancel()
        val requestGeneration = ++detailsGeneration
        mutableDetailsState.value = DetailsUiState(item = item, isLoadingDetails = true)
        detailsJob = scope.launch {
            try {
                val full = repository.details(item)
                if (requestGeneration != detailsGeneration) return@launch
                mutableDetailsState.value = DetailsUiState(item = full)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (requestGeneration != detailsGeneration) return@launch
                mutableDetailsState.value = DetailsUiState(
                    item = item,
                    detailsError = error.message ?: "Не удалось загрузить описание"
                )
            }
        }
    }

    private fun clearDetails() {
        detailsGeneration++
        detailsJob?.cancel()
        detailsJob = null
        mutableDetailsState.value = null
    }
}
