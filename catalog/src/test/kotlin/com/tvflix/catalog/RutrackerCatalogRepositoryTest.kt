package com.tvflix.catalog

import com.tvflix.shared.model.CatalogFilter
import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.ContentType
import com.tvflix.shared.model.Quality
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RutrackerCatalogRepositoryTest {
    @Test
    fun loadsNewMoviesFromFreshestForum() = runBlocking {
        val client = FakeClient(mapOf("viewforum.php?f=1950" to rutrackerFixture("viewforum-movies-hd.html")))
        val repository = RutrackerCatalogRepository(client)

        val movies = repository.items(ContentType.MOVIE, CatalogFilter.New)

        assertEquals(50, movies.size)
        assertTrue(movies.all { it.type == ContentType.MOVIE })
        assertEquals("rutracker-6420808", movies.first().id)
        assertEquals(279, movies.first().seeds)
        assertEquals(10, movies.first().leeches)
        assertTrue(movies.all { it.magnet.isEmpty() })
        assertEquals(listOf("viewforum.php?f=1950"), client.pageRequests)
        assertTrue(client.byteRequests.isEmpty())
    }

    @Test
    fun loadsNewSeriesFromAiringForum() = runBlocking {
        val client = FakeClient(mapOf("viewforum.php?f=842" to rutrackerFixture("viewforum-series-hd.html")))
        val repository = RutrackerCatalogRepository(client)

        val series = repository.items(ContentType.SERIES, CatalogFilter.New)

        assertEquals(50, series.size)
        assertTrue(series.all { it.type == ContentType.SERIES })
        assertEquals("Жизнь заново", series.first().title)
        assertEquals(listOf("viewforum.php?f=842"), client.pageRequests)
    }

    @Test
    fun loadsForumFilterPageWithStartOffset() = runBlocking {
        val client = FakeClient(
            mapOf("viewforum.php?f=81&start=50" to rutrackerFixture("viewforum-series-hd.html"))
        )
        val repository = RutrackerCatalogRepository(client)

        val page = repository.itemsPage(ContentType.SERIES, CatalogFilter.Forum(81, "Русские сериалы (HD)"), 2)

        assertEquals(2, page.page)
        assertEquals(50, page.items.size)
        assertTrue(page.hasNext)
        assertEquals(listOf("viewforum.php?f=81&start=50"), client.pageRequests)
    }

    @Test
    fun acceptsSectionForumIdAsWellAsSubsection() = runBlocking {
        val client = FakeClient(
            mapOf("viewforum.php?f=7" to rutrackerFixture("viewforum-movies-hd.html"))
        )
        val repository = RutrackerCatalogRepository(client)

        val page = repository.itemsPage(ContentType.MOVIE, CatalogFilter.Forum(7, "Зарубежное кино"), 1)

        assertEquals(50, page.items.size)
        assertEquals(listOf("viewforum.php?f=7"), client.pageRequests)
    }

    @Test
    fun filtersByYearFromTopicTitles() = runBlocking {
        val client = FakeClient(mapOf("viewforum.php?f=1950" to rutrackerFixture("viewforum-movies-hd.html")))
        val repository = RutrackerCatalogRepository(client)

        val items = repository.items(ContentType.MOVIE, CatalogFilter.Year(2023))

        assertEquals(26, items.size)
        assertTrue(items.all { it.year == 2023 && it.type == ContentType.MOVIE })
        assertEquals(listOf("viewforum.php?f=1950"), client.pageRequests)
    }

    @Test
    fun returnsEmptyPageForGenreFilter() = runBlocking {
        val client = FakeClient(emptyMap())
        val repository = RutrackerCatalogRepository(client)

        val page = repository.itemsPage(ContentType.MOVIE, CatalogFilter.Genre("boeviki"), 1)

        assertTrue(page.items.isEmpty())
        assertFalse(page.hasNext)
        assertTrue(client.pageRequests.isEmpty())
    }

    @Test
    fun exposesRutrackerCategoryTree() {
        val repository = RutrackerCatalogRepository(FakeClient(emptyMap()))

        assertEquals(RutrackerCategories.MOVIES, repository.categories(ContentType.MOVIE))
        assertEquals(RutrackerCategories.SERIES, repository.categories(ContentType.SERIES))
    }

    @Test
    fun returnsDistinctYearsFromFreshForum() = runBlocking {
        val client = FakeClient(
            mapOf(
                "viewforum.php?f=1950" to rutrackerFixture("viewforum-movies-hd.html"),
                "viewforum.php?f=842" to rutrackerFixture("viewforum-series-hd.html")
            )
        )
        val repository = RutrackerCatalogRepository(client)

        assertEquals(
            listOf(2025, 2024, 2023, 2022, 2021),
            repository.years(ContentType.MOVIE)
        )
        assertEquals(
            listOf(2026, 2025, 2024, 2023, 2022, 2020, 2018, 2017, 2015, 2014, 2012, 2011, 2008, 2002),
            repository.years(ContentType.SERIES)
        )
        assertEquals(2, client.pageRequests.size)
    }

    @Test
    fun searchesThroughTrackerEndpoint() = runBlocking {
        val client = FakeClient { url ->
            when {
                url.startsWith(RutrackerCatalogRepository.SEARCH_PATH) ->
                    rutrackerFixture("viewforum-movies-hd.html")
                else -> error("Unexpected URL: $url")
            }
        }
        val repository = RutrackerCatalogRepository(client)

        val items = repository.search("Миссия", ContentType.MOVIE)

        assertEquals(50, items.size)
        assertTrue(items.all { it.type == ContentType.MOVIE })
        assertEquals(
            listOf(RutrackerCatalogRepository.SEARCH_PATH + "%D0%9C%D0%B8%D1%81%D1%81%D0%B8%D1%8F"),
            client.pageRequests
        )
        assertTrue(repository.search("  ").isEmpty())
        assertEquals(1, client.pageRequests.size)
    }

    @Test
    fun enrichesDetailsFromTopicPage() = runBlocking {
        val client = FakeClient(
            mapOf("viewforum.php?f=1950" to rutrackerFixture("viewforum-movies-hd.html")),
            fallback = { url ->
                when {
                    url.startsWith("viewtopic.php") -> rutrackerFixture("viewtopic-movie.html")
                    else -> error("Unexpected URL: $url")
                }
            }
        )
        val repository = RutrackerCatalogRepository(client)
        val item = repository.items(ContentType.MOVIE, CatalogFilter.New).first()

        val details = repository.details(item)

        assertEquals(item.id, details.id)
        assertEquals(
            "magnet:?xt=urn:btih:CA9318132FAB856308E65D708D4ECE9ECF9C5768" +
                "&tr=http%3A%2F%2Fbt3.t-ru.org%2Fann%3Fmagnet",
            details.magnet
        )
        assertEquals(
            "https://i2.imageban.ru/out/2023/10/27/6069df5e93dfd59094c4e6a36591e800.png",
            details.posterUrl
        )
        assertEquals("США", details.country)
        assertEquals(listOf("боевик", "триллер", "приключения"), details.genres)
        assertEquals(167, details.durationMinutes)
        assertEquals("Кристофер Маккуорри / Christopher McQuarrie", details.director)
        assertTrue(details.cast.orEmpty().startsWith("Том Круз"))
        assertTrue(details.description.orEmpty().contains("Итан Хант"))
        assertEquals("WEB-DLRip-AVC", details.qualityLabel)
        assertEquals("viewtopic.php?t=6420808", client.pageRequests.last())
    }

    @Test
    fun buildsDetailsUrlFromItemIdWithoutPriorListing() = runBlocking {
        val client = FakeClient { url ->
            when {
                url.startsWith("viewtopic.php") -> rutrackerFixture("viewtopic-movie.html")
                else -> error("Unexpected URL: $url")
            }
        }
        val repository = RutrackerCatalogRepository(client)
        val item = CatalogItem(
            id = "rutracker-6420808",
            type = ContentType.MOVIE,
            title = "",
            year = null,
            quality = Quality.UNKNOWN,
            sizeBytes = 0,
            seeds = 0,
            magnet = ""
        )

        val details = repository.details(item)

        assertEquals("Миссия невыполнима: Смертельная расплата. Часть первая", details.title)
        assertEquals(2023, details.year)
        assertEquals(listOf("viewtopic.php?t=6420808"), client.pageRequests)

        val alien = item.copy(id = "rutor-123")
        assertEquals(alien, repository.details(alien))
        assertEquals(1, client.pageRequests.size)
    }

    @Test
    fun resolvesMagnetFromTopicMagnetLink() = runBlocking {
        val client = FakeClient(
            mapOf("viewforum.php?f=1950" to rutrackerFixture("viewforum-movies-hd.html")),
            fallback = { url ->
                when {
                    url.startsWith("viewtopic.php") -> rutrackerFixture("viewtopic-movie.html")
                    else -> error("Unexpected URL: $url")
                }
            }
        )
        val repository = RutrackerCatalogRepository(client)
        val item = repository.items(ContentType.MOVIE, CatalogFilter.New).first()

        val magnet = repository.resolveMagnet(item)

        assertEquals(
            "magnet:?xt=urn:btih:CA9318132FAB856308E65D708D4ECE9ECF9C5768" +
                "&tr=http%3A%2F%2Fbt3.t-ru.org%2Fann%3Fmagnet",
            magnet
        )
        assertTrue(client.byteRequests.isEmpty())
    }

    @Test
    fun fallsBackToTorrentFileWhenTopicHasNoMagnet() = runBlocking {
        val topicWithoutMagnet = """
            <html><body>
            <h1 class="maintitle"><a href="viewtopic.php?t=6420808">Раздача без magnet-ссылки</a></h1>
            <div class="post_body">Описание без ссылки.</div>
            </body></html>
        """.trimIndent()
        val client = FakeClient(
            mapOf("viewforum.php?f=1950" to rutrackerFixture("viewforum-movies-hd.html")),
            fallback = { url ->
                when {
                    url.startsWith("viewtopic.php") -> topicWithoutMagnet
                    else -> error("Unexpected URL: $url")
                }
            }
        )
        val repository = RutrackerCatalogRepository(client)
        val item = repository.items(ContentType.MOVIE, CatalogFilter.New).first()

        val magnet = repository.resolveMagnet(item)

        assertEquals(TEST_MAGNET, magnet)
        assertEquals(listOf("dl.php?t=6420808"), client.byteRequests)
    }

    @Test
    fun refreshesCachedPageAfterThirtyMinutes() = runBlocking {
        var now = 1_000L
        val client = FakeClient(mapOf("viewforum.php?f=1950" to rutrackerFixture("viewforum-movies-hd.html")))
        val repository = RutrackerCatalogRepository(client, clock = { now })

        repository.years(ContentType.MOVIE)
        now += RutrackerCatalogRepository.DEFAULT_CACHE_TTL_MILLIS - 1
        repository.years(ContentType.MOVIE)
        assertEquals(1, client.pageRequests.size)

        now += 1
        repository.years(ContentType.MOVIE)
        assertEquals(2, client.pageRequests.size)
    }

    @Test
    fun rejectsNonPositivePageWithoutFetching() = runBlocking {
        val client = FakeClient(emptyMap())
        val repository = RutrackerCatalogRepository(client)

        assertFailsWith<IllegalArgumentException> {
            repository.itemsPage(ContentType.MOVIE, CatalogFilter.New, 0)
        }
        assertTrue(client.pageRequests.isEmpty())
    }

    @Test
    fun returnsNullMagnetForUnknownItemId() = runBlocking {
        val repository = RutrackerCatalogRepository(FakeClient(emptyMap()))
        val item = CatalogItem(
            id = "other-1",
            type = ContentType.MOVIE,
            title = "x",
            year = null,
            quality = Quality.UNKNOWN,
            sizeBytes = 0,
            seeds = 0,
            magnet = ""
        )

        assertNull(repository.resolveMagnet(item))
    }

    private class FakeClient(
        private val pages: Map<String, String>,
        private val fallback: ((String) -> String)? = null
    ) : RutrackerClient {
        constructor(fallback: (String) -> String) : this(emptyMap(), fallback)

        val pageRequests = mutableListOf<String>()
        val byteRequests = mutableListOf<String>()

        override suspend fun fetchPage(url: String): String {
            pageRequests += url
            return pages[url] ?: fallback?.invoke(url) ?: error("Unexpected URL: $url")
        }

        override suspend fun fetchBytes(url: String): ByteArray {
            byteRequests += url
            return TEST_TORRENT
        }
    }

    companion object {
        private val TEST_TORRENT = "d4:infod6:lengthi1e4:name4:testee".toByteArray()
        private const val TEST_MAGNET =
            "magnet:?xt=urn:btih:26bbf26111e1f1f37def07e192b2597bdcc49f68"
    }
}
