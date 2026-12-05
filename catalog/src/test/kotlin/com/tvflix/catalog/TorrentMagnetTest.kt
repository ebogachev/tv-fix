package com.tvflix.catalog

import kotlin.test.Test
import kotlin.test.assertEquals

class TorrentMagnetTest {
    @Test
    fun `magnet keeps trackers from torrent`() {
        val primary = "udp://tracker.example:1337/announce"
        val backup = "http://backup.example/announce"
        val torrent = (
            "d8:announce${primary.length}:$primary" +
                "13:announce-listll${primary.length}:$primary" +
                "el${backup.length}:$backup" + "ee" +
                "4:infod4:name4:film6:lengthi1024eee"
            ).encodeToByteArray()

        val magnet = TorrentMagnet.fromTorrent(torrent)

        assertEquals(
            "magnet:?xt=urn:btih:${TorrentMagnet.infoHash(torrent)}" +
                "&tr=udp%3A%2F%2Ftracker.example%3A1337%2Fannounce" +
                "&tr=http%3A%2F%2Fbackup.example%2Fannounce",
            magnet
        )
    }
}
