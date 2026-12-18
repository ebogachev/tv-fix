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
            ExternalProcessPlayer.defaultCommands(osName = "Linux").contains(
                listOf(
                    "flatpak", "run", "org.videolan.VLC",
                    "--play-and-exit", "--no-video-title-show",
                    "--extraintf=http", "--http-port=8099", "--http-password=tvflix"
                )
            )
        )
    }

    @Test
    fun `Windows commands include standard VLC installation path`() {
        val commands = ExternalProcessPlayer.defaultCommands(
            osName = "Windows 11",
            programFiles = "C:\\Program Files",
            programFilesX86 = null
        )

        assertTrue(commands.any { it.first() == "C:\\Program Files\\VideoLAN\\VLC\\vlc.exe" })
        assertTrue(commands.none { it.contains("flatpak") })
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
                startTestProcess()
            }
        )

        player.play("http://127.0.0.1/stream", "Movie")

        assertEquals(
            listOf(
                "flatpak", "run", "org.videolan.VLC", "--play-and-exit",
                "http://127.0.0.1/stream", ":meta-title=Movie"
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
                startTestProcess(delaySeconds = 2)
            }
        )

        player.play("http://127.0.0.1/stream", "Movie", 1_234)

        assertEquals(
            listOf(
                "flatpak", "run", "org.videolan.VLC", "--start-time=1234",
                "http://127.0.0.1/stream", ":meta-title=Movie"
            ),
            startedCommand
        )
        assertTrue(player.playbackPositionSeconds()!! >= 1_234)
        assertTrue(player.isPlaying())
        player.stop()
        assertEquals(false, player.isPlaying())
    }

    @Test
    fun `playlist items get readable titles with absolute Windows VLC path`() = runBlocking {
        var startedCommand: List<String>? = null
        val executable = "C:\\Program Files\\VideoLAN\\VLC\\vlc.exe"
        val player = ExternalProcessPlayer(
            commands = listOf(listOf(executable, "--play-and-exit")),
            startProcess = { command ->
                startedCommand = command
                startTestProcess(delaySeconds = 2)
            }
        )

        player.play(
            streamUrls = listOf("http://127.0.0.1/stream?index=2", "http://127.0.0.1/stream?index=3"),
            title = "Декстер",
            startPositionSeconds = 0,
            itemTitles = listOf("Декстер — S01E02.mkv", "Декстер — S01E03.mkv")
        )

        assertEquals(
            listOf(
                executable, "--play-and-exit",
                "http://127.0.0.1/stream?index=2", ":meta-title=Декстер — S01E02.mkv",
                "http://127.0.0.1/stream?index=3", ":meta-title=Декстер — S01E03.mkv"
            ),
            startedCommand
        )
        player.stop()
    }

    private fun startTestProcess(delaySeconds: Int = 0): Process {
        val windows = System.getProperty("os.name").startsWith("Windows")
        val command = when {
            windows && delaySeconds == 0 -> listOf("cmd", "/c", "exit 0")
            windows -> listOf("cmd", "/c", "ping -n ${delaySeconds + 1} 127.0.0.1 >nul")
            delaySeconds == 0 -> listOf("sh", "-c", "exit 0")
            else -> listOf("sh", "-c", "sleep $delaySeconds")
        }
        return ProcessBuilder(command).start()
    }
}
