package com.tvflix.ui.settings

import com.tvflix.shared.cache.CachePolicy
import com.tvflix.shared.model.CacheSettings
import com.tvflix.shared.model.CatalogFilter
import com.tvflix.shared.model.CatalogSource
import com.tvflix.shared.model.ContentType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class CatalogSourceSettings(
    val source: CatalogSource = CatalogSource.TORRENTGAMES,
    val bbData: String = "",
    val bbSession: String = "",
    val cfClearance: String = "",
    val userAgent: String = DEFAULT_USER_AGENT,
    val contentType: ContentType = ContentType.MOVIE,
    val filter: CatalogFilter = CatalogFilter.New
) {
    // Rutracker authorizes requests by the bb_session cookie; bb_data is the
    // long-lived autologin cookie and is present only with "remember me".
    // When only one value is known, it is sent under both names as a fallback.
    fun rutrackerCookies(): Map<String, String> = buildMap {
        if (bbData.isNotBlank()) put("bb_data", bbData)
        val session = bbSession.ifBlank { bbData }
        if (session.isNotBlank()) put("bb_session", session)
        if (cfClearance.isNotBlank()) put("cf_clearance", cfClearance)
    }

    companion object {
        const val DEFAULT_USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    }
}

sealed interface AccessCheckState {
    data object Idle : AccessCheckState
    data object Checking : AccessCheckState
    data object Success : AccessCheckState
    data object Failure : AccessCheckState
}

data class SettingsUiState(
    val settings: CacheSettings = CacheSettings(),
    val freeDiskBytes: Long,
    val sourceSettings: CatalogSourceSettings = CatalogSourceSettings(),
    val accessCheck: AccessCheckState = AccessCheckState.Idle,
    val browserLoginMessage: String? = null,
    val browserLoginIsError: Boolean = false
) {
    val canCheckAccess: Boolean
        get() = sourceSettings.source == CatalogSource.RUTRACKER &&
            sourceSettings.bbData.isNotBlank() &&
            sourceSettings.cfClearance.isNotBlank() &&
            accessCheck != AccessCheckState.Checking
}

class SettingsViewModel(
    freeDiskBytes: Long = DEFAULT_FREE_DISK_BYTES,
    initialSourceSettings: CatalogSourceSettings = CatalogSourceSettings(),
    private val accessChecker: suspend () -> Boolean = { true },
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
) {
    private val mutableState = MutableStateFlow(
        SettingsUiState(
            freeDiskBytes = freeDiskBytes.coerceAtLeast(0),
            sourceSettings = initialSourceSettings
        )
    )
    val state: StateFlow<SettingsUiState> = mutableState.asStateFlow()
    private var checkJob: Job? = null

    fun setAutoCache(enabled: Boolean) {
        update(settings = state.value.settings.copy(auto = enabled))
    }

    fun setManualCacheMb(value: Int) {
        update(settings = state.value.settings.copy(manualMb = value.coerceIn(16, 512)))
    }

    fun setFreeDiskBytes(value: Long) {
        mutableState.value = state.value.copy(freeDiskBytes = value.coerceAtLeast(0))
    }

    fun selectSource(source: CatalogSource) {
        updateSource(state.value.sourceSettings.copy(source = source))
    }

    fun setBbData(value: String) {
        updateSource(state.value.sourceSettings.copy(bbData = value.trim()))
    }

    fun setCfClearance(value: String) {
        updateSource(state.value.sourceSettings.copy(cfClearance = value.trim()))
    }

    fun setUserAgent(value: String) {
        updateSource(state.value.sourceSettings.copy(userAgent = value.trim()))
    }

    fun applyBrowserLogin(bbData: String, bbSession: String, cfClearance: String, userAgent: String) {
        mutableState.value = state.value.copy(
            sourceSettings = state.value.sourceSettings.copy(
                bbData = bbData.trim(),
                bbSession = bbSession.trim(),
                cfClearance = cfClearance.trim(),
                userAgent = userAgent.trim().ifBlank { CatalogSourceSettings.DEFAULT_USER_AGENT }
            ),
            accessCheck = AccessCheckState.Idle,
            browserLoginMessage = "Вход выполнен",
            browserLoginIsError = false
        )
    }

    fun setBrowserLoginError(message: String) {
        mutableState.value = state.value.copy(
            browserLoginMessage = message,
            browserLoginIsError = true
        )
    }

    fun checkAccess() {
        if (!state.value.canCheckAccess) return
        checkJob?.cancel()
        mutableState.value = state.value.copy(accessCheck = AccessCheckState.Checking)
        checkJob = scope.launch {
            try {
                val ok = accessChecker()
                mutableState.value = state.value.copy(
                    accessCheck = if (ok) AccessCheckState.Success else AccessCheckState.Failure
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                mutableState.value = state.value.copy(accessCheck = AccessCheckState.Failure)
            }
        }
    }

    fun resolvedCacheBytes(fileSizeBytes: Long): Long = CachePolicy.resolve(
        settings = state.value.settings,
        fileSizeBytes = fileSizeBytes,
        freeBytes = state.value.freeDiskBytes
    )

    fun close() {
        checkJob?.cancel()
        scope.cancel()
    }

    private fun update(settings: CacheSettings) {
        mutableState.value = state.value.copy(settings = settings)
    }

    private fun updateSource(sourceSettings: CatalogSourceSettings) {
        mutableState.value = state.value.copy(
            sourceSettings = sourceSettings,
            accessCheck = AccessCheckState.Idle
        )
    }

    companion object {
        const val DEFAULT_FREE_DISK_BYTES = 8L * 1024 * 1024 * 1024
    }
}
