package com.tvflix.ui.catalog

import com.tvflix.shared.model.CatalogFilter
import com.tvflix.shared.model.ContentType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class CatalogViewModelTest {
    @Test
    fun `new movies are selected by default and years are descending`() = runTest {
        val viewModel = CatalogViewModel(scope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler)))
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(ContentType.MOVIE, state.contentType)
        assertEquals(CatalogFilter.New, state.filter)
        assertEquals(20, state.items.size)
        assertEquals(state.years.sortedDescending(), state.years)
    }

    @Test
    fun `changing content type resets filter and reloads items`() = runTest {
        val viewModel = CatalogViewModel(scope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler)))
        advanceUntilIdle()
        viewModel.selectFilter(CatalogFilter.Year(2025))
        advanceUntilIdle()

        viewModel.selectContentType(ContentType.SERIES)
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(ContentType.SERIES, state.contentType)
        assertEquals(CatalogFilter.New, state.filter)
        assertEquals(15, state.items.size)
        assertTrue(state.items.all { it.type == ContentType.SERIES })
    }

    @Test
    fun `year filter keeps only selected year`() = runTest {
        val viewModel = CatalogViewModel(scope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler)))
        advanceUntilIdle()

        viewModel.selectFilter(CatalogFilter.Year(2024))
        advanceUntilIdle()

        assertEquals(4, viewModel.state.value.items.size)
        assertTrue(viewModel.state.value.items.all { it.year == 2024 })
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
}
