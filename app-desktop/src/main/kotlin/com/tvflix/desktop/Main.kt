package com.tvflix.desktop

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.tvflix.engine.TorrServeEngineRepository
import com.tvflix.desktop.gamepad.GamepadActionHandler
import com.tvflix.desktop.gamepad.GamepadAppAction
import com.tvflix.desktop.gamepad.GamepadController
import com.tvflix.desktop.gamepad.JsGamepadReader
import com.tvflix.desktop.rutracker.RutrackerLoginWindow
import com.tvflix.shared.model.ContentType
import com.tvflix.ui.TvFlixApp
import com.tvflix.ui.catalog.CatalogViewModel
import com.tvflix.ui.navigation.AppNavigationViewModel
import com.tvflix.ui.player.NoopPreloadOpener
import com.tvflix.ui.player.PlaybackUiState
import com.tvflix.ui.player.PlaybackViewModel
import com.tvflix.ui.search.SearchViewModel
import com.tvflix.ui.settings.SettingsViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking

fun main() {
    System.setProperty("java.net.preferIPv4Stack", "true")
    application {
    val dependencies = remember { DesktopDependencies.create() }
    val catalogViewModel = remember {
        CatalogViewModel(
            repository = dependencies.catalogRepository,
            initialSource = dependencies.sourceSettings.source,
            initialContentType = dependencies.sourceSettings.contentType,
            initialFilter = dependencies.sourceSettings.filter,
            onSelectionChanged = dependencies.settingsStore::saveNavigationSettings,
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
            historyStore = dependencies.playbackHistoryStore,
            variantLoader = dependencies::variants,
            magnetResolver = { item -> dependencies.resolveMagnet(item) },
            variantMagnetResolver = { item, variant -> dependencies.resolveMagnet(item, variant.id) },
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        )
    }
    val settingsViewModel = remember {
        SettingsViewModel(
            freeDiskBytes = dependencies.cacheDir.usableSpace,
            initialSourceSettings = dependencies.sourceSettings,
            accessChecker = dependencies::checkRutrackerAccess
        )
    }
    val navigationViewModel = remember {
        AppNavigationViewModel(
            repository = dependencies.catalogRepository,
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        )
    }

    val gamepadController = remember {
        GamepadController(
            actionHandler = object : GamepadActionHandler {
                override fun isPlaying(): Boolean =
                    playbackViewModel.state.value is PlaybackUiState.Playing

                override fun perform(action: GamepadAppAction) {
                    when (action) {
                        GamepadAppAction.OPEN_SEARCH -> navigationViewModel.openSearch()
                        GamepadAppAction.OPEN_SETTINGS -> navigationViewModel.openSettings()
                        GamepadAppAction.GO_HOME -> while (navigationViewModel.back()) {
                        }
                        GamepadAppAction.NEXT_CONTENT_TYPE -> {
                            val next = if (catalogViewModel.state.value.contentType == ContentType.MOVIE) {
                                ContentType.SERIES
                            } else {
                                ContentType.MOVIE
                            }
                            catalogViewModel.selectContentType(next)
                        }
                        GamepadAppAction.STOP_PLAYBACK -> playbackViewModel.stop()
                    }
                }
            }
        )
    }
    val gamepadReader = remember { JsGamepadReader(onEvent = gamepadController::onEvent) }
    val gamepadActive by gamepadController.active.collectAsState()

    DisposableEffect(Unit) {
        gamepadReader.start()
        onDispose {
            gamepadReader.stop()
            gamepadController.stop()
        }
    }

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

    DisposableEffect(Unit) {
        onDispose {
            playbackViewModel.cancelPreload()
            catalogViewModel.close()
            searchViewModel.close()
            runBlocking {
                playbackViewModel.savePlaybackPosition()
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
            navigationViewModel = navigationViewModel,
            searchViewModel = searchViewModel,
            playbackViewModel = playbackViewModel,
            settingsViewModel = settingsViewModel,
            gamepadActive = gamepadActive,
            onBrowserLogin = {
                RutrackerLoginWindow(
                    onSuccess = { result ->
                        settingsViewModel.applyBrowserLogin(
                            bbData = result.bbData,
                            bbSession = result.bbSession,
                            cfClearance = result.cfClearance,
                            userAgent = result.userAgent
                        )
                    },
                    onError = { message -> settingsViewModel.setBrowserLoginError(message) }
                ).open()
            }
        )
    }
    }
}
