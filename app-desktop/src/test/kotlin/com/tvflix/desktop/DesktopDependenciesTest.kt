package com.tvflix.desktop

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DesktopDependenciesTest {
    @Test
    fun `bundled TorrServer is extracted once on Windows`() {
        val root = Files.createTempDirectory("tvflix-torrserver").toFile()
        try {
            val paths = DesktopPaths(root.resolve("cache"), root.resolve("config"), root.resolve("logs"))
            val content = ByteArray(128) { it.toByte() }
            val binary = DesktopDependencies.bundledTorrServerBinary(
                paths = paths,
                osName = "Windows 11"
            ) { content.inputStream() }

            assertTrue(binary!!.isFile)
            assertContentEquals(content, binary.readBytes())
            assertTrue(DesktopDependencies.isExecutableBinary(binary, "Windows 11"))
            assertEquals(
                binary,
                DesktopDependencies.bundledTorrServerBinary(paths, "Windows 11") { null }
            )
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `bundled Windows TorrServer is not used on Linux`() {
        val root = Files.createTempDirectory("tvflix-torrserver").toFile()
        try {
            val paths = DesktopPaths(root.resolve("cache"), root.resolve("config"), root.resolve("logs"))
            assertNull(
                DesktopDependencies.bundledTorrServerBinary(paths, "Linux") {
                    error("Resource must not be loaded")
                }
            )
        } finally {
            root.deleteRecursively()
        }
    }
}
