package com.tvflix.catalog

import com.tvflix.shared.model.ContentType
import com.tvflix.shared.model.Quality
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RutorParserTest {
    @Test
    fun parsesRealReleaseRows() {
        val releases = RutorParser.parseReleases(fixture("top-new.html"), ContentType.MOVIE)

        assertEquals(24, releases.size)
        val first = releases.first()
        assertEquals(
            "https://rutor.org.in/filmi/94237-el-ser-querido-2026-rutor-1104469.html",
            first.detailsUrl
        )
        assertEquals("rutor-1104469", first.item.id)
        assertEquals(ContentType.MOVIE, first.item.type)
        assertEquals("Любовь моя / El ser querido", first.item.title)
        assertEquals(2026, first.item.year)
        assertEquals(Quality.FHD_1080, first.item.quality)
        assertEquals(9_923_948_339, first.item.sizeBytes)
        assertEquals(0, first.item.seeds)
        assertTrue(first.item.magnet.isEmpty())
        assertEquals(
            ContentType.SERIES,
            releases.single { it.item.title == "Матрёшки" }.item.type
        )
    }

    @Test
    fun findsTorrentDownloadOnRealDetailsPage() {
        val details = fixture("details.html")

        assertNull(RutorParser.magnetFromDetails(details))
        assertEquals(
            "https://rutor.org.in/index.php?do=download&id=90834",
            RutorParser.torrentUrlFromDetails(details)
        )
    }

    @Test
    fun buildsMagnetFromBencodedInfoDictionary() {
        val torrent = "d4:infod6:lengthi1e4:name4:testee".toByteArray()

        assertEquals(
            "magnet:?xt=urn:btih:26bbf26111e1f1f37def07e192b2597bdcc49f68",
            TorrentMagnet.fromTorrent(torrent)
        )
    }

    @Test
    fun normalizesSyntheticAndRealReleaseTitles() {
        val titles = fixture("titles.txt").lines().filter { it.isNotBlank() }
        val expected = listOf(
            ExpectedTitle("Дюна: Часть вторая / Dune: Part Two", 2024, Quality.FHD_1080),
            ExpectedTitle("Оппенгеймер / Oppenheimer", 2023, Quality.UHD_2160),
            ExpectedTitle("Интерстеллар / Interstellar", 2014, Quality.REMUX),
            ExpectedTitle("Побег из Шоушенка / The Shawshank Redemption", 1994, Quality.HD_720),
            ExpectedTitle("Тёмный рыцарь / The Dark Knight", 2008, Quality.FHD_1080),
            ExpectedTitle("1+1 / Intouchables", 2011, Quality.FHD_1080),
            ExpectedTitle("Начало / Inception", 2010, Quality.HD_720),
            ExpectedTitle("Форрест Гамп / Forrest Gump", 1994, Quality.SD),
            ExpectedTitle("Паразиты / Gisaengchung", 2019, Quality.FHD_1080),
            ExpectedTitle("Джентльмены / The Gentlemen", 2019, Quality.HD_720),
            ExpectedTitle("Очень странные дела / Stranger Things", 2016, Quality.FHD_1080),
            ExpectedTitle("Во все тяжкие / Breaking Bad", 2008, Quality.HD_720),
            ExpectedTitle("Настоящий детектив / True Detective", 2014, Quality.FHD_1080),
            ExpectedTitle("Последний из нас / The Last of Us", 2023, Quality.UHD_2160),
            ExpectedTitle("Чернобыль / Chernobyl", 2019, Quality.FHD_1080),
            ExpectedTitle("The Dark Knight", 2008, Quality.FHD_1080),
            ExpectedTitle("Dune Part Two", 2024, Quality.UHD_2160),
            ExpectedTitle("Плохие парни до конца / Bad Boys: Ride or Die", 2024, Quality.CAMRIP),
            ExpectedTitle("Гладиатор II / Gladiator II", 2024, Quality.CAMRIP),
            ExpectedTitle("Тед Лассо / Ted Lasso", null, Quality.FHD_1080),
            ExpectedTitle("Любовь моя / El ser querido", 2026, Quality.FHD_1080),
            ExpectedTitle("Декстер: Воскрешение / Dexter: Resurrection", 2026, Quality.UNKNOWN),
            ExpectedTitle("Воскресенье, проклятое воскресенье / Sunday Bloody Sunday", 1971, Quality.REMUX),
            ExpectedTitle("Матрёшки", 2026, Quality.FHD_1080),
            ExpectedTitle("Властелин колец: Кольца власти / The Lord of the Rings: The Rings of Power", 2026, Quality.FHD_1080),
            ExpectedTitle("Нападение на Рио Браво / Gunfight at Rio Bravo", 2023, Quality.UNKNOWN),
            ExpectedTitle("Али Джи: Кто я? / Ali G: Who Iz I?", 2026, Quality.FHD_1080),
            ExpectedTitle("Танк / Наземный корабль / Landship", 2026, Quality.UNKNOWN),
            ExpectedTitle("Королева ринга / Queen of the Ring", 2024, Quality.FHD_1080),
            ExpectedTitle("Одиссея / The Odyssey", 2026, Quality.CAMRIP)
        )

        assertEquals(30, titles.size)
        assertEquals(expected.size, titles.size)
        titles.zip(expected).forEachIndexed { index, (raw, expectedTitle) ->
            val actual = RutorParser.normalize(raw)
            assertEquals(expectedTitle.title, actual.title, "title at line ${index + 1}")
            assertEquals(expectedTitle.year, actual.year, "year at line ${index + 1}")
            assertEquals(expectedTitle.quality, actual.quality, "quality at line ${index + 1}")
        }
    }

    @Test
    fun convertsRutorSizesToBytes() {
        assertEquals(512, RutorParser.parseSize("512 B"))
        assertEquals(1_536, RutorParser.parseSize("1,5 KB"))
        assertEquals(2_097_152, RutorParser.parseSize("2 MB"))
        assertEquals(3_221_225_472, RutorParser.parseSize("3 GiB"))
        assertEquals(1_099_511_627_776, RutorParser.parseSize("1 TB"))
        assertEquals(1_535_450_808, RutorParser.parseSize("1.43 Гб"))
        assertEquals(9_923_948_339, RutorParser.parseSize("9.24 GB (9923948339 Bytes)"))
        assertNull(RutorParser.parseSize("unknown"))
    }

    @Test
    fun takesYearFromReleaseDateWhenTitleHasNoYear() {
        val normalized = RutorParser.normalize("Крепкий орешек / Die Hard [BDRip 720p]", "18-Июл-88")

        assertEquals(1988, normalized.year)
        assertEquals("Крепкий орешек / Die Hard", normalized.title)
    }

    @Test
    fun parsesShortDateYearAsCurrentCentury() {
        assertEquals(2021, RutorParser.normalize("Тед Лассо [S01]", "12-Мар-21").year)
    }

    @Test
    fun parsesAbsolutePostersFromCatalog() {
        val releases = RutorParser.parseReleases(fixture("top-new.html"), ContentType.MOVIE)

        assertEquals(
            "https://rutor.org.in/uploads/posts/2026-10/film-1104469-0dd6e3f652840ed7-poster.webp",
            releases.first().item.posterUrl
        )
    }

    @Test
    fun parsesDleSearchResult() {
        val releases = RutorParser.parseReleases(fixture("search.html"), ContentType.MOVIE, inferType = true)

        val release = releases.single()
        assertEquals("https://rutor.org.in/filmi/94767-mobland-2025-rutor-1108681.html", release.detailsUrl)
        assertEquals("Гангстерленд / MobLand", release.item.title)
        assertEquals(ContentType.SERIES, release.item.type)
        assertEquals(2026, release.item.year)
        assertEquals(Quality.FHD_1080, release.item.quality)
        assertEquals(
            "https://rutor.org.in/uploads/posts/2026-11/nov07-auto1107-1259-1106694-6ab6f7b508915287-poster-331cfb650c7d.webp",
            release.item.posterUrl
        )
    }

    @Test
    fun parsesPeerStatsByNewsId() {
        val stats = RutorParser.parsePeerStats(fixture("peer-stats.json"))

        assertEquals(20, stats.size)
        assertEquals(670, stats["96435"])
        assertEquals(28, stats["94237"])
        assertEquals(21, stats["96477"])
    }

    @Test
    fun parsesSecondCategoryPagesAndPagination() {
        val moviesHtml = fixture("movies-page-2.html")
        val movies = RutorParser.parseReleases(moviesHtml, ContentType.MOVIE)
        val seriesHtml = fixture("series-page-2.html")
        val series = RutorParser.parseReleases(seriesHtml, ContentType.SERIES)

        assertEquals(24, movies.size)
        assertEquals(19, movies.count { it.item.type == ContentType.MOVIE })
        assertEquals(5, movies.count { it.item.type == ContentType.SERIES })
        assertTrue(RutorParser.hasNextPage(moviesHtml))
        assertEquals(24, series.size)
        assertTrue(series.all { it.item.type == ContentType.SERIES })
        assertTrue(RutorParser.hasNextPage(seriesHtml))
    }

    private data class ExpectedTitle(val title: String, val year: Int?, val quality: Quality)
}

internal fun fixture(name: String): String {
    val resource = checkNotNull(Thread.currentThread().contextClassLoader.getResource("fixtures/$name"))
    return resource.openStream().bufferedReader(Charsets.UTF_8).use { it.readText() }
}
