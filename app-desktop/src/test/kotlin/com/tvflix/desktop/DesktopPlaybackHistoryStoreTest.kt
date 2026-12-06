package com.tvflix.desktop

import com.tvflix.shared.model.TorrentFile
import com.tvflix.ui.player.PlaybackHistoryEntry
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DesktopPlaybackHistoryStoreTest {
    @Test
    fun `history survives store recreation and keeps episode position`() {
        val cacheDir = Files.createTempDirectory("tvflix-history").toFile()
        try {
            val entry = PlaybackHistoryEntry(
                itemId = "series:1",
                file = TorrentFile(7, "Сезон 1/Серия 3.mkv", 4_000_000_000),
                positionSeconds = 3_725
            )
            DesktopPlaybackHistoryStore(cacheDir).save(entry)

            val restored = DesktopPlaybackHistoryStore(cacheDir).get("series:1")

            assertEquals(entry, restored)
            assertNull(DesktopPlaybackHistoryStore(cacheDir).get("another-series"))
        } finally {
            cacheDir.deleteRecursively()
        }
    }
}
