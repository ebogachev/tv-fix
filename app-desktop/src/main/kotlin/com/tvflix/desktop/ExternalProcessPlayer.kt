package com.tvflix.desktop

import com.tvflix.shared.player.Player
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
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

    override suspend fun play(streamUrl: String, title: String) = play(streamUrl, title, 0)

    override suspend fun play(streamUrl: String, title: String, startPositionSeconds: Long) =
        withContext(Dispatchers.IO) {
            require(streamUrl.isNotBlank()) { "Stream URL must not be blank" }
            require(startPositionSeconds >= 0) { "Start position must not be negative" }
            mutex.withLock {
                stopLocked()
                val failures = mutableListOf<String>()
                for (command in commands) {
                    try {
                        process = startProcess(command.withStartPosition(startPositionSeconds) + streamUrl)
                        this@ExternalProcessPlayer.startPositionSeconds = startPositionSeconds
                        startedAtNanos = System.nanoTime()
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

    override suspend fun playbackPositionSeconds(): Long? = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (process?.isAlive != true) return@withLock null
            startPositionSeconds + TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - startedAtNanos)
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
    }

    private fun List<String>.withStartPosition(positionSeconds: Long): List<String> {
        if (positionSeconds <= 0) return this
        return when {
            first() == "vlc" || contains("org.videolan.VLC") -> this + "--start-time=$positionSeconds"
            first() == "mpv" -> this + "--start=$positionSeconds"
            else -> this
        }
    }

    companion object {
        fun defaultCommands(): List<List<String>> = listOf(
            listOf("vlc", "--play-and-exit", "--no-video-title-show"),
            listOf(
                "flatpak", "run", "org.videolan.VLC",
                "--play-and-exit", "--no-video-title-show"
            ),
            listOf("mpv", "--force-window=yes")
        )
    }
}
