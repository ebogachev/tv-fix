package com.tvflix.desktop

import com.tvflix.shared.model.CatalogSource
import com.tvflix.ui.settings.CatalogSourceSettings
import java.io.File
import java.util.Properties

/**
 * Persists catalog source settings (source, RuTracker cookies, User-Agent)
 * in a simple properties file inside the app cache dir.
 */
class CatalogSourceSettingsStore(cacheDir: File) {
    private val file = File(cacheDir, "catalog-source.properties")

    fun load(): CatalogSourceSettings {
        if (!file.isFile) return CatalogSourceSettings()
        val properties = Properties()
        runCatching { file.inputStream().use(properties::load) }
            .onFailure { return CatalogSourceSettings() }
        val source = runCatching {
            CatalogSource.valueOf(properties.getProperty(KEY_SOURCE, CatalogSource.RUTOR.name))
        }.getOrDefault(CatalogSource.RUTOR)
        return CatalogSourceSettings(
            source = source,
            bbData = properties.getProperty(KEY_BB_DATA, ""),
            bbSession = properties.getProperty(KEY_BB_SESSION, ""),
            cfClearance = properties.getProperty(KEY_CF_CLEARANCE, ""),
            userAgent = properties.getProperty(KEY_USER_AGENT, CatalogSourceSettings.DEFAULT_USER_AGENT)
        )
    }

    fun save(settings: CatalogSourceSettings) {
        val properties = Properties()
        properties.setProperty(KEY_SOURCE, settings.source.name)
        properties.setProperty(KEY_BB_DATA, settings.bbData)
        properties.setProperty(KEY_BB_SESSION, settings.bbSession)
        properties.setProperty(KEY_CF_CLEARANCE, settings.cfClearance)
        properties.setProperty(KEY_USER_AGENT, settings.userAgent)
        runCatching { file.outputStream().use { properties.store(it, "TV-Flix catalog source") } }
    }

    private companion object {
        const val KEY_SOURCE = "source"
        const val KEY_BB_DATA = "bbData"
        const val KEY_BB_SESSION = "bbSession"
        const val KEY_CF_CLEARANCE = "cfClearance"
        const val KEY_USER_AGENT = "userAgent"
    }
}
