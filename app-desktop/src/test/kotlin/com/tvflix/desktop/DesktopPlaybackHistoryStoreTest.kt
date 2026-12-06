package com.tvflix.desktop

import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.ContentType
import com.tvflix.shared.model.Quality
import com.tvflix.shared.model.TorrentFile
import com.tvflix.ui.player.PlaybackHistoryEntry
import java.nio.file.Files
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DesktopPlaybackHistoryStoreTest {
    private fun item(id: String) = CatalogItem(
        id = id,
        type = ContentType.SERIES,
        title = "Сериал $id",
        year = 2024,
        quality = Quality.FHD_1080,
        sizeBytes = 4_000_000_000,
        seeds = 10,
        magnet = "magnet:$id",
        posterUrl = "https://example.com/$id.jpg"
    )

    @Test
    fun `history survives store recreation and keeps episode position`() {
        val cacheDir = Files.createTempDirectory("tvflix-history").toFile()
        try {
            val entry = PlaybackHistoryEntry(
                item = item("series:1"),
                file = TorrentFile(7, "Сезон 1/Серия 3.mkv", 4_000_000_000),
                positionSeconds = 3_725,
                updatedAtMillis = 1_700_000_000_000
            )
            DesktopPlaybackHistoryStore(cacheDir).save(entry)

            val restored = DesktopPlaybackHistoryStore(cacheDir).get("series:1")

            assertEquals(entry, restored)
            assertNull(DesktopPlaybackHistoryStore(cacheDir).get("another-series"))
        } finally {
            cacheDir.deleteRecursively()
        }
    }

    @Test
    fun `all returns entries sorted by last watch time and remove deletes entry`() {
        val cacheDir = Files.createTempDirectory("tvflix-history").toFile()
        try {
            val store = DesktopPlaybackHistoryStore(cacheDir)
            val file = TorrentFile(1, "a.mkv", 1_000)
            store.save(PlaybackHistoryEntry(item("old"), file, 10, updatedAtMillis = 1_000))
            store.save(PlaybackHistoryEntry(item("new"), file, 20, updatedAtMillis = 2_000))

            assertEquals(listOf("new", "old"), store.all().map { it.itemId })
            assertEquals(listOf("new", "old"), DesktopPlaybackHistoryStore(cacheDir).all().map { it.itemId })

            store.remove("new")
            assertNull(store.get("new"))
            assertEquals(listOf("old"), DesktopPlaybackHistoryStore(cacheDir).all().map { it.itemId })
        } finally {
            cacheDir.deleteRecursively()
        }
    }

    @Test
    fun `old format entries without item data are still readable`() {
        val cacheDir = Files.createTempDirectory("tvflix-history").toFile()
        try {
            val properties = Properties()
            // "legacy:1" в Base64 URL без паддинга
            val prefix = "entry." + java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString("legacy:1".toByteArray())
            properties.setProperty("$prefix.file.index", "3")
            properties.setProperty("$prefix.file.name", "Season 1/Episode 2.mkv")
            properties.setProperty("$prefix.file.size", "500")
            properties.setProperty("$prefix.position", "120")
            java.io.File(cacheDir, "playback-history.properties")
                .outputStream().use { properties.store(it, null) }

            val restored = DesktopPlaybackHistoryStore(cacheDir).get("legacy:1")

            assertEquals(120, restored?.positionSeconds)
            assertEquals(3, restored?.file?.index)
            assertEquals("Episode 2.mkv", restored?.item?.title)
            assertTrue(restored?.updatedAtMillis == 0L)
        } finally {
            cacheDir.deleteRecursively()
        }
    }
}
