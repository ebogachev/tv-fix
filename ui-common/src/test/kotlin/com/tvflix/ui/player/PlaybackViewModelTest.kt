package com.tvflix.ui.player

import com.tvflix.shared.mock.MockEngineRepository
import com.tvflix.shared.model.CacheSettings
import com.tvflix.shared.model.CatalogItem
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
import kotlin.test.assertIs

@OptIn(ExperimentalCoroutinesApi::class)
class PlaybackViewModelTest {
    @Test
    fun `mock playback waits for preload and opens player`() = runTest {
        val player = MockPlayer()
        val viewModel = PlaybackViewModel(
            engine = MockEngineRepository(),
            player = player,
            scope = CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
        )
        val item = CatalogItem(
            id = "movie-1",
            type = ContentType.MOVIE,
            title = "Фильм",
            year = 2026,
            quality = Quality.FHD_1080,
            sizeBytes = 2L * 1024 * 1024 * 1024,
            seeds = 100,
            magnet = "magnet:?xt=urn:btih:test"
        )

        viewModel.watch(item, CacheSettings(), 8L * 1024 * 1024 * 1024)
        advanceUntilIdle()

        val state = assertIs<PlaybackUiState.Playing>(viewModel.state.value)
        assertEquals(item.title, state.title)
        assertEquals(1, player.requests.size)
        assertEquals(state.streamUrl, player.requests.single().streamUrl)
    }
}
