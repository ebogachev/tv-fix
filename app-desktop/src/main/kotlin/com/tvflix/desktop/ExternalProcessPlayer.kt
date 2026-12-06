package com.tvflix.desktop

import com.tvflix.shared.player.Player
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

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

    override suspend fun play(streamUrl: String, title: String) = withContext(Dispatchers.IO) {
        require(streamUrl.isNotBlank()) { "Stream URL must not be blank" }
        mutex.withLock {
            stopLocked()
            val failures = mutableListOf<String>()
            for (command in commands) {
                try {
                    process = startProcess(command + streamUrl)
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

    override suspend fun stop() = withContext(Dispatchers.IO) {
        mutex.withLock { stopLocked() }
    }

    private fun stopLocked() {
        process?.let { running ->
            running.destroy()
            process = null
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
