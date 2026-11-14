package com.tvflix.shared.cache

import com.tvflix.shared.model.CacheSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CachePolicyTest {

    private val MB = 1024L * 1024
    private val GB = 1024L * MB

    @Test
    fun autoTiers() {
        assertEquals(32 * MB, CachePolicy.autoCacheSize(0))
        assertEquals(32 * MB, CachePolicy.autoCacheSize(699 * MB))
        assertEquals(48 * MB, CachePolicy.autoCacheSize(1 * GB))
        assertEquals(48 * MB, CachePolicy.autoCacheSize(1400 * MB))
        assertEquals(64 * MB, CachePolicy.autoCacheSize(2 * GB))
        assertEquals(96 * MB, CachePolicy.autoCacheSize(5 * GB))
        assertEquals(128 * MB, CachePolicy.autoCacheSize(8 * GB))
        assertEquals(192 * MB, CachePolicy.autoCacheSize(20 * GB))
        assertEquals(256 * MB, CachePolicy.autoCacheSize(50 * GB))
    }

    @Test
    fun manualOverrideClamped() {
        val low = CachePolicy.resolve(CacheSettings(auto = false, manualMb = 1), 2 * GB, 100 * GB)
        assertEquals(CachePolicy.MIN_BYTES, low)
        val high = CachePolicy.resolve(CacheSettings(auto = false, manualMb = 4096), 2 * GB, 100 * GB)
        assertEquals(CachePolicy.MAX_BYTES, high)
    }

    @Test
    fun lowDiskSpaceStepsDown() {
        val settings = CacheSettings(auto = true)
        val size = CachePolicy.resolve(settings, 5 * GB, 150 * MB) // авто 96MB, места мало
        assertTrue(size < 96 * MB)
        assertTrue(size >= CachePolicy.MIN_BYTES)
        assertTrue(size * 2 <= 150 * MB || size == CachePolicy.MIN_BYTES)
    }
}
