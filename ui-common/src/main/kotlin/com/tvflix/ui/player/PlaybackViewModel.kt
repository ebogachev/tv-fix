package com.tvflix.ui.player

import com.tvflix.shared.cache.CachePolicy
import com.tvflix.shared.engine.EngineRepository
import com.tvflix.shared.mock.MockEngineRepository
import com.tvflix.shared.model.CacheSettings
import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.TorrentFile
import com.tvflix.shared.model.TorrentVariant
import com.tvflix.shared.player.Player
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import java.util.concurrent.TimeoutException

sealed interface PlaybackUiState {
    data object Idle : PlaybackUiState
    data class SelectingQuality(val title: String, val variants: List<TorrentVariant>) : PlaybackUiState
    data class SelectingFile(val title: String, val files: List<TorrentFile>) : PlaybackUiState
    data class Preloading(
        val title: String,
        val progress: Float,
        val cacheBytes: Long,
        val downloadSpeedBytesPerSecond: Long = 0,
        val connectedSeeds: Int = 0
    ) : PlaybackUiState

    data class Playing(
        val streamUrl: String,
        val title: String,
        val queuePosition: Int = 1,
        val queueSize: Int = 1
    ) : PlaybackUiState
    data class Error(val message: String) : PlaybackUiState
}

fun interface PreloadHandle {
    fun close()
}

fun interface PreloadOpener {
    suspend fun open(hash: String, fileIndex: Int): PreloadHandle
}

object NoopPreloadOpener : PreloadOpener {
    override suspend fun open(hash: String, fileIndex: Int): PreloadHandle = object : PreloadHandle {
        override fun close() = Unit
    }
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
    private val preloadOpener: PreloadOpener = NoopPreloadOpener,
    private val historyStore: PlaybackHistoryStore = NoopPlaybackHistoryStore,
    private val variantLoader: suspend (CatalogItem) -> List<TorrentVariant> = { emptyList() },
    private val magnetResolver: suspend (CatalogItem) -> String? = { null },
    private val variantMagnetResolver: suspend (CatalogItem, TorrentVariant) -> String? = { _, _ -> null },
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
) {
    private val mutableState = MutableStateFlow<PlaybackUiState>(PlaybackUiState.Idle)
    val state: StateFlow<PlaybackUiState> = mutableState.asStateFlow()
    private val mutableHistory = MutableStateFlow(
        historyStore.all().sortedByDescending { it.updatedAtMillis }
    )
    val history: StateFlow<List<PlaybackHistoryEntry>> = mutableHistory.asStateFlow()
    private var playbackJob: Job? = null
    private var historyJob: Job? = null
    private var pendingSelection: PendingSelection? = null
    private var pendingQualitySelection: PendingQualitySelection? = null
    private var activePlayback: ActivePlayback? = null

    fun resumePosition(item: CatalogItem): Long? =
        historyStore.get(item.id)?.positionSeconds?.takeIf { it >= MIN_RESUME_POSITION_SECONDS }

    fun watch(item: CatalogItem, settings: CacheSettings, freeDiskBytes: Long) {
        startWatch(item, settings, freeDiskBytes)
    }

    fun resume(item: CatalogItem, settings: CacheSettings, freeDiskBytes: Long) {
        startWatch(item, settings, freeDiskBytes, historyStore.get(item.id))
    }

    private fun startWatch(
        item: CatalogItem,
        settings: CacheSettings,
        freeDiskBytes: Long,
        resumeEntry: PlaybackHistoryEntry? = null,
        variant: TorrentVariant? = null
    ) {
        playbackJob?.cancel()
        historyJob?.cancel()
        pendingSelection = null
        pendingQualitySelection = null
        playbackJob = scope.launch {
            val initialCache = CachePolicy.resolve(settings, item.sizeBytes, freeDiskBytes)
            mutableState.value = PlaybackUiState.Preloading(item.title, 0f, initialCache)
            try {
                if (variant == null && item.magnet.isBlank()) {
                    val variants = variantLoader(item)
                    if (variants.size > 1) {
                        pendingQualitySelection = PendingQualitySelection(item, settings, freeDiskBytes)
                        mutableState.value = PlaybackUiState.SelectingQuality(item.title, variants)
                        return@launch
                    }
                }
                val magnet = resolveMagnet(item, variant)
                engine.startServer()
                val info = engine.add(magnet)
                engine.awaitMetadata(info.hash)
                val files = engine.files(info.hash)
                val videoFiles = files.filter(::isVideoFile).ifEmpty { files }
                if (videoFiles.isEmpty()) throw PlaybackException("В раздаче нет доступных файлов")
                val pending = PendingSelection(item, magnet, info.hash, videoFiles, settings, freeDiskBytes)
                val resumeFile = videoFiles.firstOrNull { it.index == resumeEntry?.file?.index }
                if (resumeFile != null) {
                    preloadAndPlay(pending, resumeFile, resumeEntry?.positionSeconds ?: 0)
                } else if (videoFiles.size > 1) {
                    pendingSelection = pending
                    mutableState.value = PlaybackUiState.SelectingFile(item.title, videoFiles)
                } else {
                    preloadAndPlay(pending, videoFiles.single())
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                showError(error)
            }
        }
    }

    fun selectQuality(variant: TorrentVariant) {
        val pending = pendingQualitySelection ?: return
        val state = state.value
        if (state !is PlaybackUiState.SelectingQuality || state.variants.none { it.id == variant.id }) return
        startWatch(pending.item, pending.settings, pending.freeDiskBytes, variant = variant)
    }

    fun selectFile(file: TorrentFile) {
        val pending = pendingSelection ?: return
        if (pending.files.none { it.index == file.index }) return
        pendingSelection = null
        // Показываем загрузку сразу, до обращения к движку, чтобы клик был заметен.
        mutableState.value = PlaybackUiState.Preloading(
            pending.item.title, 0f,
            CachePolicy.resolve(pending.settings, file.sizeBytes, pending.freeDiskBytes)
        )
        playbackJob = scope.launch {
            try {
                preloadAndPlay(pending, file)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                showError(error)
            }
        }
    }

    /** Проигрывает все файлы раздачи плейлистом, начиная с последней просмотренной серии. */
    fun playAll() {
        val pending = pendingSelection ?: return
        pendingSelection = null
        mutableState.value = PlaybackUiState.Preloading(
            pending.item.title, 0f,
            CachePolicy.resolve(pending.settings, pending.files.first().sizeBytes, pending.freeDiskBytes)
        )
        playbackJob = scope.launch {
            try {
                playPlaylist(pending)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                showError(error)
            }
        }
    }

    fun lastWatchedEntry(item: CatalogItem): PlaybackHistoryEntry? = historyStore.get(item.id)

    fun removeHistory(itemId: String) {
        historyStore.remove(itemId)
        mutableHistory.value = mutableHistory.value.filterNot { it.itemId == itemId }
    }

    private suspend fun playPlaylist(pending: PendingSelection) {
        val queue = pending.files.sortedBy { it.name.substringAfterLast('/').lowercase() }
        val lastWatched = historyStore.get(pending.item.id)
        val startIndex = queue.indexOfFirst { it.index == lastWatched?.file?.index }.coerceAtLeast(0)
        val playlist = queue.drop(startIndex)
        val resumeSeconds = lastWatched?.positionSeconds?.takeIf { it >= MIN_RESUME_POSITION_SECONDS } ?: 0
        val cacheBytes = CachePolicy.resolve(pending.settings, playlist.first().sizeBytes, pending.freeDiskBytes)
        mutableState.value = PlaybackUiState.Preloading(pending.item.title, 0f, cacheBytes)
        engine.setCacheSizeBytes(cacheBytes)
        val info = engine.add(pending.magnet)
        engine.awaitMetadata(info.hash)
        val urls = playlist.map { engine.streamUrl(info.hash, it.index) }
        val itemTitles = playlist.map { "${pending.item.title} — ${it.name.substringAfterLast('/')}" }
        player.play(urls, pending.item.title, resumeSeconds, itemTitles)
        activePlayback = ActivePlayback(pending.item, playlist.first())
        mutableState.value = playingState(pending.item, playlist.first(), queue)
        savePosition(resumeSeconds)
        historyJob = scope.launch {
            while (true) {
                val isPlaying = player.isPlaying() ?: break
                if (!isPlaying) {
                    activePlayback = null
                    mutableState.value = PlaybackUiState.Idle
                    break
                }
                // VLC сообщает текущий файл плейлиста и позицию через HTTP-интерфейс.
                val fileIndex = player.playlistFileIndex()
                val currentFile = queue.firstOrNull { it.index == fileIndex } ?: activePlayback?.file
                if (currentFile != null) {
                    activePlayback = ActivePlayback(pending.item, currentFile)
                    mutableState.value = playingState(pending.item, currentFile, queue)
                }
                player.playbackPositionSeconds()?.let(::savePosition)
                delay(HISTORY_SAVE_INTERVAL_MILLIS)
            }
        }
    }

    private fun playingState(item: CatalogItem, file: TorrentFile, queue: List<TorrentFile>) =
        PlaybackUiState.Playing(
            streamUrl = "",
            title = "${item.title} — ${file.name.substringAfterLast('/')}",
            queuePosition = queue.indexOf(file) + 1,
            queueSize = queue.size
        )

    private suspend fun preloadAndPlay(
        pending: PendingSelection,
        file: TorrentFile,
        startPositionSeconds: Long = 0
    ) {
        val cacheBytes = CachePolicy.resolve(pending.settings, file.sizeBytes, pending.freeDiskBytes)
        mutableState.value = PlaybackUiState.Preloading(pending.item.title, 0f, cacheBytes)
        engine.setCacheSizeBytes(cacheBytes)
        val info = engine.add(pending.magnet)
        engine.awaitMetadata(info.hash)
        mutableState.value = PlaybackUiState.Preloading(pending.item.title, 0f, cacheBytes)
        val preloadHandle = preloadOpener.open(info.hash, file.index)
        try {
            try {
                withTimeout(PRELOAD_TIMEOUT_MILLIS) {
                    engine.preloadProgress(info.hash).collect { progress ->
                        val stats = runCatching { engine.downloadStats(info.hash) }.getOrNull()
                        mutableState.value = PlaybackUiState.Preloading(
                            title = pending.item.title,
                            progress = progress.coerceIn(0f, 1f),
                            cacheBytes = cacheBytes,
                            downloadSpeedBytesPerSecond = stats?.speedBytesPerSecond ?: 0,
                            connectedSeeds = stats?.connectedSeeds ?: 0
                        )
                    }
                }
            } catch (_: TimeoutCancellationException) {
                throw PlaybackException("Кэш не заполнен за 5 минут. Проверьте сеть или выберите другую раздачу")
            }
        } finally {
            preloadHandle.close()
        }
        // Даём движку перевести торрент из preload в обычный режим чтения,
        // иначе VLC может получить повреждённое начало MKV сразу после закрытия preload.
        delay(1_500)
        val streamUrl = engine.streamUrl(info.hash, file.index)
        val title = if (pending.files.size > 1) {
            "${pending.item.title} — ${file.name.substringAfterLast('/')}"
        } else {
            pending.item.title
        }
        player.play(streamUrl, title, startPositionSeconds)
        activePlayback = ActivePlayback(pending.item, file)
        savePosition(startPositionSeconds)
        mutableState.value = PlaybackUiState.Playing(streamUrl, title)
        historyJob = scope.launch {
            while (true) {
                val isPlaying = player.isPlaying() ?: break
                if (!isPlaying) {
                    activePlayback = null
                    mutableState.value = PlaybackUiState.Idle
                    break
                }
                player.playbackPositionSeconds()?.let(::savePosition)
                delay(HISTORY_SAVE_INTERVAL_MILLIS)
            }
        }
    }

    suspend fun savePlaybackPosition() {
        val position = player.playbackPositionSeconds() ?: return
        savePosition(position)
    }

    private fun savePosition(positionSeconds: Long) {
        val active = activePlayback ?: return
        val entry = PlaybackHistoryEntry(active.item, active.file, positionSeconds)
        historyStore.save(entry)
        mutableHistory.value = (mutableHistory.value.filterNot { it.itemId == entry.itemId } + entry)
            .sortedByDescending { it.updatedAtMillis }
    }

    private suspend fun resolveMagnet(item: CatalogItem, variant: TorrentVariant?): String {
        if (item.magnet.isNotBlank()) return item.magnet
        val magnet = if (variant == null) {
            magnetResolver(item)
        } else {
            variantMagnetResolver(item, variant)
        }
        return magnet?.takeIf { it.isNotBlank() }
            ?: throw PlaybackException("Не удалось получить magnet-ссылку раздачи")
    }

    private fun showError(error: Exception) {
        pendingSelection = null
        pendingQualitySelection = null
        val message = when (error) {
            is PlaybackException -> error.message
            is TimeoutException -> "Тайм-аут получения метаданных. Проверьте раздачу и TorrServe"
            is IllegalStateException -> error.message?.let { "Движок недоступен: $it" }
            else -> error.message
        } ?: "Не удалось начать воспроизведение"
        mutableState.value = PlaybackUiState.Error(message)
    }

    fun cancelPreload() {
        playbackJob?.cancel()
        pendingSelection = null
        pendingQualitySelection = null
        mutableState.value = PlaybackUiState.Idle
    }

    fun stop() {
        playbackJob?.cancel()
        historyJob?.cancel()
        pendingSelection = null
        pendingQualitySelection = null
        scope.launch {
            savePlaybackPosition()
            player.stop()
            activePlayback = null
            mutableState.value = PlaybackUiState.Idle
        }
    }

    fun close() {
        scope.cancel()
    }

    private data class PendingQualitySelection(
        val item: CatalogItem,
        val settings: CacheSettings,
        val freeDiskBytes: Long
    )

    private data class ActivePlayback(
        val item: CatalogItem,
        val file: TorrentFile
    )

    private data class PendingSelection(
        val item: CatalogItem,
        val magnet: String,
        val hash: String,
        val files: List<TorrentFile>,
        val settings: CacheSettings,
        val freeDiskBytes: Long
    )

    private class PlaybackException(override val message: String) : IllegalStateException(message)

    companion object {
        private const val MIN_RESUME_POSITION_SECONDS = 10L
        private const val HISTORY_SAVE_INTERVAL_MILLIS = 5_000L
        private val videoExtensions = setOf("avi", "m2ts", "m4v", "mkv", "mov", "mp4", "mpg", "mpeg", "ts", "wmv")
        private const val PRELOAD_TIMEOUT_MILLIS = 5 * 60 * 1000L

        private fun isVideoFile(file: TorrentFile): Boolean =
            file.name.substringAfterLast('.', "").lowercase() in videoExtensions
    }
}
