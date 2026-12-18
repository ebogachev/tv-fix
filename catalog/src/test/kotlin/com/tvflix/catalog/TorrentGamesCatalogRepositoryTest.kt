package com.tvflix.catalog

import com.tvflix.shared.model.CatalogFilter
import com.tvflix.shared.model.ContentType
import com.tvflix.shared.model.Quality
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TorrentGamesCatalogRepositoryTest {
    @Test
    fun loadsNewMoviesAndSeriesWithoutResolvingTorrents() = runBlocking {
        val client = FakeClient(mapOf(NEW_PATH to fixture("torrent-games/movies.html")))
        val repository = TorrentGamesCatalogRepository(client)

        val movies = repository.items(ContentType.MOVIE, CatalogFilter.New)
        val series = repository.items(ContentType.SERIES, CatalogFilter.New)

        assertEquals(24, movies.size + series.size)
        assertTrue(movies.any { it.id == "torrentgames-119225" })
        assertEquals("torrentgames-110837", series.first().id)
        assertTrue(movies.all { it.seeds == 0 && it.magnet.isEmpty() })
        assertEquals(listOf(NEW_PATH), client.pageRequests)
        assertTrue(client.byteRequests.isEmpty())
    }

    @Test
    fun loadsGenreAndSecondPagePaths() = runBlocking {
        val client = FakeClient(
            mapOf(
                "/load/movieee/film-drama/" to fixture("torrent-games/movies.html"),
                "/load/movieee/page/2/" to fixture("torrent-games/movies.html")
            )
        )
        val repository = TorrentGamesCatalogRepository(client)

        val genre = repository.items(ContentType.MOVIE, CatalogFilter.Genre("movieee/film-drama"))
        val second = repository.itemsPage(ContentType.MOVIE, CatalogFilter.Year(2026), 2)

        assertTrue(genre.isNotEmpty())
        assertEquals(2, second.page)
        assertTrue(second.items.all { it.year == 2026 })
        assertTrue(second.hasNext)
        assertEquals(
            listOf("/load/movieee/film-drama/", "/load/movieee/page/2/"),
            client.pageRequests
        )
    }

    @Test
    fun loadsForumCategoriesAndTop100() = runBlocking {
        val client = FakeClient(
            mapOf(
                "/load/serialy/" to fixture("torrent-games/movies.html"),
                TOP_100_PATH to fixture("torrent-games/top-100.html")
            )
        )
        val repository = TorrentGamesCatalogRepository(client)

        val series = repository.items(ContentType.SERIES, CatalogFilter.Forum(3, "Сериалы"))
        val top = repository.itemsPage(
            ContentType.MOVIE,
            CatalogFilter.Forum(TorrentGamesCategories.TOP_100_FORUM_ID, "Топ 100"),
            1
        )

        assertEquals(24, series.size)
        assertTrue(top.items.isNotEmpty())
        assertTrue(top.items.all { it.type == ContentType.MOVIE })
        assertFalse(top.hasNext)
        assertEquals(listOf("/load/serialy/", TOP_100_PATH), client.pageRequests)
    }

    @Test
    fun animeCategoryIncludesBothMoviesAndSeries() = runBlocking {
        val client = FakeClient(mapOf(ANIME_PATH to fixture("torrent-games/movies.html")))
        val repository = TorrentGamesCatalogRepository(client)

        val anime = repository.items(ContentType.MOVIE, CatalogFilter.Forum(5, "Аниме"))

        assertEquals(24, anime.size)
        assertTrue(anime.all { it.type == ContentType.SERIES })
    }

    @Test
    fun loadsOnlyUhdReleasesFor4kCategories() = runBlocking {
        val client = FakeClient(
            mapOf(
                MOVIES_PATH to fixture("torrent-games/movies.html"),
                SERIES_PATH to fixture("torrent-games/movies.html")
            )
        )
        val repository = TorrentGamesCatalogRepository(client)

        val movies = repository.items(
            ContentType.MOVIE,
            CatalogFilter.Forum(TorrentGamesCategories.MOVIES_4K_FORUM_ID, "Фильмы в 4K")
        )
        val series = repository.items(
            ContentType.SERIES,
            CatalogFilter.Forum(TorrentGamesCategories.SERIES_4K_FORUM_ID, "Сериалы в 4K")
        )

        assertTrue(movies.isNotEmpty())
        assertTrue(series.isNotEmpty())
        assertTrue(movies.all { it.quality == Quality.UHD_2160 && it.type == ContentType.MOVIE })
        assertTrue(series.all { it.quality == Quality.UHD_2160 && it.type == ContentType.SERIES })
    }

    @Test
    fun newSeriesScansPastMovieOnlyPage() = runBlocking {
        val emptyFirstPage = "<link rel=\"next\" href=\"/load/novinki_filmyy/page/2/\">"
        val client = FakeClient(
            mapOf(
                NEW_PATH to emptyFirstPage,
                "${NEW_PATH}page/2/" to fixture("torrent-games/movies.html")
            )
        )
        val repository = TorrentGamesCatalogRepository(client)

        val result = repository.itemsPage(ContentType.SERIES, CatalogFilter.New, 1)

        assertEquals(2, result.page)
        assertTrue(result.items.isNotEmpty())
        assertTrue(result.items.all { it.type == ContentType.SERIES })
    }

    @Test
    fun scansNextPagesUntilFilteredSeriesAreFound() = runBlocking {
        val emptyFirstPage = "<link rel=\"next\" href=\"/load/serialy/page/2/\">"
        val client = FakeClient(
            mapOf(
                SERIES_PATH to emptyFirstPage,
                "${SERIES_PATH}page/2/" to fixture("torrent-games/movies.html")
            )
        )
        val repository = TorrentGamesCatalogRepository(client)

        val result = repository.itemsPage(
            ContentType.SERIES,
            CatalogFilter.Forum(TorrentGamesCategories.SERIES_4K_FORUM_ID, "Сериалы в 4K"),
            1
        )

        assertEquals(2, result.page)
        assertTrue(result.items.isNotEmpty())
        assertTrue(result.items.all { it.quality == Quality.UHD_2160 })
        assertEquals(listOf(SERIES_PATH, "${SERIES_PATH}page/2/"), client.pageRequests)
    }

    @Test
    fun returnsGroupedMovieCategories() {
        val repository = TorrentGamesCatalogRepository(FakeClient(emptyMap()))

        val categories = repository.categories(ContentType.MOVIE)

        assertEquals("Фильмы в 4K", categories.first().title)
        assertEquals("Аниме", categories[1].title)
        assertEquals("Драма, комедия и семья", categories[2].title)
        assertEquals(8, categories[2].children.size)
        assertEquals("Мультфильмы", categories[7].title)
        assertEquals(TorrentGamesCategories.TOP_100_FORUM_ID, categories.last().forumId)
        assertEquals("Топ 100", categories.last().title)
        assertEquals(
            listOf("Сериалы в 4K", "Сериалы", "Аниме"),
            repository.categories(ContentType.SERIES).map { it.title }
        )
    }

    @Test
    fun returnsDistinctYearsFromListings() = runBlocking {
        val client = FakeClient(
            mapOf(
                MOVIES_PATH to fixture("torrent-games/movies.html"),
                SERIES_PATH to fixture("torrent-games/movies.html")
            )
        )
        val repository = TorrentGamesCatalogRepository(client)

        assertEquals(listOf(2026), repository.years(ContentType.MOVIE))
        assertEquals(listOf(2026, 2025, 2024), repository.years(ContentType.SERIES))
        assertEquals(listOf(MOVIES_PATH, SERIES_PATH), client.pageRequests)
    }

    @Test
    fun searchesUsingDlePostRequest() = runBlocking {
        val client = FakeClient(emptyMap())
        val repository = TorrentGamesCatalogRepository(client)

        val all = repository.search("Бегемот")
        val movies = repository.search("Бегемот", ContentType.MOVIE)

        assertEquals(3, all.size)
        assertEquals(2, movies.size)
        assertEquals(listOf("Бегемот"), client.searchRequests)
        assertTrue(client.pageRequests.isEmpty())
        assertTrue(client.byteRequests.isEmpty())
    }

    @Test
    fun enrichesDetailsAndResolvesMagnetFromTorrent() = runBlocking {
        val client = FakeClient(
            mapOf(
                "/load/movieee/119225-begemot-behemoth-2026-ts-1080p.html" to
                    fixture("torrent-games/details.html")
            )
        )
        val repository = TorrentGamesCatalogRepository(client)
        val item = repository.search("Бегемот", ContentType.MOVIE)
            .single { it.id == "torrentgames-119225" }

        val details = repository.details(item)
        val magnet = repository.resolveMagnet(details)
        val cachedMagnet = repository.resolveMagnet(details)

        assertEquals(4_799_625_953, details.sizeBytes)
        assertEquals(listOf("Драма", "музыка"), details.genres)
        assertEquals("США", details.country)
        assertEquals(123, details.durationMinutes)
        assertEquals("любительское, дублированное", details.dubbing)
        assertEquals("Тони Гилрой", details.director)
        assertTrue(details.cast.orEmpty().startsWith("Педро Паскаль, Оливия Уайлд"))
        assertTrue(details.description.orEmpty().startsWith("Талантливый виолончелист"))
        assertEquals(TEST_MAGNET, magnet)
        assertEquals(TEST_MAGNET, cachedMagnet)
        assertEquals(
            listOf("/load/movieee/119225-begemot-behemoth-2026-ts-1080p.html"),
            client.pageRequests
        )
        assertEquals(listOf("/index.php?do=download&id=129707"), client.byteRequests)
    }

    @Test
    fun refreshesCachedPageAfterThirtyMinutes() = runBlocking {
        var now = 1_000L
        val client = FakeClient(mapOf(MOVIES_PATH to fixture("torrent-games/movies.html")))
        val repository = TorrentGamesCatalogRepository(client, clock = { now })

        repository.years(ContentType.MOVIE)
        now += TorrentGamesCatalogRepository.DEFAULT_CACHE_TTL_MILLIS - 1
        repository.years(ContentType.MOVIE)
        assertEquals(1, client.pageRequests.size)

        now += 1
        repository.years(ContentType.MOVIE)
        assertEquals(2, client.pageRequests.size)
    }

    @Test
    fun ignoresBlankSearchAndRejectsNonPositivePage() = runBlocking {
        val client = FakeClient(emptyMap())
        val repository = TorrentGamesCatalogRepository(client)

        assertTrue(repository.search("  ").isEmpty())
        assertFailsWith<IllegalArgumentException> {
            repository.itemsPage(ContentType.MOVIE, CatalogFilter.New, 0)
        }
        assertTrue(client.pageRequests.isEmpty())
        assertTrue(client.searchRequests.isEmpty())
        assertTrue(client.byteRequests.isEmpty())
    }

    private class FakeClient(
        private val pages: Map<String, String>
    ) : TorrentGamesClient {
        val pageRequests = mutableListOf<String>()
        val byteRequests = mutableListOf<String>()
        val searchRequests = mutableListOf<String>()

        override suspend fun fetchPage(url: String): String {
            pageRequests += url
            return pages[url] ?: error("Unexpected URL: $url")
        }

        override suspend fun fetchBytes(url: String): ByteArray {
            byteRequests += url
            return TEST_TORRENT
        }

        override suspend fun fetchSearch(query: String): String {
            searchRequests += query
            return fixture("torrent-games/search.html")
        }
    }

    companion object {
        private const val NEW_PATH = TorrentGamesCatalogRepository.NEW_PATH
        private const val MOVIES_PATH = TorrentGamesCatalogRepository.MOVIES_PATH
        private const val SERIES_PATH = TorrentGamesCatalogRepository.SERIES_PATH
        private const val TOP_100_PATH = TorrentGamesCatalogRepository.TOP_100_PATH
        private const val ANIME_PATH = TorrentGamesCatalogRepository.ANIME_PATH
        private val TEST_TORRENT = "d4:infod6:lengthi1e4:name4:testee".toByteArray()
        private const val TEST_MAGNET =
            "magnet:?xt=urn:btih:26bbf26111e1f1f37def07e192b2597bdcc49f68"
    }
}
