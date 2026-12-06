package com.tvflix.desktop

import kotlinx.coroutines.runBlocking
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExternalProcessPlayerTest {
    @Test
    fun `default commands include VLC installed through Flatpak`() {
        assertTrue(
            ExternalProcessPlayer.defaultCommands().contains(
                listOf(
                    "flatpak", "run", "org.videolan.VLC",
                    "--play-and-exit", "--no-video-title-show"
                )
            )
        )
    }

    @Test
    fun `falls back to Flatpak VLC when native VLC is unavailable`() = runBlocking {
        val startedCommands = mutableListOf<List<String>>()
        val player = ExternalProcessPlayer(
            commands = listOf(
                listOf("vlc", "--play-and-exit"),
                listOf("flatpak", "run", "org.videolan.VLC", "--play-and-exit")
            ),
            startProcess = { command ->
                startedCommands += command
                if (command.first() == "vlc") throw IOException("vlc: command not found")
                ProcessBuilder("sh", "-c", "exit 0").start()
            }
        )

        player.play("http://127.0.0.1/stream", "Movie")

        assertEquals(
            listOf(
                "flatpak", "run", "org.videolan.VLC", "--play-and-exit",
                "http://127.0.0.1/stream"
            ),
            startedCommands.last()
        )
    }
}
