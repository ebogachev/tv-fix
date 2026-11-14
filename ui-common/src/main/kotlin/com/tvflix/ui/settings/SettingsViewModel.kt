package com.tvflix.ui.settings

import com.tvflix.shared.cache.CachePolicy
import com.tvflix.shared.model.CacheSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SettingsUiState(
    val settings: CacheSettings = CacheSettings(),
    val freeDiskBytes: Long
)

class SettingsViewModel(freeDiskBytes: Long = DEFAULT_FREE_DISK_BYTES) {
    private val mutableState = MutableStateFlow(SettingsUiState(freeDiskBytes = freeDiskBytes.coerceAtLeast(0)))
    val state: StateFlow<SettingsUiState> = mutableState.asStateFlow()

    fun setAutoCache(enabled: Boolean) {
        update(settings = state.value.settings.copy(auto = enabled))
    }

    fun setManualCacheMb(value: Int) {
        update(settings = state.value.settings.copy(manualMb = value.coerceIn(16, 512)))
    }

    fun setFreeDiskBytes(value: Long) {
        mutableState.value = state.value.copy(freeDiskBytes = value.coerceAtLeast(0))
    }

    fun resolvedCacheBytes(fileSizeBytes: Long): Long = CachePolicy.resolve(
        settings = state.value.settings,
        fileSizeBytes = fileSizeBytes,
        freeBytes = state.value.freeDiskBytes
    )

    private fun update(settings: CacheSettings) {
        mutableState.value = state.value.copy(settings = settings)
    }

    companion object {
        const val DEFAULT_FREE_DISK_BYTES = 8L * 1024 * 1024 * 1024
    }
}
