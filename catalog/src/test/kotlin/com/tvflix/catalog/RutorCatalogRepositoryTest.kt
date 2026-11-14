package com.tvflix.catalog

import com.tvflix.shared.model.CatalogFilter
import com.tvflix.shared.model.ContentType
import java.io.IOException
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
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
        assertEquals(28, movies.first().seeds)
        assertEquals(0, movies.single { it.id == "rutor-1112214" }.seeds)
        assertEquals(listOf("Матрёшки"), series.map { it.title })
        assertEquals(21, series.single().seeds)
        assertEquals(24, movies.size + series.size)
        assertEquals(2, client.peerRequests.size)
        assertEquals(23, client.peerRequests.first().removePrefix(RutorCatalogRepository.PEER_STATS_PATH).split(',').size)
        assertEquals(RutorCatalogRepository.PEER_STATS_PATH + "96477", client.peerRequests[1])
        assertEquals(RutorCatalogRepository.TOP_PATH, client.pageRequests.first())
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
        assertEquals(RutorCatalogRepository.MOVIES_PATH, client.pageRequests.first())
        assertEquals(1, client.peerRequests.size)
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
    fun searchesDleResultsWithoutResolvingTorrents() = runBlocking {
        val client = FakeClient { url ->
            when {
                url.startsWith(RutorCatalogRepository.SEARCH_PATH) -> fixture("search.html")
                url.endsWith(".html") -> fixture("details.html")
                else -> error("Unexpected URL: $url")
            }
        }
        val repository = RutorCatalogRepository(client)

        val items = repository.search("MobLand")

        assertEquals(listOf("Гангстерленд / MobLand"), items.map { it.title })
        assertEquals(ContentType.SERIES, items.single().type)
        assertEquals("rutor-1108681", items.single().id)
        assertEquals(
            "https://rutor.org.in/uploads/posts/2026-11/nov07-auto1107-1259-1106694-6ab6f7b508915287-poster-331cfb650c7d.webp",
            items.single().posterUrl
        )
        assertTrue(items.single().magnet.isEmpty())
        assertEquals(RutorCatalogRepository.SEARCH_PATH + "MobLand", client.pageRequests.single())
        assertFalse(client.pageRequests.single().contains("titleonly"))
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

    @Test
    fun keepsReleasesAndOriginalSeedsWhenPeerStatsFail() = runBlocking {
        val client = FakeClient(
            mapOf(RutorCatalogRepository.TOP_PATH to fixture("top-new.html")),
            fallback = { url ->
                if (url.startsWith(RutorCatalogRepository.PEER_STATS_PATH)) {
                    throw IOException("Peer stats unavailable")
                }
                error("Unexpected URL: $url")
            }
        )
        val repository = RutorCatalogRepository(client)

        val movies = repository.items(ContentType.MOVIE, CatalogFilter.New)

        assertEquals(23, movies.size)
        assertTrue(movies.all { it.seeds == 0 })
        assertEquals(1, client.peerRequests.size)
    }

    @Test
    fun loadsRequestedSecondPages() = runBlocking {
        val client = FakeClient(
            mapOf(
                "/filmi/page/2/" to fixture("movies-page-2.html"),
                "/filmi/serialy/page/2/" to fixture("series-page-2.html")
            )
        )
        val repository = RutorCatalogRepository(client)

        val movies = repository.itemsPage(ContentType.MOVIE, CatalogFilter.Year(2026), 2)
        val series = repository.itemsPage(ContentType.SERIES, CatalogFilter.Year(2026), 2)

        assertEquals(2, movies.page)
        assertEquals(5, movies.items.size)
        assertTrue(movies.hasNext)
        assertTrue(movies.items.all { it.type == ContentType.MOVIE && it.year == 2026 })
        assertEquals(2, series.page)
        assertTrue(series.hasNext)
        assertTrue(series.items.all { it.type == ContentType.SERIES && it.year == 2026 })
        assertEquals(listOf("/filmi/page/2/", "/filmi/serialy/page/2/"), client.pageRequests.filterNot { it.startsWith(RutorCatalogRepository.PEER_STATS_PATH) })
    }

    @Test
    fun loadsGenreAndLastTopPage() = runBlocking {
        val client = FakeClient(
            mapOf(
                "/filmi/boeviki/page/38/" to fixture("genre-page-38.html"),
                "/filmi/novinki-filmy/page/13/" to fixture("top-page-13.html")
            )
        )
        val repository = RutorCatalogRepository(client)

        val genre = repository.itemsPage(ContentType.MOVIE, CatalogFilter.Genre("boeviki"), 38)
        val top = repository.itemsPage(ContentType.MOVIE, CatalogFilter.New, 13)

        assertEquals(15, genre.items.size)
        assertEquals(38, genre.page)
        assertFalse(genre.hasNext)
        assertTrue(genre.items.all { it.type == ContentType.MOVIE })
        assertEquals(11, top.items.size)
        assertEquals(13, top.page)
        assertFalse(top.hasNext)
        assertEquals(
            listOf("/filmi/boeviki/page/38/", "/filmi/novinki-filmy/page/13/"),
            client.pageRequests.filterNot { it.startsWith(RutorCatalogRepository.PEER_STATS_PATH) }
        )
    }

    @Test
    fun rejectsNonPositivePageWithoutFetching() = runBlocking {
        val client = FakeClient(emptyMap())
        val repository = RutorCatalogRepository(client)

        assertFailsWith<IllegalArgumentException> {
            repository.itemsPage(ContentType.MOVIE, CatalogFilter.New, 0)
        }
        assertTrue(client.pageRequests.isEmpty())
    }

    private class FakeClient(
        private val pages: Map<String, String>,
        private val fallback: ((String) -> String)? = null
    ) : RutorClient {
        constructor(fallback: (String) -> String) : this(emptyMap(), fallback)

        val pageRequests = mutableListOf<String>()
        val byteRequests = mutableListOf<String>()
        val peerRequests: List<String>
            get() = pageRequests.filter { it.startsWith(RutorCatalogRepository.PEER_STATS_PATH) }

        override suspend fun fetchPage(url: String): String {
            pageRequests += url
            return pages[url] ?: fallback?.invoke(url) ?: when {
                url.startsWith(RutorCatalogRepository.PEER_STATS_PATH) -> fixture("peer-stats.json")
                url.endsWith(".html") -> fixture("details.html")
                else -> error("Unexpected URL: $url")
            }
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
