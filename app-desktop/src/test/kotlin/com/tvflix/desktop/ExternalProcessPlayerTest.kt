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
                    "--play-and-exit", "--no-video-title-show",
                    "--extraintf=http", "--http-port=8099", "--http-password=tvflix"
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

    @Test
    fun `passes saved position to Flatpak VLC before stream URL`() = runBlocking {
        var startedCommand: List<String>? = null
        val player = ExternalProcessPlayer(
            commands = listOf(listOf("flatpak", "run", "org.videolan.VLC")),
            startProcess = { command ->
                startedCommand = command
                ProcessBuilder("sh", "-c", "sleep 2").start()
            }
        )

        player.play("http://127.0.0.1/stream", "Movie", 1_234)

        assertEquals(
            listOf(
                "flatpak", "run", "org.videolan.VLC", "--start-time=1234",
                "http://127.0.0.1/stream"
            ),
            startedCommand
        )
        assertTrue(player.playbackPositionSeconds()!! >= 1_234)
        assertTrue(player.isPlaying())
        player.stop()
        assertEquals(false, player.isPlaying())
    }
}
