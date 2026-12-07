package com.tvflix.desktop

import com.tvflix.shared.player.Player
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64
import java.util.concurrent.TimeUnit

class ExternalProcessPlayer(
    private val commands: List<List<String>> = defaultCommands(),
    private val startProcess: (List<String>) -> Process = { command ->
        ProcessBuilder(command)
            .redirectErrorStream(true)
            .redirectOutput(ProcessBuilder.Redirect.appendTo(File("/tmp/tvflix-player.log")))
            .start()
    }
) : Player {
    private val mutex = Mutex()
    private var process: Process? = null
    private var startPositionSeconds = 0L
    private var startedAtNanos = 0L
    private var vlcStatusEnabled = false

    override suspend fun play(streamUrl: String, title: String) = play(listOf(streamUrl), title, 0)

    override suspend fun play(streamUrl: String, title: String, startPositionSeconds: Long) =
        play(listOf(streamUrl), title, startPositionSeconds)

    override suspend fun play(
        streamUrls: List<String>,
        title: String,
        startPositionSeconds: Long,
        itemTitles: List<String>
    ) =
        withContext(Dispatchers.IO) {
            require(streamUrls.isNotEmpty()) { "Stream URL list must not be empty" }
            require(streamUrls.all { it.isNotBlank() }) { "Stream URL must not be blank" }
            require(startPositionSeconds >= 0) { "Start position must not be negative" }
            mutex.withLock {
                stopLocked()
                val failures = mutableListOf<String>()
                for (command in commands) {
                    try {
                        val arguments = command.withStartPosition(startPositionSeconds) +
                            playlistArguments(command, streamUrls, title, itemTitles)
                        process = startProcess(arguments)
                        this@ExternalProcessPlayer.startPositionSeconds = startPositionSeconds
                        startedAtNanos = System.nanoTime()
                        vlcStatusEnabled = command.isVlc()
                        return@withContext
                    } catch (error: IOException) {
                        failures += "${command.first()}: ${error.message}"
                    }
                }
                throw IllegalStateException(
                    "No supported player found. Install VLC or mpv (${failures.joinToString("; ")})"
                )
            }
        }

    /** VLC принимает опции каждого пункта плейлиста отдельным аргументом после URL. */
    private fun playlistArguments(
        command: List<String>,
        streamUrls: List<String>,
        title: String,
        itemTitles: List<String>
    ): List<String> = when {
        command.isVlc() -> streamUrls.flatMapIndexed { index, url ->
            val itemTitle = itemTitles.getOrNull(index)?.takeIf { it.isNotBlank() } ?: title
            listOf(url, ":meta-title=$itemTitle")
        }
        command.first() == "mpv" -> listOf("--force-media-title=$title") + streamUrls
        else -> streamUrls
    }

    override suspend fun playbackPositionSeconds(): Long? = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (process?.isAlive != true) return@withLock null
            if (vlcStatusEnabled) {
                queryVlcStatus()?.timeSeconds?.let { return@withLock it }
            }
            startPositionSeconds + TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - startedAtNanos)
        }
    }

    override suspend fun playlistFileIndex(): Int? = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (process?.isAlive != true || !vlcStatusEnabled) return@withLock null
            queryVlcStatus()?.fileIndex
        }
    }

    override suspend fun isPlaying(): Boolean = withContext(Dispatchers.IO) {
        mutex.withLock { process?.isAlive == true }
    }

    override suspend fun stop() = withContext(Dispatchers.IO) {
        mutex.withLock { stopLocked() }
    }

    private fun stopLocked() {
        process?.let { running ->
            running.destroy()
            process = null
        }
        vlcStatusEnabled = false
    }

    private fun queryVlcStatus(): VlcStatus? = runCatching {
        val connection = URL(VLC_STATUS_URL).openConnection() as HttpURLConnection
        connection.connectTimeout = 800
        connection.readTimeout = 800
        connection.setRequestProperty(
            "Authorization",
            "Basic " + Base64.getEncoder().encodeToString(":$VLC_HTTP_PASSWORD".toByteArray())
        )
        val body = connection.inputStream.bufferedReader().readText()
        connection.disconnect()
        VlcStatus(parseTimeSeconds(body), parseFileIndex(body))
    }.getOrNull()

    private fun List<String>.withStartPosition(positionSeconds: Long): List<String> {
        if (positionSeconds <= 0) return this
        return when {
            isVlc() -> this + "--start-time=$positionSeconds"
            first() == "mpv" -> this + "--start=$positionSeconds"
            else -> this
        }
    }

    private fun List<String>.isVlc(): Boolean = first() == "vlc" || contains("org.videolan.VLC")

    private data class VlcStatus(val timeSeconds: Long?, val fileIndex: Int?)

    companion object {
        private const val VLC_STATUS_URL = "http://127.0.0.1:8099/requests/status.json"
        private const val VLC_HTTP_PASSWORD = "tvflix"

        fun defaultCommands(): List<List<String>> = listOf(
            listOf(
                "vlc", "--play-and-exit", "--no-video-title-show",
                "--extraintf=http", "--http-port=8099", "--http-password=$VLC_HTTP_PASSWORD"
            ),
            listOf(
                "flatpak", "run", "org.videolan.VLC",
                "--play-and-exit", "--no-video-title-show",
                "--extraintf=http", "--http-port=8099", "--http-password=$VLC_HTTP_PASSWORD"
            ),
            listOf("mpv", "--force-window=yes")
        )

        internal fun parseTimeSeconds(json: String): Long? =
            Regex("\"time\"\\s*:\\s*(\\d+)").find(json)?.groupValues?.get(1)?.toLongOrNull()

        /** Имя текущего файла плейлиста содержит index=N — номер файла раздачи. */
        internal fun parseFileIndex(json: String): Int? = Regex("\"filename\"\\s*:\\s*\"([^\"]+)\"")
            .find(json)?.groupValues?.get(1)
            ?.let { filename -> Regex("[?&]index=(\\d+)").find(filename)?.groupValues?.get(1)?.toIntOrNull() }
    }
}
