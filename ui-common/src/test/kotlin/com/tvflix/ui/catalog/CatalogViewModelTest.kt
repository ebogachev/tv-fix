package com.tvflix.ui.catalog

import com.tvflix.shared.catalog.CatalogRepository
import com.tvflix.shared.model.CatalogFilter
import com.tvflix.shared.model.CatalogGenre
import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.CatalogPage
import com.tvflix.shared.model.CatalogSource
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
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class CatalogViewModelTest {
    @Test
    fun `new movies are selected by default and years are descending`() = runTest {
        val viewModel = CatalogViewModel(scope = testScope())
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(ContentType.MOVIE, state.contentType)
        assertEquals(CatalogFilter.New, state.filter)
        assertEquals(10, state.items.size)
        assertEquals(1, state.page)
        assertTrue(state.hasNext)
        assertEquals(state.years.sortedDescending(), state.years)
    }

    @Test
    fun `changing content type resets filter page items and focus`() = runTest {
        val viewModel = CatalogViewModel(scope = testScope())
        advanceUntilIdle()
        viewModel.selectFilter(CatalogFilter.Year(2025))
        advanceUntilIdle()

        viewModel.selectContentType(ContentType.SERIES)
        assertTrue(viewModel.state.value.items.isEmpty())
        assertEquals(0, viewModel.state.value.page)
        assertEquals(0, viewModel.state.value.focusedIndex)
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(ContentType.SERIES, state.contentType)
        assertEquals(CatalogFilter.New, state.filter)
        assertEquals(10, state.items.size)
        assertEquals(1, state.page)
        assertTrue(state.items.all { it.type == ContentType.SERIES })
    }

    @Test
    fun `year filter keeps only selected year`() = runTest {
        val viewModel = CatalogViewModel(scope = testScope())
        advanceUntilIdle()

        viewModel.selectFilter(CatalogFilter.Year(2024))
        advanceUntilIdle()

        assertEquals(4, viewModel.state.value.items.size)
        assertTrue(viewModel.state.value.items.all { it.year == 2024 })
        assertFalse(viewModel.state.value.hasNext)
    }

    @Test
    fun `genre filter uses genre catalog entries`() = runTest {
        val viewModel = CatalogViewModel(scope = testScope())
        advanceUntilIdle()

        viewModel.selectFilter(CatalogFilter.Genre(CatalogGenre.BOEVIKI.slug))
        advanceUntilIdle()

        assertEquals(setOf("movie-1", "movie-10", "movie-19"), viewModel.state.value.items.map { it.id }.toSet())
        assertFalse(viewModel.state.value.hasNext)
    }

    @Test
    fun `next page is enriched once merged without duplicates and stops at end`() = runTest {
        val repository = RecordingCatalogRepository()
        val viewModel = CatalogViewModel(repository = repository, scope = testScope())
        advanceUntilIdle()

        viewModel.loadNextPage()
        viewModel.loadNextPage()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(listOf(1, 2), repository.pageRequests)
        assertEquals(listOf(1, 2), repository.enrichRequests.map { request -> request.first().id.substringAfterLast('-').toInt() / 10 + 1 })
        assertEquals(20, state.items.size)
        assertEquals(state.items.map { it.id }, state.items.map { it.id }.distinct())
        assertEquals(1020, state.items.single { it.id == "movie-20" }.seeds)
        assertEquals(2, state.page)
        assertFalse(state.hasNext)

        viewModel.loadNextPage()
        advanceUntilIdle()
        assertEquals(listOf(1, 2), repository.pageRequests)
    }

    @Test
    fun `switching to rutracker loads category tree and switching back clears it`() = runTest {
        val viewModel = CatalogViewModel(scope = testScope())
        advanceUntilIdle()
        assertEquals(CatalogSource.RUTOR, viewModel.state.value.source)
        assertTrue(viewModel.state.value.categories.isEmpty())

        viewModel.selectSource(CatalogSource.RUTRACKER)
        advanceUntilIdle()

        val rutracker = viewModel.state.value
        assertEquals(CatalogSource.RUTRACKER, rutracker.source)
        assertEquals(CatalogFilter.New, rutracker.filter)
        assertTrue(rutracker.categories.isNotEmpty())
        assertTrue(rutracker.categories.all { it.children.isNotEmpty() })
        assertEquals(setOf("Наше кино", "Зарубежное кино"), rutracker.categories.map { it.title }.take(2).toSet())

        viewModel.selectSource(CatalogSource.RUTOR)
        advanceUntilIdle()
        assertEquals(CatalogSource.RUTOR, viewModel.state.value.source)
        assertTrue(viewModel.state.value.categories.isEmpty())
    }

    @Test
    fun `changing content type in rutracker mode swaps category tree`() = runTest {
        val viewModel = CatalogViewModel(scope = testScope())
        advanceUntilIdle()
        viewModel.selectSource(CatalogSource.RUTRACKER)
        advanceUntilIdle()
        val movieSections = viewModel.state.value.categories.map { it.title }

        viewModel.selectContentType(ContentType.SERIES)
        advanceUntilIdle()

        val seriesSections = viewModel.state.value.categories.map { it.title }
        assertTrue(seriesSections.isNotEmpty())
        assertTrue(movieSections.intersect(seriesSections.toSet()).isEmpty())
        assertEquals("Русские сериалы", seriesSections.first())
    }

    @Test
    fun `selecting forum subsection applies forum filter and loads items`() = runTest {
        val viewModel = CatalogViewModel(scope = testScope())
        advanceUntilIdle()
        viewModel.selectSource(CatalogSource.RUTRACKER)
        advanceUntilIdle()
        val subsection = viewModel.state.value.categories.first().children.first()

        viewModel.selectFilter(CatalogFilter.Forum(subsection.forumId, subsection.title))
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(CatalogFilter.Forum(subsection.forumId, subsection.title), state.filter)
        assertEquals(10, state.items.size)
        assertFalse(state.isLoading)
    }

    @Test
    fun `grid focus stays within item bounds`() {
        assertEquals(4, moveGridFocus(0, GridDirection.DOWN, itemCount = 10))
        assertEquals(5, moveGridFocus(4, GridDirection.RIGHT, itemCount = 10))
        assertEquals(1, moveGridFocus(5, GridDirection.UP, itemCount = 10))
        assertEquals(0, moveGridFocus(1, GridDirection.LEFT, itemCount = 10))
        assertEquals(0, moveGridFocus(0, GridDirection.LEFT, itemCount = 10))
        assertEquals(9, moveGridFocus(9, GridDirection.RIGHT, itemCount = 10))
        assertEquals(9, moveGridFocus(9, GridDirection.DOWN, itemCount = 10))
    }

    private fun kotlinx.coroutines.test.TestScope.testScope() =
        CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))

    private class RecordingCatalogRepository : CatalogRepository {
        val pageRequests = mutableListOf<Int>()
        val enrichRequests = mutableListOf<List<CatalogItem>>()

        override suspend fun itemsPage(type: ContentType, filter: CatalogFilter, page: Int): CatalogPage {
            pageRequests += page
            val ids = when (page) {
                1 -> (1..10).toList()
                2 -> listOf(10) + (11..20).toList()
                else -> emptyList()
            }
            return CatalogPage(ids.map(::item), page, hasNext = page == 1)
        }

        override suspend fun enrichPeers(items: List<CatalogItem>): List<CatalogItem> {
            enrichRequests += items
            return items.map { it.copy(seeds = it.seeds + 1000) }
        }

        override suspend fun years(type: ContentType): List<Int> = listOf(2026)

        override suspend fun search(query: String, type: ContentType?): List<CatalogItem> = emptyList()

        private fun item(id: Int) = CatalogItem(
            id = "movie-$id",
            type = ContentType.MOVIE,
            title = "Фильм $id",
            year = 2026,
            quality = Quality.FHD_1080,
            sizeBytes = 1024,
            seeds = id,
            magnet = "magnet:$id"
        )
    }
}
