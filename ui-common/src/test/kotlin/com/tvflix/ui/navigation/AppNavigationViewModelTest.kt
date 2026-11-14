package com.tvflix.ui.navigation

import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.ContentType
import com.tvflix.shared.model.Quality
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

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
    fun `navigation returns through details and home`() {
        val viewModel = AppNavigationViewModel()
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
    fun `search result details return to search and then home`() {
        val viewModel = AppNavigationViewModel()
        viewModel.openSearch()
        assertEquals(AppScreen.Search, viewModel.screen.value)

        viewModel.openDetails(item)
        assertEquals(AppScreen.Details(item), viewModel.screen.value)
        assertTrue(viewModel.back())
        assertEquals(AppScreen.Search, viewModel.screen.value)
        assertTrue(viewModel.back())
        assertEquals(AppScreen.Home, viewModel.screen.value)
    }
}
