package com.tvflix.catalog

import com.tvflix.shared.model.ContentType
import com.tvflix.shared.model.Quality
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RutrackerParserTest {
    @Test
    fun parsesRealMovieForumTopics() {
        val topics = RutrackerParser.parseForumTopics(
            rutrackerFixture("viewforum-movies-hd.html"),
            ContentType.MOVIE
        )

        assertEquals(50, topics.size)
        assertEquals(50, topics.map { it.item.id }.distinct().size)
        assertTrue(topics.all { it.item.type == ContentType.MOVIE })
        val first = topics.first()
        assertEquals("viewtopic.php?t=6420808", first.detailsUrl)
        assertEquals("rutracker-6420808", first.item.id)
        assertEquals("Миссия невыполнима: Смертельная расплата. Часть первая", first.item.title)
        assertEquals("Mission: Impossible – Dead Reckoning Part One", first.item.originalTitle)
        assertEquals(2023, first.item.year)
        assertEquals("США", first.item.country)
        assertEquals(listOf("боевик", "триллер", "приключения"), first.item.genres)
        assertEquals("WEB-DLRip-AVC", first.item.qualityLabel)
        assertEquals(Quality.UNKNOWN, first.item.quality)
        assertEquals("Кристофер Маккуорри / Christopher McQuarrie", first.item.director)
        assertEquals(279, first.item.seeds)
        assertEquals(10, first.item.leeches)
        assertEquals(4_885_525_299, first.item.sizeBytes)
        assertTrue(first.item.magnet.isEmpty())
        assertNull(first.item.posterUrl)
    }

    @Test
    fun parsesMultiCountryAndMultiSegmentTitles() {
        val topics = RutrackerParser.parseForumTopics(
            rutrackerFixture("viewforum-movies-hd.html"),
            ContentType.MOVIE
        )
        val bastarden = topics.first { it.item.title == "Меч короля" }

        assertEquals("Bastarden / The Promised Land", bastarden.item.originalTitle)
        assertEquals("Дания, Швеция, Норвегия, Германия", bastarden.item.country)
        assertEquals(listOf("драма", "биография", "история"), bastarden.item.genres)
        assertEquals("HDRip-AVC", bastarden.item.qualityLabel)
        assertEquals("Николай Арсель / Nikolaj Arcel", bastarden.item.director)
        assertEquals(2023, bastarden.item.year)
    }

    @Test
    fun parsesRealSeriesForumTopics() {
        val topics = RutrackerParser.parseForumTopics(
            rutrackerFixture("viewforum-series-hd.html"),
            ContentType.SERIES
        )

        assertEquals(50, topics.size)
        assertTrue(topics.all { it.item.type == ContentType.SERIES })
        val polden = topics.single { it.item.id == "rutracker-6916677" }
        assertEquals("Полдень", polden.item.title)
        assertNull(polden.item.originalTitle)
        assertEquals(2026, polden.item.year)
        assertNull(polden.item.country)
        assertEquals(listOf("Фантастика", "триллер"), polden.item.genres)
        assertEquals("WEBRip 1080p", polden.item.qualityLabel)
        assertEquals(Quality.FHD_1080, polden.item.quality)
        assertEquals("Клим Козинский", polden.item.director)
        assertEquals(1076, polden.item.seeds)
        assertEquals(392, polden.item.leeches)
        assertEquals(9_212_704_850, polden.item.sizeBytes)
        val zhizn = topics.single { it.item.id == "rutracker-6928518" }
        assertEquals("Жизнь заново", zhizn.item.title)
        assertEquals("Россия", zhizn.item.country)
        assertEquals(listOf("драма"), zhizn.item.genres)
    }

    @Test
    fun detectsNextPageFromPaginationLinks() {
        val moviesHtml = rutrackerFixture("viewforum-movies-hd.html")
        val seriesHtml = rutrackerFixture("viewforum-series-hd.html")

        assertTrue(RutrackerParser.hasNextPage(moviesHtml, 0))
        assertTrue(RutrackerParser.hasNextPage(moviesHtml, 50))
        assertTrue(RutrackerParser.hasNextPage(moviesHtml, 7600))
        assertFalse(RutrackerParser.hasNextPage(moviesHtml, 7650))
        assertTrue(RutrackerParser.hasNextPage(seriesHtml, 0))
        assertFalse(RutrackerParser.hasNextPage(seriesHtml, 6000))
    }

    @Test
    fun parsesRealMovieTopicDetails() {
        val details = RutrackerParser.parseTopicDetails(rutrackerFixture("viewtopic-movie.html"))

        assertEquals(
            "magnet:?xt=urn:btih:CA9318132FAB856308E65D708D4ECE9ECF9C5768" +
                "&tr=http%3A%2F%2Fbt3.t-ru.org%2Fann%3Fmagnet",
            details.magnet
        )
        assertEquals(
            "https://i2.imageban.ru/out/2023/10/27/6069df5e93dfd59094c4e6a36591e800.png",
            details.posterUrl
        )
        assertEquals("Миссия невыполнима: Смертельная расплата. Часть первая", details.title.title)
        assertEquals("Mission: Impossible – Dead Reckoning Part One", details.title.originalTitle)
        assertEquals(2023, details.year)
        assertEquals("США", details.country)
        assertEquals(listOf("боевик", "триллер", "приключения"), details.genres)
        assertEquals(167, details.durationMinutes)
        assertEquals("Кристофер Маккуорри / Christopher McQuarrie", details.director)
        assertTrue(details.cast.orEmpty().startsWith("Том Круз, Хейли Этвелл"))
        assertEquals(
            "Итан Хант и его команда противостоят системе искусственного интеллекта Entity, " +
                "которая вышла из под контроля и стала угрозой человечества.",
            details.description
        )
        assertEquals("WEB-DLRip-AVC", details.qualityLabel)
        assertEquals(Quality.UNKNOWN, details.quality)
    }

    @Test
    fun parsesRealSeriesTopicDetails() {
        val details = RutrackerParser.parseTopicDetails(rutrackerFixture("viewtopic-series.html"))

        assertEquals(
            "magnet:?xt=urn:btih:9C795E6F7419CE75A841D5B8CBFC93ABE4B21297" +
                "&tr=http%3A%2F%2Fbt4.t-ru.org%2Fann%3Fmagnet",
            details.magnet
        )
        assertEquals(
            "https://i128.fastpic.org/big/2026/1001/5c/5c8c565fce34db90ec2a9800e36f415c.jpg",
            details.posterUrl
        )
        assertEquals("Полдень", details.title.title)
        assertNull(details.title.originalTitle)
        assertEquals(2026, details.year)
        assertEquals("Россия", details.country)
        assertEquals(listOf("Фантастика", "триллер"), details.genres)
        assertEquals(45, details.durationMinutes)
        assertEquals("Клим Козинский", details.director)
        assertTrue(details.cast.orEmpty().startsWith("Юрий Колокольников, Максим Матвеев"))
        assertTrue(
            details.description.orEmpty()
                .startsWith("По мотивам романа братьев Стругацких «Жук в муравейнике».")
        )
        assertTrue(details.description.orEmpty().contains("спасти всю Землю от катастрофы"))
        assertEquals("WEBRip 1080p", details.qualityLabel)
        assertEquals(Quality.FHD_1080, details.quality)
        assertEquals(
            ContentType.SERIES,
            RutrackerParser.detectType(
                "Полдень / Сезон: 1 / Серии: 1-6 из 6 (Клим Козинский) " +
                    "[2026, Фантастика, триллер, WEBRip 1080p] + Sub Rus",
                ContentType.MOVIE
            )
        )
    }

    @Test
    fun parsesDubbingFromTranslationField() {
        val html = """
            <h1 class="maintitle">Фильм [2024, США, WEBRip]</h1>
            <div class="post_body"><span class="post-b">Перевод:</span> Дублированный</div>
        """.trimIndent()

        val details = RutrackerParser.parseTopicDetails(html)

        assertEquals("Дублированный", details.dubbing)
    }

    @Test
    fun toleratesTopicWithoutMagnetAndMediaFields() {
        val html = """
            <html><body>
            <h1 class="maintitle"><a href="viewtopic.php?t=1">How to torrent safely with Amnezia VPN</a></h1>
            <div class="post_body">Just some guide text without release fields.</div>
            </body></html>
        """.trimIndent()

        val details = RutrackerParser.parseTopicDetails(html)

        assertEquals("How to torrent safely with Amnezia VPN", details.title.title)
        assertNull(details.magnet)
        assertNull(details.posterUrl)
        assertNull(details.description)
        assertNull(details.country)
        assertTrue(details.genres.isEmpty())
        assertNull(details.year)
        assertNull(details.durationMinutes)
        assertNull(details.director)
        assertNull(details.cast)
        assertNull(details.qualityLabel)
        assertEquals(Quality.UNKNOWN, details.quality)
    }

    @Test
    fun parsesTitleWithSeveralBracketGroups() {
        val parsed = RutrackerParser.parseTitle(
            "Оппенгеймер / Oppenheimer (Кристофер Нолан / Christopher Nolan) " +
                "[2023, США, Великобритания, биография, драма, история, BDRip-AVC] [IMAX] Dub (Bravo Records)"
        )

        assertEquals("Оппенгеймер", parsed.title)
        assertEquals("Oppenheimer", parsed.originalTitle)
        assertEquals(2023, parsed.year)
        assertEquals("США, Великобритания", parsed.country)
        assertEquals(listOf("биография", "драма", "история"), parsed.genres)
        assertEquals("BDRip-AVC", parsed.qualityLabel)
        assertEquals("Кристофер Нолан / Christopher Nolan", parsed.director)
    }

    @Test
    fun parsesTitleWithoutBracketAndQuality() {
        val plain = RutrackerParser.parseTitle("Декабристка")
        assertEquals("Декабристка", plain.title)
        assertNull(plain.originalTitle)
        assertNull(plain.year)
        assertNull(plain.country)
        assertTrue(plain.genres.isEmpty())
        assertNull(plain.qualityLabel)
        assertNull(plain.director)

        val noQuality = RutrackerParser.parseTitle(
            "Название / Original (Режиссёр) [2020, США, драма]"
        )
        assertNull(noQuality.qualityLabel)
        assertEquals(listOf("драма"), noQuality.genres)
        assertEquals(2020, noQuality.year)
    }

    @Test
    fun parsesSeriesTitleWithSeasonSegments() {
        val parsed = RutrackerParser.parseTitle(
            "Условный мент / Сезон: 7 / Серии: 1-12 из 120 (Екатерина Терентьева) " +
                "[2026, детектив, WEBRip 1080p]"
        )

        assertEquals("Условный мент", parsed.title)
        assertNull(parsed.originalTitle)
        assertEquals(2026, parsed.year)
        assertNull(parsed.country)
        assertEquals(listOf("детектив"), parsed.genres)
        assertEquals("WEBRip 1080p", parsed.qualityLabel)
        assertEquals("Екатерина Терентьева", parsed.director)
    }

    @Test
    fun detectsSeriesTypeFromSeasonAndEpisodeMarkers() {
        assertEquals(
            ContentType.SERIES,
            RutrackerParser.detectType("Полдень / Сезон: 1 / Серии: 1-6 из 6 [2026]", ContentType.MOVIE)
        )
        assertEquals(
            ContentType.SERIES,
            RutrackerParser.detectType("Матрёшки [S01] (2026)", ContentType.MOVIE)
        )
        assertEquals(
            ContentType.MOVIE,
            RutrackerParser.detectType("Оппенгеймер / Oppenheimer [2023]", ContentType.MOVIE)
        )
    }

    @Test
    fun parsesDurationsToMinutes() {
        assertEquals(167, RutrackerParser.parseDuration("02:46:43"))
        assertEquals(95, RutrackerParser.parseDuration("01:35:00"))
        assertEquals(45, RutrackerParser.parseDuration("00:45:12"))
        assertEquals(45, RutrackerParser.parseDuration("~ 00:45:00"))
        assertEquals(45, RutrackerParser.parseDuration("6 серий по ~ 00:45:00"))
        assertEquals(135, RutrackerParser.parseDuration("135 мин."))
        assertNull(RutrackerParser.parseDuration("неизвестно"))
    }
}

internal fun rutrackerFixture(name: String): String {
    val resource = checkNotNull(
        Thread.currentThread().contextClassLoader.getResource("fixtures/rutracker/$name")
    )
    return resource.openStream().bufferedReader(charset("windows-1251")).use { it.readText() }
}
