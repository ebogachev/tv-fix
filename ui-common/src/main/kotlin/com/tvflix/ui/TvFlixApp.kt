package com.tvflix.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.tvflix.ui.catalog.CatalogViewModel
import com.tvflix.ui.catalog.HomeScreen
import com.tvflix.ui.details.DetailsScreen
import com.tvflix.ui.history.HistoryScreen
import com.tvflix.ui.input.GamepadHintsBar
import com.tvflix.ui.input.NavigationHints
import com.tvflix.ui.input.PlaybackHints
import com.tvflix.ui.input.SearchHints
import com.tvflix.ui.navigation.AppNavigationViewModel
import com.tvflix.ui.navigation.AppScreen
import com.tvflix.ui.player.PlaybackUiState
import com.tvflix.ui.player.PlaybackViewModel
import com.tvflix.ui.search.SearchScreen
import com.tvflix.ui.search.SearchViewModel
import com.tvflix.ui.settings.SettingsScreen
import com.tvflix.ui.settings.SettingsViewModel

@Composable
fun TvFlixApp(
    catalogViewModel: CatalogViewModel = remember { CatalogViewModel() },
    searchViewModel: SearchViewModel = remember { SearchViewModel() },
    navigationViewModel: AppNavigationViewModel = remember { AppNavigationViewModel() },
    playbackViewModel: PlaybackViewModel = remember { PlaybackViewModel() },
    settingsViewModel: SettingsViewModel = remember { SettingsViewModel() },
    onBrowserLogin: (() -> Unit)? = null,
    gamepadActive: Boolean = false
) {
    val catalogState by catalogViewModel.state.collectAsState()
    val searchState by searchViewModel.state.collectAsState()
    val screen by navigationViewModel.screen.collectAsState()
    val detailsState by navigationViewModel.detailsState.collectAsState()
    val playbackState by playbackViewModel.state.collectAsState()
    val historyEntries by playbackViewModel.history.collectAsState()
    val settingsState by settingsViewModel.state.collectAsState()
    val currentItem = (screen as? AppScreen.Details)?.item ?: navigationViewModel.selectedItem
    val fileSizeBytes = currentItem?.sizeBytes ?: 2L * 1024 * 1024 * 1024

    MaterialTheme(colorScheme = darkColorScheme()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Surface(modifier = Modifier.weight(1f)) {
            when (val currentScreen = screen) {
                AppScreen.Home -> HomeScreen(
                    state = catalogState,
                    searchQuery = searchState.query,
                    onSearchQueryChanged = searchViewModel::updateQuery,
                    onSearch = {
                        searchViewModel.search()
                        navigationViewModel.openSearch()
                    },
                    onContentTypeSelected = catalogViewModel::selectContentType,
                    onFilterSelected = catalogViewModel::selectFilter,
                    onMoveFocus = catalogViewModel::moveFocus,
                    onLoadNextPage = catalogViewModel::loadNextPage,
                    onItemSelected = navigationViewModel::openDetails,
                    onOpenSettings = navigationViewModel::openSettings,
                    onOpenHistory = navigationViewModel::openHistory
                )
                AppScreen.Search -> SearchScreen(
                    state = searchState,
                    onQueryChanged = searchViewModel::updateQuery,
                    onSearch = searchViewModel::search,
                    onContentTypeSelected = searchViewModel::selectContentType,
                    onYearSelected = searchViewModel::selectYear,
                    onMoveFocus = searchViewModel::moveFocus,
                    onItemSelected = navigationViewModel::openDetails,
                    onBack = navigationViewModel::back
                )
                is AppScreen.Details -> DetailsScreen(
                    item = detailsState?.item ?: currentScreen.item,
                    playbackState = playbackState,
                    detailsLoading = detailsState?.isLoadingDetails == true,
                    detailsError = detailsState?.detailsError,
                    resumePositionSeconds = playbackViewModel.resumePosition(
                        detailsState?.item ?: currentScreen.item
                    ),
                    onQualitySelected = playbackViewModel::selectQuality,
                    onFileSelected = playbackViewModel::selectFile,
                    onWatch = {
                        playbackViewModel.watch(
                            item = detailsState?.item ?: currentScreen.item,
                            settings = settingsState.settings,
                            freeDiskBytes = settingsState.freeDiskBytes
                        )
                    },
                    onResume = {
                        playbackViewModel.resume(
                            item = detailsState?.item ?: currentScreen.item,
                            settings = settingsState.settings,
                            freeDiskBytes = settingsState.freeDiskBytes
                        )
                    },
                    onCancelPreload = playbackViewModel::cancelPreload,
                    onBack = {
                        playbackViewModel.cancelPreload()
                        navigationViewModel.back()
                    },
                    onOpenSettings = navigationViewModel::openSettings,
                    onPlayAll = playbackViewModel::playAll,
                    lastWatchedFileIndex = playbackViewModel.lastWatchedEntry(
                        detailsState?.item ?: currentScreen.item
                    )?.file?.index
                )
                AppScreen.History -> HistoryScreen(
                    entries = historyEntries,
                    onOpen = navigationViewModel::openDetails,
                    onRemove = playbackViewModel::removeHistory,
                    onBack = navigationViewModel::back
                )
                AppScreen.Settings -> SettingsScreen(
                    state = settingsState,
                    fileSizeBytes = fileSizeBytes,
                    resolvedCacheBytes = settingsViewModel.resolvedCacheBytes(fileSizeBytes),
                    onAutoChanged = settingsViewModel::setAutoCache,
                    onManualMbChanged = settingsViewModel::setManualCacheMb,
                    onSourceChanged = { source ->
                        settingsViewModel.selectSource(source)
                        catalogViewModel.selectSource(source)
                    },
                    onBbDataChanged = settingsViewModel::setBbData,
                    onCfClearanceChanged = settingsViewModel::setCfClearance,
                    onUserAgentChanged = settingsViewModel::setUserAgent,
                    onCheckAccess = settingsViewModel::checkAccess,
                    onBack = { navigationViewModel.back() },
                    onBrowserLogin = onBrowserLogin
                )
            }
            }
            if (gamepadActive) {
                GamepadHintsBar(
                    hints = when {
                        playbackState is PlaybackUiState.Playing -> PlaybackHints
                        screen is AppScreen.Search -> SearchHints
                        else -> NavigationHints
                    }
                )
            }
        }
    }
}
