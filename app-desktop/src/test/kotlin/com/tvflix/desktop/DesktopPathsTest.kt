package com.tvflix.desktop

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class DesktopPathsTest {
    @Test
    fun `Windows uses roaming config and local cache and logs`() {
        val paths = DesktopPaths.forOs(
            osName = "Windows 11",
            userHome = "C:\\Users\\Test",
            appData = "C:\\Users\\Test\\AppData\\Roaming",
            localAppData = "C:\\Users\\Test\\AppData\\Local"
        )

        assertEquals(File("C:\\Users\\Test\\AppData\\Roaming\\TV-Flix"), paths.configDir)
        assertEquals(File("C:\\Users\\Test\\AppData\\Local\\TV-Flix\\Cache"), paths.cacheDir)
        assertEquals(File("C:\\Users\\Test\\AppData\\Local\\TV-Flix\\Logs"), paths.logDir)
    }

    @Test
    fun `Windows falls back to folders under user home`() {
        val paths = DesktopPaths.forOs(
            osName = "Windows 10",
            userHome = "C:\\Users\\Test",
            appData = null,
            localAppData = null
        )

        assertEquals(File("C:\\Users\\Test\\AppData\\Roaming\\TV-Flix"), paths.configDir)
        assertEquals(File("C:\\Users\\Test\\AppData\\Local\\TV-Flix\\Cache"), paths.cacheDir)
    }

    @Test
    fun `Linux keeps existing data location`() {
        val paths = DesktopPaths.forOs(
            osName = "Linux",
            userHome = "/home/test",
            appData = null,
            localAppData = null
        )

        assertEquals(File("/home/test/.cache/tv-flix"), paths.configDir)
        assertEquals(paths.configDir, paths.cacheDir)
        assertEquals(File("/home/test/.cache/tv-flix/logs"), paths.logDir)
    }
}
