package com.tvflix.ui.navigation

import com.tvflix.shared.model.CatalogItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface AppScreen {
    data object Home : AppScreen
    data object Search : AppScreen
    data class Details(val item: CatalogItem) : AppScreen
    data object Settings : AppScreen
}

class AppNavigationViewModel {
    private val mutableScreen = MutableStateFlow<AppScreen>(AppScreen.Home)
    val screen: StateFlow<AppScreen> = mutableScreen.asStateFlow()
    private val previousScreens = mutableListOf<AppScreen>()

    val selectedItem: CatalogItem?
        get() = previousScreens.filterIsInstance<AppScreen.Details>().lastOrNull()?.item
            ?: (screen.value as? AppScreen.Details)?.item

    fun openDetails(item: CatalogItem) {
        navigate(AppScreen.Details(item))
    }

    fun openSearch() {
        if (screen.value != AppScreen.Search) navigate(AppScreen.Search)
    }

    fun openSettings() {
        if (screen.value != AppScreen.Settings) navigate(AppScreen.Settings)
    }

    fun back(): Boolean {
        val previous = previousScreens.removeLastOrNull() ?: return false
        mutableScreen.value = previous
        return true
    }

    private fun navigate(screen: AppScreen) {
        previousScreens += mutableScreen.value
        mutableScreen.value = screen
    }
}
