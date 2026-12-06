package com.tvflix.engine

import com.tvflix.shared.model.TorrentFile
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class TorrServeEngineRepositoryTest {
    @Test
    fun buildsPreloadStreamUrlAndEncodesHash() {
        assertEquals(
            "http://127.0.0.1:8090/stream/stream?link=abc123&index=7&play",
            TorrServeEngineRepository.streamUrl("http://127.0.0.1:8090", "abc123", 7)
        )
        assertEquals(
            "http://127.0.0.1:8090/stream/stream?link=ab%2Fcd+%3F&index=0&play",
            TorrServeEngineRepository.streamUrl("http://127.0.0.1:8090/", "ab/cd ?", 0)
        )
    }

    @Test
    fun normalizesPreloadProgressAndCompletesAtOne() = runBlocking {
        val api = FakeTorrServeApi(
            statuses = ArrayDeque(
                listOf(
                    status(preloadedBytes = 25, preloadSize = 100),
                    status(preloadedBytes = 50, preloadSize = 100),
                    status(preloadedBytes = 150, preloadSize = 100)
                )
            )
        )
        val repository = repository(api)

        assertEquals(listOf(0.25f, 0.5f, 1.0f), repository.preloadProgress("abc").toList())
        assertEquals(3, api.getCalls)
    }

    @Test
    fun clampsPreloadProgressAndHandlesUnknownSize() {
        assertEquals(0.0f, TorrServeEngineRepository.preloadProgress(-1, 100))
        assertEquals(0.0f, TorrServeEngineRepository.preloadProgress(10, 0))
        assertEquals(1.0f, TorrServeEngineRepository.preloadProgress(100, 100))
        assertEquals(1.0f, TorrServeEngineRepository.preloadProgress(200, 100))
    }

    @Test
    fun updatesCacheSizeWithoutDroppingOtherSettings() = runBlocking {
        val api = FakeTorrServeApi(
            settings = mutableMapOf("CacheSize" to 64L, "FriendlyName" to "TV-Flix")
        )
        val repository = repository(api)

        repository.setCacheSizeBytes(4096)

        assertEquals(
            mapOf(
                "CacheSize" to 4096L,
                "FriendlyName" to "TV-Flix",
                "PreloadCache" to 10,
                "ConnectionsLimit" to 200
            ),
            api.savedSettings
        )
        assertFailsWith<IllegalArgumentException> { repository.setCacheSizeBytes(-1) }
    }

    @Test
    fun reportsDownloadSpeedAndConnectedSeeds() = runBlocking {
        val api = FakeTorrServeApi(
            statuses = ArrayDeque(
                listOf(
                    status(preloadedBytes = 25, preloadSize = 100).copy(
                        downloadSpeedBytesPerSecond = 2_500_000,
                        connectedSeeds = 7
                    )
                )
            )
        )
        val repository = repository(api)

        val stats = repository.downloadStats("abc")

        assertEquals(2_500_000, stats.speedBytesPerSecond)
        assertEquals(7, stats.connectedSeeds)
    }

    @Test
    fun mapsTorrentFilesAfterMetadataArrives() = runBlocking {
        val api = FakeTorrServeApi(
            statuses = ArrayDeque(
                listOf(
                    status(files = emptyList()),
                    status(files = listOf(TorrentFile(3, "film.mkv", 1024)))
                )
            )
        )
        val repository = repository(api)

        repository.awaitMetadata("abc")
        assertEquals(listOf(TorrentFile(3, "film.mkv", 1024)), repository.files("abc"))
        assertEquals(3, api.getCalls)
    }

    private fun repository(api: TorrServeApi) = TorrServeEngineRepository(
        api = api,
        baseUrl = TorrServeEngineRepository.DEFAULT_BASE_URL,
        serverBinaryPath = null,
        pollIntervalMillis = 1,
        metadataTimeoutMillis = 100,
        serverStartTimeoutMillis = 100
    )

    private fun status(
        files: List<TorrentFile> = listOf(TorrentFile(1, "film.mkv", 100)),
        preloadedBytes: Long = 0,
        preloadSize: Long = 100
    ) = TorrentStatus("abc", "Film", files, preloadedBytes, preloadSize)

    private class FakeTorrServeApi(
        private val statuses: ArrayDeque<TorrentStatus> = ArrayDeque(),
        private val settings: MutableMap<String, Any?> = mutableMapOf()
    ) : TorrServeApi {
        var getCalls = 0
        var savedSettings: Map<String, Any?>? = null

        override fun echo(): String = "MatriX"
        override fun shutdown() = Unit
        override fun add(magnet: String): TorrentStatus = statuses.removeFirst()
        override fun get(hash: String): TorrentStatus {
            getCalls++
            return if (statuses.size > 1) statuses.removeFirst() else statuses.first()
        }
        override fun remove(hash: String) = Unit
        override fun getSettings(): MutableMap<String, Any?> = settings.toMutableMap()
        override fun setSettings(settings: Map<String, Any?>) {
            savedSettings = settings
        }
    }
}
