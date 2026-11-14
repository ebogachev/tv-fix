package com.tvflix.ui.settings

import com.tvflix.shared.cache.CachePolicy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SettingsViewModelTest {
    private val twoGb = 2L * 1024 * 1024 * 1024

    @Test
    fun `auto cache is enabled by default and resolved through policy`() {
        val viewModel = SettingsViewModel(freeDiskBytes = 8L * 1024 * 1024 * 1024)

        assertTrue(viewModel.state.value.settings.auto)
        assertEquals(CachePolicy.MIN_BYTES * 4, viewModel.resolvedCacheBytes(twoGb))
    }

    @Test
    fun `manual cache is clamped and slider value is applied when auto is off`() {
        val viewModel = SettingsViewModel()
        viewModel.setAutoCache(false)
        viewModel.setManualCacheMb(128)

        assertFalse(viewModel.state.value.settings.auto)
        assertEquals(128L * 1024 * 1024, viewModel.resolvedCacheBytes(twoGb))

        viewModel.setManualCacheMb(1000)
        assertEquals(512, viewModel.state.value.settings.manualMb)
        viewModel.setManualCacheMb(1)
        assertEquals(16, viewModel.state.value.settings.manualMb)
    }

    @Test
    fun `low free disk reduces resolved cache to minimum`() {
        val viewModel = SettingsViewModel(freeDiskBytes = 0)

        assertEquals(CachePolicy.MIN_BYTES, viewModel.resolvedCacheBytes(twoGb))
    }
}
