package com.tvflix.ui.settings

import com.tvflix.shared.cache.CachePolicy
import com.tvflix.shared.model.CatalogSource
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
class SettingsViewModelTest {
    private val twoGb = 2L * 1024 * 1024 * 1024

    @Test
    fun `auto cache is enabled by default and resolved through policy`() {
        val viewModel = SettingsViewModel(freeDiskBytes = 8L * 1024 * 1024 * 1024, scope = plainScope())

        assertTrue(viewModel.state.value.settings.auto)
        assertEquals(CachePolicy.MIN_BYTES * 4, viewModel.resolvedCacheBytes(twoGb))
    }

    @Test
    fun `manual cache is clamped and slider value is applied when auto is off`() {
        val viewModel = SettingsViewModel(scope = plainScope())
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
        val viewModel = SettingsViewModel(freeDiskBytes = 0, scope = plainScope())

        assertEquals(CachePolicy.MIN_BYTES, viewModel.resolvedCacheBytes(twoGb))
    }

    @Test
    fun `torrent games is the default source and access check stays disabled`() {
        val viewModel = SettingsViewModel(scope = plainScope())

        assertEquals(CatalogSource.TORRENTGAMES, viewModel.state.value.sourceSettings.source)
        assertFalse(viewModel.state.value.canCheckAccess)
        assertEquals(AccessCheckState.Idle, viewModel.state.value.accessCheck)
    }

    @Test
    fun `switching source to rutracker requires both cookies before check`() {
        val viewModel = SettingsViewModel(scope = plainScope())

        viewModel.selectSource(CatalogSource.RUTRACKER)
        assertEquals(CatalogSource.RUTRACKER, viewModel.state.value.sourceSettings.source)
        assertFalse(viewModel.state.value.canCheckAccess)

        viewModel.setBbData("bb-data-value")
        assertFalse(viewModel.state.value.canCheckAccess)

        viewModel.setCfClearance("cf-clearance-value")
        assertTrue(viewModel.state.value.canCheckAccess)

        viewModel.setBbData("   ")
        assertFalse(viewModel.state.value.canCheckAccess)
    }

    @Test
    fun `check access is ignored while cookies are missing`() = runTest {
        var calls = 0
        val viewModel = SettingsViewModel(
            accessChecker = { calls++; true },
            scope = testScope()
        )
        viewModel.selectSource(CatalogSource.RUTRACKER)

        viewModel.checkAccess()
        advanceUntilIdle()

        assertEquals(0, calls)
        assertEquals(AccessCheckState.Idle, viewModel.state.value.accessCheck)
    }

    @Test
    fun `check access reports success and editing cookies resets it`() = runTest {
        val viewModel = SettingsViewModel(
            accessChecker = { true },
            scope = testScope()
        )
        viewModel.selectSource(CatalogSource.RUTRACKER)
        viewModel.setBbData("bb-data-value")
        viewModel.setCfClearance("cf-clearance-value")

        viewModel.checkAccess()
        advanceUntilIdle()

        assertEquals(AccessCheckState.Success, viewModel.state.value.accessCheck)

        viewModel.setBbData("new-value")
        assertEquals(AccessCheckState.Idle, viewModel.state.value.accessCheck)
    }

    @Test
    fun `check access reports failure when tracker rejects cookies`() = runTest {
        val viewModel = SettingsViewModel(
            accessChecker = { false },
            scope = testScope()
        )
        viewModel.selectSource(CatalogSource.RUTRACKER)
        viewModel.setBbData("bb-data-value")
        viewModel.setCfClearance("cf-clearance-value")

        viewModel.checkAccess()
        advanceUntilIdle()

        assertEquals(AccessCheckState.Failure, viewModel.state.value.accessCheck)
    }

    @Test
    fun `user agent is prefilled with desktop chrome`() {
        val viewModel = SettingsViewModel(scope = plainScope())

        val userAgent = viewModel.state.value.sourceSettings.userAgent
        assertTrue(userAgent.startsWith("Mozilla/5.0"))
        assertTrue(userAgent.contains("Chrome/"))
    }

    private fun plainScope() = CoroutineScope(SupervisorJob() + StandardTestDispatcher())

    private fun kotlinx.coroutines.test.TestScope.testScope() =
        CoroutineScope(SupervisorJob() + StandardTestDispatcher(testScheduler))
}
