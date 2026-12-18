package com.tvflix.catalog

import com.tvflix.shared.model.ContentType
import com.tvflix.shared.model.Quality
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TorrentGamesParserTest {
    @Test
    fun parsesRealMixedCatalogCards() {
        val releases = TorrentGamesParser.parseReleases(
            fixture("torrent-games/movies.html"),
            ContentType.MOVIE
        )

        assertEquals(24, releases.size)
        val first = releases.first()
        assertEquals("torrentgames-110837", first.item.id)
        assertEquals(ContentType.SERIES, first.item.type)
        assertEquals(2024, first.item.year)
        assertEquals(
            "https://torrent-games.games/uploads/posts/2024-10/thumbs/" +
                "ba9864536de564553686da2d1d734759-1.png",
            first.item.posterUrl
        )
        val behemoth = releases.single { it.item.id == "torrentgames-119225" }
        assertEquals("Бегемот! / Behemoth!", behemoth.item.title)
        assertEquals(ContentType.MOVIE, behemoth.item.type)
        assertEquals(2026, behemoth.item.year)
        assertEquals(Quality.FHD_1080, behemoth.item.quality)
        assertEquals(4_799_625_953, behemoth.item.sizeBytes)
        assertEquals(0, behemoth.item.seeds)
        assertTrue(behemoth.item.magnet.isEmpty())
        assertTrue(TorrentGamesParser.hasNextPage(fixture("torrent-games/movies.html")))
    }

    @Test
    fun parsesRealNewReleasesPage() {
        val releases = TorrentGamesParser.parseReleases(
            fixture("torrent-games/new.html"),
            ContentType.MOVIE
        )

        assertEquals(24, releases.size)
        assertEquals("torrentgames-119222", releases.first().item.id)
        assertEquals("Галеристка / The Gallerist", releases.first().item.title)
        assertTrue(TorrentGamesParser.hasNextPage(fixture("torrent-games/new.html")))
    }

    @Test
    fun parsesRealDetailsPage() {
        val details = TorrentGamesParser.parseDetails(fixture("torrent-games/details.html"))

        assertEquals(
            "https://torrent-games.games/uploads/posts/2026-12/thumbs/300x450-3.webp",
            details.posterUrl
        )
        assertEquals(4_799_625_953, details.sizeBytes)
        assertEquals("129707", details.downloadId)
        assertEquals(listOf("Драма", "музыка"), details.genres)
        assertEquals("США", details.country)
        assertEquals(123, details.durationMinutes)
        assertEquals("любительское, дублированное", details.dubbing)
        assertEquals("Тони Гилрой", details.director)
        assertTrue(details.cast.orEmpty().startsWith("Педро Паскаль, Оливия Уайлд"))
        assertTrue(details.description.orEmpty().startsWith("Талантливый виолончелист"))
    }

    @Test
    fun parsesSeriesQualityVariantsAndOnlyCurrentDescription() {
        val details = TorrentGamesParser.parseDetails(fixture("torrent-games/nocturne.html"))

        assertEquals(21, details.variants.size)
        assertEquals("129751", details.variants.first().id)
        assertTrue(details.variants.first().label.contains("WEBRip 1080p"))
        assertTrue(details.variants.any { it.id == "129414" && it.label.contains("WEB-DL 1080p") })
        assertTrue(details.description.orEmpty().startsWith("Комиссар Йона Линн переезжает"))
        assertFalse(details.description.orEmpty().contains("Предыдущее описание"))
    }

    @Test
    fun parsesDlePostSearchResultsAndInfersSeries() {
        val releases = TorrentGamesParser.parseReleases(
            fixture("torrent-games/search.html"),
            ContentType.MOVIE
        )

        assertEquals(3, releases.size)
        assertEquals(2, releases.count { it.item.type == ContentType.MOVIE })
        val animated = releases.single { it.item.id == "torrentgames-118566" }
        assertEquals(ContentType.SERIES, animated.item.type)
        assertEquals(Quality.FHD_1080, animated.item.quality)
        assertEquals("Семейка бегемотов / Семейка Хаппо / The Happos Family", animated.item.title)
    }

    @Test
    fun parsesTop100WithoutGameLinksOrPagination() {
        val html = fixture("torrent-games/top-100.html")
        val releases = TorrentGamesParser.parseReleases(html, ContentType.MOVIE)

        assertEquals(94, releases.size)
        assertEquals("torrentgames-118457", releases.first().item.id)
        assertEquals("Уличный боец / Street Fighter", releases.first().item.title)
        assertEquals(8_997_956_485, releases.first().item.sizeBytes)
        assertTrue(releases.none { it.detailsUrl.contains("/news/") })
        assertFalse(TorrentGamesParser.hasNextPage(html))
    }

    @Test
    fun forcesSeriesForSerialAndAnimeCategories() {
        val releases = TorrentGamesParser.parseReleases(
            fixture("torrent-games/movies.html"),
            ContentType.MOVIE,
            seriesCategory = true
        )

        assertTrue(releases.all { it.item.type == ContentType.SERIES })
    }
}
