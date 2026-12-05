package com.tvflix.ui.navigation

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
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AppNavigationViewModelTest {
    private val item = CatalogItem(
        id = "movie-1",
        type = ContentType.MOVIE,
        title = "Фильм",
        year = 2026,
        quality = Quality.FHD_1080,
        sizeBytes = 2L * 1024 * 1024 * 1024,
        seeds = 100,
        magnet = "magnet:?xt=urn:btih:test"
    )

    @Test
    fun `navigation returns through details and home`() = runTest {
        val viewModel = AppNavigationViewModel(scope = testScope())
        assertEquals(AppScreen.Home, viewModel.screen.value)

        viewModel.openDetails(item)
        assertEquals(AppScreen.Details(item), viewModel.screen.value)
        assertSame(item, viewModel.selectedItem)

        viewModel.openSettings()
        assertEquals(AppScreen.Settings, viewModel.screen.value)
        assertSame(item, viewModel.selectedItem)

        assertTrue(viewModel.back())
        assertEquals(AppScreen.Details(item), viewModel.screen.value)
        assertTrue(viewModel.back())
        assertEquals(AppScreen.Home, viewModel.screen.value)
        assertFalse(viewModel.back())
    }

    @Test
    fun `search result details return to search and then home`() = runTest {
        val viewModel = AppNavigationViewModel(scope = testScope())
        viewModel.openSearch()
        assertEquals(AppScreen.Search, viewModel.screen.value)

        viewModel.openDetails(item)
        assertEquals(AppScreen.Details(item), viewModel.screen.value)
        assertTrue(viewModel.back())
        assertEquals(AppScreen.Search, viewModel.screen.value)
        assertTrue(viewModel.back())
        assertEquals(AppScreen.Home, viewModel.screen.value)
    }

    @Test
    fun `opening details loads metadata through repository`() = runTest {
        val repository = DetailsRecordingRepository()
        val viewModel = AppNavigationViewModel(repository = repository, scope = testScope())

        viewModel.openDetails(item)

        val loading = viewModel.detailsState.value
        assertEquals(item, loading?.item)
        assertEquals(true, loading?.isLoadingDetails)

        advanceUntilIdle()

        val loaded = viewModel.detailsState.value
        assertEquals(listOf("movie-1"), repository.detailsRequests)
        assertEquals(false, loaded?.isLoadingDetails)
        assertNull(loaded?.detailsError)
        assertEquals("Полное описание", loaded?.item?.description)
        assertEquals("США", loaded?.item?.country)
    }

    @Test
    fun `details load failure keeps item and reports error`() = runTest {
        val repository = DetailsRecordingRepository(fail = true)
        val viewModel = AppNavigationViewModel(repository = repository, scope = testScope())

        viewModel.openDetails(item)
        advanceUntilIdle()

        val state = viewModel.detailsState.value
        assertEquals(item, state?.item)
        assertEquals(false, state?.isLoadingDetails)
        assertEquals("boom", state?.detailsError)
    }

    @Test
    fun `leaving details clears details state`() = runTest {
        val viewModel = AppNavigationViewModel(scope = testScope())
        viewModel.openDetails(item)
        advanceUntilIdle()
        assertTrue(viewModel.detailsState.value != null)

        viewModel.openSettings()
        assertTrue(viewModel.back())
        assertEquals(AppScreen.Details(item), viewModel.screen.value)
        assertTrue(viewModel.detailsState.value != null)

        assertTrue(viewModel.back())
        assertEquals(AppScreen.Home, viewModel.screen.value)
        assertNull(viewModel.detailsState.value)
    }

    private fun kotlinx.coroutines.test.TestScope.testScope() =
        CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))

    private class DetailsRecordingRepository(private val fail: Boolean = false) : CatalogRepository {
        val detailsRequests = mutableListOf<String>()

        override suspend fun details(item: CatalogItem): CatalogItem {
            detailsRequests += item.id
            if (fail) throw IllegalStateException("boom")
            return item.copy(description = "Полное описание", country = "США")
        }

        override suspend fun itemsPage(type: ContentType, filter: CatalogFilter, page: Int): CatalogPage =
            CatalogPage(emptyList(), page, hasNext = false)

        override suspend fun years(type: ContentType): List<Int> = emptyList()

        override suspend fun search(query: String, type: ContentType?): List<CatalogItem> = emptyList()
    }
}
