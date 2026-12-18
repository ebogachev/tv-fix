package com.tvflix.engine

import com.tvflix.shared.engine.DownloadStats
import com.tvflix.shared.engine.EngineRepository
import com.tvflix.shared.engine.TorrentInfo
import com.tvflix.shared.model.TorrentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

class TorrServeEngineRepository internal constructor(
    private val api: TorrServeApi,
    private val baseUrl: String,
    private val serverBinaryPath: String?,
    private val pollIntervalMillis: Long = 1_000,
    private val metadataTimeoutMillis: Long = 60_000,
    private val serverStartTimeoutMillis: Long = 30_000,
    private val serverLifecycle: EngineServerLifecycle? = null,
    private val serverWorkingDirectory: File? = null
) : EngineRepository {
    constructor(
        baseUrl: String = DEFAULT_BASE_URL,
        serverBinaryPath: String? = defaultServerBinaryPath(),
        serverLifecycle: EngineServerLifecycle? = null,
        serverWorkingDirectory: File? = null
    ) : this(
        api = HttpTorrServeApi(baseUrl),
        baseUrl = baseUrl,
        serverBinaryPath = serverBinaryPath,
        serverLifecycle = serverLifecycle,
        serverWorkingDirectory = serverWorkingDirectory
    )

    @Volatile
    private var serverProcess: Process? = null

    override suspend fun startServer() = withContext(Dispatchers.IO) {
        if (isServerRunning()) return@withContext
        serverLifecycle?.let { lifecycle ->
            lifecycle.start()
            awaitServer(process = null)
            return@withContext
        }
        val binaryPath = serverBinaryPath
            ?: throw IllegalStateException(
                "TorrServe is not running; set tvflix.torrserver.binary or TVFLIX_TORRSERVER_BINARY"
            )
        val binary = File(binaryPath)
        require(binary.isFile) { "TorrServe binary does not exist: $binaryPath" }
        require(binary.canExecute()) { "TorrServe binary is not executable: $binaryPath" }

        val existingProcess = serverProcess
        if (existingProcess?.isAlive == true) return@withContext

        val process = ProcessBuilder(binary.absolutePath)
            .apply { if (serverWorkingDirectory != null) directory(serverWorkingDirectory) }
            .redirectErrorStream(true)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .start()
        serverProcess = process
        try {
            awaitServer(process)
        } catch (error: Throwable) {
            process.destroy()
            serverProcess = null
            throw error
        }
    }

    override suspend fun stopServer() = withContext(Dispatchers.IO) {
        try {
            api.shutdown()
        } catch (_: IOException) {
        }
        serverLifecycle?.let { lifecycle ->
            lifecycle.stop()
            return@withContext
        }
        val process = serverProcess ?: return@withContext
        if (!process.waitFor(5, TimeUnit.SECONDS)) {
            process.destroy()
            if (!process.waitFor(2, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                process.waitFor(2, TimeUnit.SECONDS)
            }
        }
        serverProcess = null
    }

    override suspend fun add(magnet: String): TorrentInfo = withContext(Dispatchers.IO) {
        val added = api.add(magnet)
        require(added.hash.isNotBlank()) { "TorrServe returned a torrent without hash" }
        awaitMetadata(added.hash)
        addedInfo(api.get(added.hash))
    }

    override suspend fun awaitMetadata(hash: String) = withContext(Dispatchers.IO) {
        val startedAt = System.nanoTime()
        while (true) {
            if (api.get(hash).files.isNotEmpty()) return@withContext
            if (elapsedMillis(startedAt) >= metadataTimeoutMillis) {
                throw TimeoutException("Timed out waiting for torrent metadata: $hash")
            }
            delay(pollIntervalMillis)
        }
    }

    override suspend fun files(hash: String): List<TorrentFile> = withContext(Dispatchers.IO) {
        api.get(hash).files
    }

    override fun streamUrl(hash: String, fileIndex: Int): String =
        streamUrl(baseUrl, hash, fileIndex)

    /** URL режима preload: только заполняет кэш, не отдаёт видео. */
    fun preloadUrl(hash: String, fileIndex: Int): String =
        streamUrl(baseUrl, hash, fileIndex, preload = true)

    override fun preloadProgress(hash: String): Flow<Float> = flow {
        while (true) {
            val status = withContext(Dispatchers.IO) { api.get(hash) }
            val progress = preloadProgress(status.preloadedBytes, status.preloadSize)
            emit(progress)
            if (progress == 1.0f) break
            delay(pollIntervalMillis)
        }
    }

    override suspend fun downloadStats(hash: String): DownloadStats = withContext(Dispatchers.IO) {
        val status = api.get(hash)
        DownloadStats(
            speedBytesPerSecond = status.downloadSpeedBytesPerSecond.coerceAtLeast(0),
            connectedSeeds = status.connectedSeeds.coerceAtLeast(0)
        )
    }

    override suspend fun setCacheSizeBytes(preloadBytes: Long) = withContext(Dispatchers.IO) {
        require(preloadBytes >= 0) { "Cache size must be non-negative" }
        val settings = api.getSettings()
        settings["CacheSize"] = preloadBytes
        settings["PreloadCache"] = PRELOAD_CACHE_PERCENT
        settings["ConnectionsLimit"] = CONNECTIONS_LIMIT
        api.setSettings(settings)
    }

    override suspend fun remove(hash: String) = withContext(Dispatchers.IO) {
        api.remove(hash)
    }

    private fun isServerRunning(): Boolean = try {
        api.echo().isNotBlank()
    } catch (_: IOException) {
        false
    }

    private fun awaitServer(process: Process?) {
        val startedAt = System.nanoTime()
        while (elapsedMillis(startedAt) < serverStartTimeoutMillis) {
            if (process != null && !process.isAlive) {
                throw IllegalStateException("TorrServe process exited with code ${process.exitValue()}")
            }
            if (isServerRunning()) return
            Thread.sleep(pollIntervalMillis)
        }
        throw TimeoutException("Timed out waiting for TorrServe startup")
    }

    private fun addedInfo(status: TorrentStatus) = TorrentInfo(
        hash = status.hash,
        title = status.title,
        files = status.files
    )

    private fun elapsedMillis(startedAt: Long): Long =
        TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt)

    companion object {
        const val DEFAULT_BASE_URL = "http://127.0.0.1:8090"
        private const val PRELOAD_CACHE_PERCENT = 10
        private const val CONNECTIONS_LIMIT = 200

        internal fun streamUrl(baseUrl: String, hash: String, fileIndex: Int): String =
            streamUrl(baseUrl, hash, fileIndex, preload = false)

        internal fun streamUrl(baseUrl: String, hash: String, fileIndex: Int, preload: Boolean): String {
            require(hash.isNotBlank()) { "Torrent hash must not be blank" }
            val encodedHash = URLEncoder.encode(hash, StandardCharsets.UTF_8.name())
            val mode = if (preload) "preload" else "play"
            return "${baseUrl.trimEnd('/')}/stream/stream?link=$encodedHash&index=$fileIndex&$mode"
        }

        internal fun preloadProgress(preloadedBytes: Long, preloadSize: Long): Float {
            if (preloadSize <= 0L) return 0.0f
            return (preloadedBytes.coerceAtLeast(0L).toDouble() / preloadSize.toDouble())
                .toFloat()
                .coerceIn(0.0f, 1.0f)
        }

        private fun defaultServerBinaryPath(): String? =
            System.getProperty("tvflix.torrserver.binary")
                ?.takeIf { it.isNotBlank() }
                ?: System.getenv("TVFLIX_TORRSERVER_BINARY")?.takeIf { it.isNotBlank() }
    }
}
