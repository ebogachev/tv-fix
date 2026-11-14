package com.tvflix.catalog

import com.tvflix.shared.model.CatalogFilter
import com.tvflix.shared.model.ContentType
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RutorCatalogRepositoryTest {
    @Test
    fun loadsNewItemsByTypeAndReusesCachedTopPage() = runBlocking {
        val client = FakeClient(mapOf(RutorCatalogRepository.TOP_PATH to fixture("top-new.html")))
        val repository = RutorCatalogRepository(client)

        val movies = repository.items(ContentType.MOVIE, CatalogFilter.New)
        val series = repository.items(ContentType.SERIES, CatalogFilter.New)

        assertEquals(listOf("Дюна: Часть вторая / Dune: Part Two", "Побег из Шоушенка / The Shawshank Redemption"), movies.map { it.title })
        assertEquals(listOf("Сопрано / The Sopranos"), series.map { it.title })
        assertEquals(listOf(RutorCatalogRepository.TOP_PATH), client.requests)
    }

    @Test
    fun filtersMovieCategoryByYear() = runBlocking {
        val client = FakeClient(mapOf(RutorCatalogRepository.MOVIES_PATH to fixture("movies-year.html")))
        val repository = RutorCatalogRepository(client)

        val items = repository.items(ContentType.MOVIE, CatalogFilter.Year(2023))

        assertEquals(listOf("Оппенгеймер / Oppenheimer"), items.map { it.title })
        assertEquals(listOf(RutorCatalogRepository.MOVIES_PATH), client.requests)
    }

    @Test
    fun returnsDistinctYearsInDescendingOrder() = runBlocking {
        val client = FakeClient(
            mapOf(
                RutorCatalogRepository.MOVIES_PATH to fixture("movies-year.html"),
                RutorCatalogRepository.SERIES_PATH to fixture("series-year.html")
            )
        )
        val repository = RutorCatalogRepository(client)

        assertEquals(listOf(2024, 2023, 2014, 1988), repository.years(ContentType.MOVIE))
        assertEquals(listOf(2023, 2021, 2016, 2014), repository.years(ContentType.SERIES))
    }

    @Test
    fun searchesByTitleAndUrlEncodesQuery() = runBlocking {
        val client = FakeClient { url ->
            if (url.startsWith(RutorCatalogRepository.SEARCH_PATH)) fixture("series-year.html")
            else error("Unexpected URL: $url")
        }
        val repository = RutorCatalogRepository(client)

        val items = repository.search("Last of us")

        assertEquals(listOf("Последний из нас / The Last of Us"), items.map { it.title })
        assertEquals(ContentType.SERIES, items.single().type)
        assertTrue(client.requests.single().endsWith("Last%20of%20us"))
    }

    @Test
    fun ignoresBlankSearchWithoutFetching() = runBlocking {
        val client = FakeClient(emptyMap())
        val repository = RutorCatalogRepository(client)

        assertTrue(repository.search("  ").isEmpty())
        assertTrue(client.requests.isEmpty())
    }

    @Test
    fun refreshesCachedPageAfterThirtyMinutes() = runBlocking {
        var now = 1_000L
        val client = FakeClient(mapOf(RutorCatalogRepository.MOVIES_PATH to fixture("movies-year.html")))
        val repository = RutorCatalogRepository(client, clock = { now })

        repository.years(ContentType.MOVIE)
        now += RutorCatalogRepository.DEFAULT_CACHE_TTL_MILLIS - 1
        repository.years(ContentType.MOVIE)
        assertEquals(1, client.requests.size)

        now += 1
        repository.years(ContentType.MOVIE)
        assertEquals(2, client.requests.size)
    }

    private class FakeClient(
        private val pages: Map<String, String>,
        private val fallback: ((String) -> String)? = null
    ) : RutorClient {
        constructor(fallback: (String) -> String) : this(emptyMap(), fallback)

        val requests = mutableListOf<String>()

        override suspend fun fetchPage(url: String): String {
            requests += url
            return pages[url] ?: fallback?.invoke(url) ?: error("Unexpected URL: $url")
        }
    }
}
