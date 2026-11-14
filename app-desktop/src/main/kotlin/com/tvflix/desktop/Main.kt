package com.tvflix.desktop

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.tvflix.catalog.RutorCatalogRepository
import com.tvflix.engine.TorrServeEngineRepository
import com.tvflix.ui.TvFlixApp
import com.tvflix.ui.catalog.CatalogViewModel
import com.tvflix.ui.player.NoopPreloadOpener
import com.tvflix.ui.player.PlaybackViewModel
import com.tvflix.ui.search.SearchViewModel
import com.tvflix.ui.settings.SettingsViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking

fun main() = application {
    val dependencies = remember { DesktopDependencies.create() }
    val catalogViewModel = remember {
        CatalogViewModel(
            repository = dependencies.catalogRepository,
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        )
    }
    val searchViewModel = remember {
        SearchViewModel(
            repository = dependencies.catalogRepository,
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        )
    }
    val playbackViewModel = remember {
        PlaybackViewModel(
            engine = dependencies.engineRepository,
            player = dependencies.player,
            preloadOpener = (dependencies.engineRepository as? TorrServeEngineRepository)
                ?.let(::TorrServePreloadOpener)
                ?: NoopPreloadOpener,
            magnetResolver = { item ->
                (dependencies.catalogRepository as? RutorCatalogRepository)?.resolveMagnet(item)
            },
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        )
    }
    val settingsViewModel = remember { SettingsViewModel(dependencies.cacheDir.usableSpace) }

    DisposableEffect(Unit) {
        onDispose {
            playbackViewModel.cancelPreload()
            catalogViewModel.close()
            searchViewModel.close()
            runBlocking {
                dependencies.player.stop()
                dependencies.engineRepository.stopServer()
            }
            playbackViewModel.close()
            dependencies.close()
        }
    }

    Window(
        onCloseRequest = ::exitApplication,
        title = "TV-Flix",
        state = rememberWindowState(size = DpSize(1920.dp, 1080.dp))
    ) {
        TvFlixApp(
            catalogViewModel = catalogViewModel,
            searchViewModel = searchViewModel,
            playbackViewModel = playbackViewModel,
            settingsViewModel = settingsViewModel
        )
    }
}
