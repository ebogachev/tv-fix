package com.tvflix.catalog

import com.tvflix.shared.model.ContentType
import com.tvflix.shared.model.Quality
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RutorParserTest {
    @Test
    fun parsesReleaseRowsAndSkipsRowsWithoutMagnet() {
        val items = RutorParser.parse(fixture("top-new.html"), ContentType.MOVIE)

        assertEquals(3, items.size)
        val first = items.first()
        assertEquals("rutor-100001", first.id)
        assertEquals(ContentType.MOVIE, first.type)
        assertEquals("Дюна: Часть вторая / Dune: Part Two", first.title)
        assertEquals(2024, first.year)
        assertEquals(Quality.FHD_1080, first.quality)
        assertEquals(2_684_354_560, first.sizeBytes)
        assertEquals(321, first.seeds)
        assertEquals(
            "magnet:?xt=urn:btih:0123456789abcdef0123456789abcdef01234567&dn=Dune+2",
            first.magnet
        )
        assertEquals(ContentType.SERIES, items[1].type)
        assertEquals(Quality.REMUX, items[2].quality)
    }

    @Test
    fun normalizesTwentyReleaseTitles() {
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
            ExpectedTitle("Тед Лассо / Ted Lasso", null, Quality.FHD_1080)
        )

        assertEquals(20, titles.size)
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

    private data class ExpectedTitle(val title: String, val year: Int?, val quality: Quality)
}

internal fun fixture(name: String): String {
    val resource = checkNotNull(Thread.currentThread().contextClassLoader.getResource("fixtures/$name"))
    return resource.openStream().bufferedReader(Charsets.UTF_8).use { it.readText() }
}
