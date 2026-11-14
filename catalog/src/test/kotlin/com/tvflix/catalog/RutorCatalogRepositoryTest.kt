package com.tvflix.catalog

import com.tvflix.shared.model.CatalogFilter
import com.tvflix.shared.model.ContentType
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RutorCatalogRepositoryTest {
    @Test
    fun loadsEveryNewReleaseByKindWithoutResolvingTorrents() = runBlocking {
        val client = FakeClient(mapOf(RutorCatalogRepository.TOP_PATH to fixture("top-new.html")))
        val repository = RutorCatalogRepository(client)

        val movies = repository.items(ContentType.MOVIE, CatalogFilter.New)
        val series = repository.items(ContentType.SERIES, CatalogFilter.New)

        assertEquals(23, movies.size)
        assertEquals(23, movies.map { it.id }.distinct().size)
        assertEquals("Любовь моя / El ser querido", movies.first().title)
        assertTrue(movies.all { it.seeds == 0 })
        assertEquals(listOf("Матрёшки"), series.map { it.title })
        assertEquals(24, movies.size + series.size)
        assertEquals(listOf(RutorCatalogRepository.TOP_PATH), client.pageRequests)
        assertTrue(client.byteRequests.isEmpty())
        assertTrue(movies.all { it.magnet.isEmpty() })
    }

    @Test
    fun filtersRealMovieCategoryByYearAndKind() = runBlocking {
        val client = FakeClient(mapOf(RutorCatalogRepository.MOVIES_PATH to fixture("movies-year.html")))
        val repository = RutorCatalogRepository(client)

        val items = repository.items(ContentType.MOVIE, CatalogFilter.Year(2023))

        assertEquals(
            listOf("Нападение на Рио Браво / Gunfight at Rio Bravo", "Кокаиновый медведь / Cocaine Bear"),
            items.map { it.title }
        )
        assertTrue(items.all { it.type == ContentType.MOVIE && it.year == 2023 })
        assertEquals(listOf(RutorCatalogRepository.MOVIES_PATH), client.pageRequests)
        assertTrue(client.byteRequests.isEmpty())
    }

    @Test
    fun returnsDistinctYearsWithoutLoadingTorrents() = runBlocking {
        val client = FakeClient(
            mapOf(
                RutorCatalogRepository.MOVIES_PATH to fixture("movies-year.html"),
                RutorCatalogRepository.SERIES_PATH to fixture("series-year.html")
            )
        )
        val repository = RutorCatalogRepository(client)

        assertEquals(
            listOf(2026, 2025, 2024, 2023, 2018, 2015, 1997, 1995, 1993, 1990, 1971, 1959),
            repository.years(ContentType.MOVIE)
        )
        assertEquals(listOf(2026, 2025, 2024), repository.years(ContentType.SERIES))
        assertTrue(client.byteRequests.isEmpty())
        assertEquals(2, client.pageRequests.size)
    }

    @Test
    fun searchesRealResultsWithoutResolvingTorrents() = runBlocking {
        val client = FakeClient { url ->
            when {
                url.startsWith(RutorCatalogRepository.SEARCH_PATH) -> fixture("series-year.html")
                url.endsWith(".html") -> fixture("details.html")
                else -> error("Unexpected URL: $url")
            }
        }
        val repository = RutorCatalogRepository(client)

        val items = repository.search("The Rings of Power")

        assertEquals(
            listOf("Властелин колец: Кольца власти / The Lord of the Rings: The Rings of Power"),
            items.map { it.title }
        )
        assertEquals(ContentType.SERIES, items.single().type)
        assertTrue(items.single().magnet.isEmpty())
        assertTrue(client.pageRequests.single().endsWith("The%20Rings%20of%20Power"))
        assertTrue(client.byteRequests.isEmpty())
    }

    @Test
    fun resolvesMagnetUsingOriginalDetailsUrl() = runBlocking {
        val client = FakeClient(mapOf(RutorCatalogRepository.TOP_PATH to fixture("top-new.html")))
        val repository = RutorCatalogRepository(client)
        val item = repository.items(ContentType.SERIES, CatalogFilter.New).single()

        val magnet = repository.resolveMagnet(item)

        assertEquals(TEST_MAGNET, magnet)
        assertEquals(
            "/filmi/96477-matreshki-2026-rutor-1114249.html",
            client.pageRequests.last()
        )
        assertEquals(listOf("/index.php?do=download&id=90834"), client.byteRequests)
    }

    @Test
    fun ignoresBlankSearchWithoutFetching() = runBlocking {
        val client = FakeClient(emptyMap())
        val repository = RutorCatalogRepository(client)

        assertTrue(repository.search("  ").isEmpty())
        assertTrue(client.pageRequests.isEmpty())
        assertTrue(client.byteRequests.isEmpty())
    }

    @Test
    fun refreshesCachedPageAfterThirtyMinutes() = runBlocking {
        var now = 1_000L
        val client = FakeClient(mapOf(RutorCatalogRepository.MOVIES_PATH to fixture("movies-year.html")))
        val repository = RutorCatalogRepository(client, clock = { now })

        repository.years(ContentType.MOVIE)
        now += RutorCatalogRepository.DEFAULT_CACHE_TTL_MILLIS - 1
        repository.years(ContentType.MOVIE)
        assertEquals(1, client.pageRequests.size)

        now += 1
        repository.years(ContentType.MOVIE)
        assertEquals(2, client.pageRequests.size)
    }

    private class FakeClient(
        private val pages: Map<String, String>,
        private val fallback: ((String) -> String)? = null
    ) : RutorClient {
        constructor(fallback: (String) -> String) : this(emptyMap(), fallback)

        val pageRequests = mutableListOf<String>()
        val byteRequests = mutableListOf<String>()

        override suspend fun fetchPage(url: String): String {
            pageRequests += url
            return pages[url] ?: fallback?.invoke(url)
                ?: if (url.endsWith(".html")) fixture("details.html") else error("Unexpected URL: $url")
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
