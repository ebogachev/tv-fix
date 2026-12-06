package com.tvflix.shared.engine

import com.tvflix.shared.model.TorrentFile
import kotlinx.coroutines.flow.Flow

data class TorrentInfo(
    val hash: String,
    val title: String,
    val files: List<TorrentFile>
)

data class DownloadStats(
    val speedBytesPerSecond: Long = 0,
    val connectedSeeds: Int = 0
)

interface EngineRepository {
    suspend fun startServer()
    suspend fun stopServer()
    suspend fun add(magnet: String): TorrentInfo
    suspend fun awaitMetadata(hash: String)
    suspend fun files(hash: String): List<TorrentFile>
    fun streamUrl(hash: String, fileIndex: Int): String
    /** 0.0..1.0, обновление раз в секунду до достижения preloadSize */
    fun preloadProgress(hash: String): Flow<Float>
    suspend fun downloadStats(hash: String): DownloadStats = DownloadStats()
    suspend fun setCacheSizeBytes(preloadBytes: Long)
    suspend fun remove(hash: String)
}
