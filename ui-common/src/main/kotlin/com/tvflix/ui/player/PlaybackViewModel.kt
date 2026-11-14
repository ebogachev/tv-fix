package com.tvflix.ui.player

import com.tvflix.shared.cache.CachePolicy
import com.tvflix.shared.engine.EngineRepository
import com.tvflix.shared.mock.MockEngineRepository
import com.tvflix.shared.model.CacheSettings
import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.player.Player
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

sealed interface PlaybackUiState {
    data object Idle : PlaybackUiState
    data class Preloading(
        val title: String,
        val progress: Float,
        val cacheBytes: Long
    ) : PlaybackUiState

    data class Playing(val streamUrl: String, val title: String) : PlaybackUiState
    data class Error(val message: String) : PlaybackUiState
}

class MockPlayer : Player {
    data class Request(val streamUrl: String, val title: String)

    val requests = mutableListOf<Request>()
    var stopCount: Int = 0
        private set

    override suspend fun play(streamUrl: String, title: String) {
        requests += Request(streamUrl, title)
    }

    override suspend fun stop() {
        stopCount++
    }
}

class PlaybackViewModel(
    private val engine: EngineRepository = MockEngineRepository(),
    private val player: Player = MockPlayer(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
) {
    private val mutableState = MutableStateFlow<PlaybackUiState>(PlaybackUiState.Idle)
    val state: StateFlow<PlaybackUiState> = mutableState.asStateFlow()
    private var playbackJob: Job? = null

    fun watch(item: CatalogItem, settings: CacheSettings, freeDiskBytes: Long) {
        playbackJob?.cancel()
        playbackJob = scope.launch {
            val initialCache = CachePolicy.resolve(settings, item.sizeBytes, freeDiskBytes)
            mutableState.value = PlaybackUiState.Preloading(item.title, 0f, initialCache)
            try {
                engine.startServer()
                val info = engine.add(item.magnet)
                engine.awaitMetadata(info.hash)
                val file = info.files.firstOrNull() ?: engine.files(info.hash).first()
                val cacheBytes = CachePolicy.resolve(settings, file.sizeBytes, freeDiskBytes)
                engine.setCacheSizeBytes(cacheBytes)
                mutableState.value = PlaybackUiState.Preloading(item.title, 0f, cacheBytes)
                engine.preloadProgress(info.hash).collect { progress ->
                    mutableState.value = PlaybackUiState.Preloading(
                        title = item.title,
                        progress = progress.coerceIn(0f, 1f),
                        cacheBytes = cacheBytes
                    )
                }
                val streamUrl = engine.streamUrl(info.hash, file.index)
                player.play(streamUrl, item.title)
                mutableState.value = PlaybackUiState.Playing(streamUrl, item.title)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                mutableState.value = PlaybackUiState.Error(error.message ?: "Не удалось начать воспроизведение")
            }
        }
    }

    fun cancelPreload() {
        playbackJob?.cancel()
        mutableState.value = PlaybackUiState.Idle
    }

    fun stop() {
        playbackJob?.cancel()
        scope.launch {
            player.stop()
            mutableState.value = PlaybackUiState.Idle
        }
    }

    fun close() {
        scope.cancel()
    }
}
