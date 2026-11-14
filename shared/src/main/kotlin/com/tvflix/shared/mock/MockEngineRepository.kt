package com.tvflix.shared.mock

import com.tvflix.shared.engine.EngineRepository
import com.tvflix.shared.engine.TorrentInfo
import com.tvflix.shared.model.TorrentFile
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class MockEngineRepository : EngineRepository {

    private val hash = "mockhash0123456789"

    override suspend fun startServer() {}
    override suspend fun stopServer() {}

    override suspend fun add(magnet: String): TorrentInfo {
        delay(500)
        return TorrentInfo(
            hash = hash,
            title = "Тестовая раздача",
            files = listOf(TorrentFile(0, "movie.1080p.mkv", 2L * 1024 * 1024 * 1024))
        )
    }

    override suspend fun awaitMetadata(hash: String) {
        delay(300)
    }

    override suspend fun files(hash: String): List<TorrentFile> =
        listOf(TorrentFile(0, "movie.1080p.mkv", 2L * 1024 * 1024 * 1024))

    override fun streamUrl(hash: String, fileIndex: Int): String =
        "http://127.0.0.1:8090/stream/mock.mkv?link=$hash&index=$fileIndex"

    override fun preloadProgress(hash: String): Flow<Float> = flow {
        var p = 0f
        while (p < 1f) {
            emit(p)
            delay(200)
            p += 0.1f
        }
        emit(1f)
    }

    override suspend fun setCacheSizeBytes(preloadBytes: Long) {}
    override suspend fun remove(hash: String) {}
}
