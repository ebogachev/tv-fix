package com.tvflix.ui.player

import com.tvflix.shared.engine.EngineRepository
import com.tvflix.shared.engine.TorrentInfo
import com.tvflix.shared.mock.MockEngineRepository
import com.tvflix.shared.model.CacheSettings
import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.ContentType
import com.tvflix.shared.model.Quality
import com.tvflix.shared.model.TorrentFile
import com.tvflix.shared.model.TorrentVariant
import com.tvflix.shared.player.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.util.concurrent.TimeoutException
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PlaybackViewModelTest {
    @Test
    fun `mock playback waits for preload and opens player`() = runTest {
        val player = MockPlayer()
        val viewModel = viewModel(engine = MockEngineRepository(), player = player)

        viewModel.watch(testItem(), CacheSettings(), FREE_DISK_BYTES)
        advanceUntilIdle()

        val state = assertIs<PlaybackUiState.Playing>(viewModel.state.value)
        assertEquals(testItem().title, state.title)
        assertEquals(1, player.requests.size)
        assertEquals(state.streamUrl, player.requests.single().streamUrl)
    }

    @Test
    fun `single movie readds torrent after cache change and opens preload before play`() = runTest {
        val events = mutableListOf<String>()
        val engine = RecordingEngine(events, listOf(videoFile(index = 0)))
        val viewModel = viewModel(
            engine = engine,
            player = recordingPlayer(events),
            preloadOpener = recordingPreloadOpener(events)
        )

        viewModel.watch(testItem(), CacheSettings(), FREE_DISK_BYTES)
        advanceUntilIdle()

        assertIs<PlaybackUiState.Playing>(viewModel.state.value)
        assertContentEquals(
            listOf(
                "startServer",
                "add:$MAGNET",
                "awaitMetadata:$HASH",
                "files:$HASH",
                "setCache:${64L * 1024 * 1024}",
                "add:$MAGNET",
                "awaitMetadata:$HASH",
                "openPreload:$HASH:0",
                "preloadProgress:$HASH",
                "closePreload:$HASH:0",
                "play:play/$HASH/0"
            ),
            events
        )
    }

    @Test
    fun `multiple video files wait for episode selection`() = runTest {
        val events = mutableListOf<String>()
        val episodes = listOf(
            videoFile(index = 1, name = "Dexter/S01E01.mkv"),
            videoFile(index = 2, name = "Dexter/S01E02.mkv")
        )
        val engine = RecordingEngine(events, episodes + TorrentFile(3, "notes.txt", 100))
        val viewModel = viewModel(
            engine = engine,
            player = recordingPlayer(events),
            preloadOpener = recordingPreloadOpener(events)
        )

        viewModel.watch(testItem(type = ContentType.SERIES), CacheSettings(), FREE_DISK_BYTES)
        advanceUntilIdle()

        val selection = assertIs<PlaybackUiState.SelectingFile>(viewModel.state.value)
        assertEquals(episodes, selection.files)
        assertTrue(events.none { it.startsWith("setCache") })

        viewModel.selectFile(episodes[1])
        advanceUntilIdle()

        val playing = assertIs<PlaybackUiState.Playing>(viewModel.state.value)
        assertEquals("play/$HASH/2", playing.streamUrl)
        assertTrue(playing.title.endsWith("S01E02.mkv"))
        assertEquals(2, events.count { it == "add:$MAGNET" })
    }

    @Test
    fun `play all passes playlist to player and tracks current episode`() = runTest {
        val episodes = listOf(
            videoFile(index = 1, name = "Dexter/S01E01.mkv"),
            videoFile(index = 2, name = "Dexter/S01E02.mkv"),
            videoFile(index = 3, name = "Dexter/S01E03.mkv")
        )
        val item = testItem(type = ContentType.SERIES)
        val history = MemoryPlaybackHistoryStore(PlaybackHistoryEntry(item, episodes[1], 500))
        val playlists = mutableListOf<List<String>>()
        val playingResponses = ArrayDeque(listOf(true, false))
        val player = object : Player {
            override suspend fun play(streamUrl: String, title: String) = Unit

            override suspend fun play(
                streamUrls: List<String>,
                title: String,
                startPositionSeconds: Long,
                itemTitles: List<String>
            ) {
                playlists += streamUrls
            }

            override suspend fun playlistFileIndex(): Int = 3
            override suspend fun playbackPositionSeconds(): Long = 42

            override suspend fun isPlaying(): Boolean =
                if (playingResponses.isEmpty()) false else playingResponses.removeFirst()

            override suspend fun stop() = Unit
        }
        val viewModel = viewModel(
            engine = RecordingEngine(mutableListOf(), episodes),
            player = player,
            historyStore = history
        )

        viewModel.watch(item, CacheSettings(), FREE_DISK_BYTES)
        advanceUntilIdle()
        assertIs<PlaybackUiState.SelectingFile>(viewModel.state.value)

        viewModel.playAll()
        advanceUntilIdle()

        assertEquals(listOf(listOf("play/$HASH/2", "play/$HASH/3")), playlists)
        assertIs<PlaybackUiState.Idle>(viewModel.state.value)
        assertEquals(3, history.get(item.id)?.file?.index)
        assertEquals(42, history.get(item.id)?.positionSeconds)
    }

    @Test
    fun `episode selection shows loading state immediately`() = runTest {
        val episodes = listOf(
            videoFile(index = 1, name = "Dexter/S01E01.mkv"),
            videoFile(index = 2, name = "Dexter/S01E02.mkv")
        )
        val viewModel = viewModel(engine = RecordingEngine(mutableListOf(), episodes))

        viewModel.watch(testItem(type = ContentType.SERIES), CacheSettings(), FREE_DISK_BYTES)
        advanceUntilIdle()
        assertIs<PlaybackUiState.SelectingFile>(viewModel.state.value)

        viewModel.selectFile(episodes[1])

        // Состояние меняется синхронно, ещё до запуска корутины и обращения к движку.
        assertIs<PlaybackUiState.Preloading>(viewModel.state.value)
    }

    @Test
    fun `blank magnet is resolved before adding torrent`() = runTest {
        val events = mutableListOf<String>()
        val engine = RecordingEngine(events, listOf(videoFile(index = 0)))
        val viewModel = viewModel(
            engine = engine,
            player = recordingPlayer(events),
            preloadOpener = recordingPreloadOpener(events),
            magnetResolver = {
                events += "resolveMagnet"
                MAGNET
            }
        )

        viewModel.watch(testItem(magnet = ""), CacheSettings(), FREE_DISK_BYTES)
        advanceUntilIdle()

        assertIs<PlaybackUiState.Playing>(viewModel.state.value)
        assertEquals("resolveMagnet", events.first())
        assertEquals(2, events.count { it == "add:$MAGNET" })
    }

    @Test
    fun `unresolved magnet shows error without starting engine`() = runTest {
        val events = mutableListOf<String>()
        val viewModel = viewModel(
            engine = RecordingEngine(events, listOf(videoFile(index = 0))),
            magnetResolver = { null }
        )

        viewModel.watch(testItem(magnet = ""), CacheSettings(), FREE_DISK_BYTES)
        advanceUntilIdle()

        val error = assertIs<PlaybackUiState.Error>(viewModel.state.value)
        assertTrue(error.message.contains("magnet"))
        assertTrue(events.isEmpty())
    }

    @Test
    fun `metadata timeout and unavailable engine become user errors`() = runTest {
        val timeoutEvents = mutableListOf<String>()
        val timeoutViewModel = viewModel(
            engine = RecordingEngine(
                timeoutEvents,
                listOf(videoFile(index = 0)),
                metadataError = TimeoutException("timeout")
            )
        )
        timeoutViewModel.watch(testItem(), CacheSettings(), FREE_DISK_BYTES)
        advanceUntilIdle()
        assertTrue(assertIs<PlaybackUiState.Error>(timeoutViewModel.state.value).message.contains("Тайм-аут"))

        val engineEvents = mutableListOf<String>()
        val unavailableViewModel = viewModel(
            engine = RecordingEngine(
                engineEvents,
                listOf(videoFile(index = 0)),
                startError = IllegalStateException("TorrServe is not running")
            )
        )
        unavailableViewModel.watch(testItem(), CacheSettings(), FREE_DISK_BYTES)
        advanceUntilIdle()
        assertTrue(assertIs<PlaybackUiState.Error>(unavailableViewModel.state.value).message.contains("Движок недоступен"))
    }

    @Test
    fun `resume opens last selected episode at saved position`() = runTest {
        val episodes = listOf(
            videoFile(index = 1, name = "Dexter/S01E01.mkv"),
            videoFile(index = 2, name = "Dexter/S01E02.mkv")
        )
        val item = testItem(type = ContentType.SERIES)
        val history = MemoryPlaybackHistoryStore(
            PlaybackHistoryEntry(item, episodes[1], 1_234)
        )
        var startPosition: Long? = null
        val player = object : Player {
            override suspend fun play(streamUrl: String, title: String) = Unit

            override suspend fun play(streamUrl: String, title: String, startPositionSeconds: Long) {
                startPosition = startPositionSeconds
            }

            override suspend fun stop() = Unit
        }
        val viewModel = viewModel(
            engine = RecordingEngine(mutableListOf(), episodes),
            player = player,
            historyStore = history
        )

        assertEquals(1_234, viewModel.resumePosition(item))
        viewModel.resume(item, CacheSettings(), FREE_DISK_BYTES)
        advanceUntilIdle()

        assertEquals(1_234, startPosition)
        assertEquals("play/$HASH/2", assertIs<PlaybackUiState.Playing>(viewModel.state.value).streamUrl)
        assertEquals(episodes[1], history.get(item.id)?.file)
    }

    @Test
    fun `stop saves current playback position`() = runTest {
        val history = MemoryPlaybackHistoryStore()
        val player = object : Player {
            override suspend fun play(streamUrl: String, title: String) = Unit
            override suspend fun playbackPositionSeconds(): Long = 456
            override suspend fun isPlaying(): Boolean = true
            override suspend fun stop() = Unit
        }
        val item = testItem()
        val viewModel = viewModel(
            engine = RecordingEngine(mutableListOf(), listOf(videoFile(index = 0))),
            player = player,
            historyStore = history
        )

        viewModel.watch(item, CacheSettings(), FREE_DISK_BYTES)
        advanceTimeBy(1_500)
        runCurrent()
        viewModel.stop()
        advanceUntilIdle()

        assertEquals(456, history.get(item.id)?.positionSeconds)
    }

    @Test
    fun `closed player clears playing state`() = runTest {
        val player = object : Player {
            override suspend fun play(streamUrl: String, title: String) = Unit
            override suspend fun isPlaying(): Boolean = false
            override suspend fun stop() = Unit
        }
        val viewModel = viewModel(
            engine = RecordingEngine(mutableListOf(), listOf(videoFile(index = 0))),
            player = player
        )

        viewModel.watch(testItem(), CacheSettings(), FREE_DISK_BYTES)
        advanceUntilIdle()

        assertIs<PlaybackUiState.Idle>(viewModel.state.value)
    }

    @Test
    fun `quality is selected before resolving magnet and starting engine`() = runTest {
        val variants = listOf(
            TorrentVariant("1080", "WEB-DL 1080p"),
            TorrentVariant("720", "WEB-DLRip")
        )
        val events = mutableListOf<String>()
        val item = testItem(type = ContentType.SERIES, magnet = "")
        val viewModel = viewModel(
            engine = RecordingEngine(events, listOf(videoFile(index = 0))),
            variantLoader = { variants },
            variantMagnetResolver = { _, variant ->
                events += "resolveVariant:${variant.id}"
                MAGNET
            }
        )

        viewModel.watch(item, CacheSettings(), FREE_DISK_BYTES)
        advanceUntilIdle()

        assertIs<PlaybackUiState.SelectingQuality>(viewModel.state.value)
        assertTrue(events.isEmpty())

        viewModel.selectQuality(variants[1])
        advanceUntilIdle()

        assertEquals("resolveVariant:720", events.first())
        assertIs<PlaybackUiState.Playing>(viewModel.state.value)
    }

    private fun TestScope.viewModel(
        engine: EngineRepository,
        player: Player = MockPlayer(),
        preloadOpener: PreloadOpener = NoopPreloadOpener,
        historyStore: PlaybackHistoryStore = NoopPlaybackHistoryStore,
        variantLoader: suspend (CatalogItem) -> List<TorrentVariant> = { emptyList() },
        magnetResolver: suspend (CatalogItem) -> String? = { null },
        variantMagnetResolver: suspend (CatalogItem, TorrentVariant) -> String? = { _, _ -> null }
    ) = PlaybackViewModel(
        engine = engine,
        player = player,
        preloadOpener = preloadOpener,
        historyStore = historyStore,
        variantLoader = variantLoader,
        magnetResolver = magnetResolver,
        variantMagnetResolver = variantMagnetResolver,
        scope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
    )

    private fun recordingPlayer(events: MutableList<String>) = object : Player {
        override suspend fun play(streamUrl: String, title: String) {
            events += "play:$streamUrl"
        }

        override suspend fun stop() = Unit
    }

    private fun recordingPreloadOpener(events: MutableList<String>) = PreloadOpener { hash, fileIndex ->
        events += "openPreload:$hash:$fileIndex"
        PreloadHandle { events += "closePreload:$hash:$fileIndex" }
    }

    private class MemoryPlaybackHistoryStore(
        initialEntry: PlaybackHistoryEntry? = null
    ) : PlaybackHistoryStore {
        private val entries = mutableMapOf<String, PlaybackHistoryEntry>()

        init {
            initialEntry?.let { entries[it.itemId] = it }
        }

        override fun get(itemId: String): PlaybackHistoryEntry? = entries[itemId]

        override fun save(entry: PlaybackHistoryEntry) {
            entries[entry.itemId] = entry
        }
    }

    private class RecordingEngine(
        private val events: MutableList<String>,
        private val torrentFiles: List<TorrentFile>,
        private val metadataError: Exception? = null,
        private val startError: Exception? = null
    ) : EngineRepository {
        override suspend fun startServer() {
            events += "startServer"
            startError?.let { throw it }
        }

        override suspend fun stopServer() = Unit

        override suspend fun add(magnet: String): TorrentInfo {
            events += "add:$magnet"
            return TorrentInfo(HASH, "Раздача", torrentFiles)
        }

        override suspend fun awaitMetadata(hash: String) {
            events += "awaitMetadata:$hash"
            metadataError?.let { throw it }
        }

        override suspend fun files(hash: String): List<TorrentFile> {
            events += "files:$hash"
            return torrentFiles
        }

        override fun streamUrl(hash: String, fileIndex: Int): String = "play/$hash/$fileIndex"

        override fun preloadProgress(hash: String): Flow<Float> {
            events += "preloadProgress:$hash"
            return flowOf(0f, 1f)
        }

        override suspend fun setCacheSizeBytes(preloadBytes: Long) {
            events += "setCache:$preloadBytes"
        }

        override suspend fun remove(hash: String) = Unit
    }

    companion object {
        private const val HASH = "a45e8f16d37c842ebf75acffec172d870f479bf9"
        private const val MAGNET = "magnet:?xt=urn:btih:$HASH"
        private const val FREE_DISK_BYTES = 8L * 1024 * 1024 * 1024

        private fun videoFile(index: Int, name: String = "movie.mkv") = TorrentFile(
            index = index,
            name = name,
            sizeBytes = 2L * 1024 * 1024 * 1024
        )

        private fun testItem(
            type: ContentType = ContentType.MOVIE,
            magnet: String = MAGNET
        ) = CatalogItem(
            id = "movie-1",
            type = type,
            title = "Фильм",
            year = 2026,
            quality = Quality.FHD_1080,
            sizeBytes = 2L * 1024 * 1024 * 1024,
            seeds = 100,
            magnet = magnet
        )
    }
}
