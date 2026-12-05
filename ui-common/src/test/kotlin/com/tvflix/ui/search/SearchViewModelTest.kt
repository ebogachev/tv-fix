package com.tvflix.ui.search

import com.tvflix.shared.catalog.CatalogRepository
import com.tvflix.shared.model.CatalogFilter
import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.CatalogPage
import com.tvflix.shared.model.ContentType
import com.tvflix.shared.model.Quality
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {
    @Test
    fun `blank query does not call repository`() = runTest {
        val repository = RecordingSearchRepository()
        val viewModel = SearchViewModel(
            repository = repository,
            scope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        )

        viewModel.updateQuery("   ")
        viewModel.search()
        advanceUntilIdle()

        assertTrue(repository.queries.isEmpty())
        assertTrue(viewModel.state.value.results.isEmpty())
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun `explicit search returns enriched results`() = runTest {
        val repository = RecordingSearchRepository()
        val viewModel = SearchViewModel(
            repository = repository,
            scope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        )

        viewModel.updateQuery("Дюна")
        viewModel.search()
        advanceUntilIdle()

        assertEquals(listOf("Дюна"), repository.queries)
        assertEquals(listOf("Дюна"), repository.enrichedTitles)
        assertEquals(1, viewModel.state.value.results.size)
        assertEquals(101, viewModel.state.value.results.single().seeds)
        assertNull(viewModel.state.value.error)
    }

    @Test
    fun `content type is sent to repository and year filters locally`() = runTest {
        val repository = FilterableSearchRepository()
        val viewModel = SearchViewModel(
            repository = repository,
            scope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        )

        viewModel.updateQuery("Фильм")
        viewModel.search()
        advanceUntilIdle()

        assertEquals(listOf<ContentType?>(null), repository.types)
        assertEquals(listOf(2026, 2025), viewModel.state.value.years)

        viewModel.selectYear(2025)
        assertEquals(listOf("series-search"), viewModel.state.value.results.map { it.id })

        viewModel.selectContentType(ContentType.MOVIE)
        advanceUntilIdle()
        assertEquals(listOf(null, ContentType.MOVIE), repository.types)
        assertNull(viewModel.state.value.year)
        assertEquals(listOf("movie-search"), viewModel.state.value.results.map { it.id })
    }

    private class FilterableSearchRepository : CatalogRepository {
        val types = mutableListOf<ContentType?>()

        override suspend fun itemsPage(type: ContentType, filter: CatalogFilter, page: Int): CatalogPage =
            CatalogPage(emptyList(), page, hasNext = false)

        override suspend fun years(type: ContentType): List<Int> = emptyList()

        override suspend fun search(query: String, type: ContentType?): List<CatalogItem> {
            types += type
            return listOf(
                item("movie-search", ContentType.MOVIE, 2026),
                item("series-search", ContentType.SERIES, 2025)
            ).filter { type == null || it.type == type }
        }

        private fun item(id: String, type: ContentType, year: Int) = CatalogItem(
            id = id,
            type = type,
            title = id,
            year = year,
            quality = Quality.FHD_1080,
            sizeBytes = 1024,
            seeds = 100,
            magnet = "magnet:$id"
        )
    }

    private class RecordingSearchRepository : CatalogRepository {
        val queries = mutableListOf<String>()
        val enrichedTitles = mutableListOf<String>()

        override suspend fun itemsPage(type: ContentType, filter: CatalogFilter, page: Int): CatalogPage =
            CatalogPage(emptyList(), page, hasNext = false)

        override suspend fun years(type: ContentType): List<Int> = emptyList()

        override suspend fun search(query: String, type: ContentType?): List<CatalogItem> {
            queries += query
            return listOf(
                CatalogItem(
                    id = "movie-search",
                    type = ContentType.MOVIE,
                    title = query,
                    year = 2026,
                    quality = Quality.FHD_1080,
                    sizeBytes = 1024,
                    seeds = 100,
                    magnet = "magnet:search"
                )
            )
        }

        override suspend fun enrichPeers(items: List<CatalogItem>): List<CatalogItem> {
            enrichedTitles += items.map { it.title }
            return items.map { it.copy(seeds = it.seeds + 1) }
        }
    }
}
