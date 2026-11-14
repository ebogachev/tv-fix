package com.tvflix.engine

import com.tvflix.shared.engine.EngineRepository
import com.tvflix.shared.engine.TorrentInfo
import com.tvflix.shared.model.TorrentFile
import kotlinx.coroutines.flow.Flow

/**
 * TODO(агент 2): реализовать обёртку TorrServe Server API.
 * Референс: /home/evgeny/Загрузки/TorrServe-MatriX.145.Client
 * (server/api/Api.kt, server/local/TorrService.kt).
 */
class TorrServeEngineRepository : EngineRepository {
    override suspend fun startServer() { TODO("agent-2") }
    override suspend fun stopServer() { TODO("agent-2") }
    override suspend fun add(magnet: String): TorrentInfo { TODO("agent-2") }
    override suspend fun awaitMetadata(hash: String) { TODO("agent-2") }
    override suspend fun files(hash: String): List<TorrentFile> { TODO("agent-2") }
    override fun streamUrl(hash: String, fileIndex: Int): String { TODO("agent-2") }
    override fun preloadProgress(hash: String): Flow<Float> { TODO("agent-2") }
    override suspend fun setCacheSizeBytes(preloadBytes: Long) { TODO("agent-2") }
    override suspend fun remove(hash: String) { TODO("agent-2") }
}
