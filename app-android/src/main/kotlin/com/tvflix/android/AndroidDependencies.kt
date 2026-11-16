package com.tvflix.android

import android.content.Context
import com.tvflix.android.player.AndroidPlayer
import com.tvflix.android.server.AndroidTorrServerLifecycle
import com.tvflix.catalog.CatalogRepositories
import com.tvflix.catalog.RutorCatalogRepository
import com.tvflix.catalog.RutrackerCatalogRepository
import com.tvflix.catalog.SwitchableCatalogRepository
import com.tvflix.engine.TorrServeEngineRepository
import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.CatalogSource
import com.tvflix.ui.settings.CatalogSourceSettings
import java.io.File

class AndroidDependencies(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val cacheDir: File = File(appContext.cacheDir, "torrserver").apply { mkdirs() }

    @Volatile
    var sourceSettings: CatalogSourceSettings = loadSourceSettings()
        private set

    val catalogRepository = SwitchableCatalogRepository(createCatalog(sourceSettings))
    val engineRepository = TorrServeEngineRepository(
        serverLifecycle = AndroidTorrServerLifecycle(appContext)
    )
    val player = AndroidPlayer(appContext)

    fun applySourceSettings(settings: CatalogSourceSettings) {
        sourceSettings = settings
        catalogRepository.swap(createCatalog(settings))
        prefs.edit()
            .putString(KEY_SOURCE, settings.source.name)
            .putString(KEY_BB_DATA, settings.bbData)
            .putString(KEY_BB_SESSION, settings.bbSession)
            .putString(KEY_CF_CLEARANCE, settings.cfClearance)
            .putString(KEY_USER_AGENT, settings.userAgent)
            .apply()
    }

    suspend fun checkRutrackerAccess(): Boolean = CatalogRepositories.checkRutrackerAccess(
        cookies = sourceSettings.rutrackerCookies(),
        userAgent = sourceSettings.userAgent
    )

    suspend fun resolveMagnet(item: CatalogItem): String? =
        when (val repository = catalogRepository.current) {
            is RutorCatalogRepository -> repository.resolveMagnet(item)
            is RutrackerCatalogRepository -> repository.resolveMagnet(item)
            else -> null
        }

    private fun createCatalog(settings: CatalogSourceSettings) = CatalogRepositories.create(
        source = settings.source,
        rutrackerCookies = settings.rutrackerCookies(),
        rutrackerUserAgent = settings.userAgent
    )

    private fun loadSourceSettings(): CatalogSourceSettings {
        val source = runCatching {
            CatalogSource.valueOf(prefs.getString(KEY_SOURCE, null) ?: CatalogSource.RUTOR.name)
        }.getOrDefault(CatalogSource.RUTOR)
        return CatalogSourceSettings(
            source = source,
            bbData = prefs.getString(KEY_BB_DATA, "").orEmpty(),
            bbSession = prefs.getString(KEY_BB_SESSION, "").orEmpty(),
            cfClearance = prefs.getString(KEY_CF_CLEARANCE, "").orEmpty(),
            userAgent = prefs.getString(KEY_USER_AGENT, null) ?: CatalogSourceSettings.DEFAULT_USER_AGENT
        )
    }

    private companion object {
        const val PREFS_NAME = "catalog_source"
        const val KEY_SOURCE = "source"
        const val KEY_BB_DATA = "bbData"
        const val KEY_BB_SESSION = "bbSession"
        const val KEY_CF_CLEARANCE = "cfClearance"
        const val KEY_USER_AGENT = "userAgent"
    }
}
