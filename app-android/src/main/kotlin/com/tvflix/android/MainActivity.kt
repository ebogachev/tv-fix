package com.tvflix.android

import android.os.Bundle
import android.os.StatFs
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import androidx.tv.material3.MaterialTheme
import com.tvflix.android.player.TorrServePreloadOpener
import com.tvflix.ui.TvFlixApp
import com.tvflix.ui.catalog.CatalogViewModel
import com.tvflix.ui.navigation.AppNavigationViewModel
import com.tvflix.ui.player.PlaybackViewModel
import com.tvflix.ui.search.SearchViewModel
import com.tvflix.ui.settings.SettingsViewModel

class MainActivity : ComponentActivity() {
    private val dependencies by lazy { AndroidDependencies(applicationContext) }
    private val navigationViewModel = AppNavigationViewModel()
    private val catalogViewModel by lazy {
        CatalogViewModel(
            repository = dependencies.catalogRepository,
            initialSource = dependencies.sourceSettings.source,
            initialContentType = dependencies.sourceSettings.contentType,
            initialFilter = dependencies.sourceSettings.filter,
            onSelectionChanged = dependencies::saveNavigationSettings
        )
    }
    private val searchViewModel by lazy {
        SearchViewModel(repository = dependencies.catalogRepository)
    }
    private val settingsViewModel by lazy {
        SettingsViewModel(
            freeDiskBytes = StatFs(dependencies.cacheDir.absolutePath).availableBytes,
            initialSourceSettings = dependencies.sourceSettings,
            accessChecker = dependencies::checkRutrackerAccess
        )
    }
    private val playbackViewModel by lazy {
        PlaybackViewModel(
            engine = dependencies.engineRepository,
            player = dependencies.player,
            preloadOpener = TorrServePreloadOpener(dependencies.engineRepository),
            magnetResolver = dependencies::resolveMagnet
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                LaunchedEffect(Unit) {
                    settingsViewModel.state
                        .map { it.sourceSettings }
                        .distinctUntilChanged()
                        .collect { settings ->
                            dependencies.applySourceSettings(settings)
                            catalogViewModel.syncSource(settings.source)
                            catalogViewModel.reload()
                        }
                }
                TvFlixApp(
                    catalogViewModel = catalogViewModel,
                    searchViewModel = searchViewModel,
                    navigationViewModel = navigationViewModel,
                    playbackViewModel = playbackViewModel,
                    settingsViewModel = settingsViewModel
                )
            }
        }
    }

    override fun onBackPressed() {
        if (!navigationViewModel.back()) super.onBackPressed()
    }

    override fun onDestroy() {
        playbackViewModel.close()
        catalogViewModel.close()
        searchViewModel.close()
        super.onDestroy()
    }
}
