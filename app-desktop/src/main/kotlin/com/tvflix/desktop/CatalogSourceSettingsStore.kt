package com.tvflix.desktop

import com.tvflix.shared.model.CatalogFilter
import com.tvflix.shared.model.CatalogSource
import com.tvflix.shared.model.ContentType
import com.tvflix.ui.settings.CatalogSourceSettings
import java.io.File
import java.util.Properties

/**
 * Persists catalog source settings (source, RuTracker cookies, User-Agent)
 * and the last catalog selection in a properties file inside the app cache dir.
 */
class CatalogSourceSettingsStore(cacheDir: File) {
    private val file = File(cacheDir, "catalog-source.properties")

    fun load(): CatalogSourceSettings {
        if (!file.isFile) return CatalogSourceSettings()
        val properties = Properties()
        runCatching { file.inputStream().use(properties::load) }
            .onFailure { return CatalogSourceSettings() }
        val source = runCatching {
            CatalogSource.valueOf(properties.getProperty(KEY_SOURCE, CatalogSource.TORRENTGAMES.name))
        }.getOrDefault(CatalogSource.TORRENTGAMES)
        val contentType = runCatching {
            ContentType.valueOf(properties.getProperty(KEY_CONTENT_TYPE, ContentType.MOVIE.name))
        }.getOrDefault(ContentType.MOVIE)
        return CatalogSourceSettings(
            source = source,
            bbData = properties.getProperty(KEY_BB_DATA, ""),
            bbSession = properties.getProperty(KEY_BB_SESSION, ""),
            cfClearance = properties.getProperty(KEY_CF_CLEARANCE, ""),
            userAgent = properties.getProperty(KEY_USER_AGENT, CatalogSourceSettings.DEFAULT_USER_AGENT),
            contentType = contentType,
            filter = loadFilter(properties)
        )
    }

    fun save(settings: CatalogSourceSettings) {
        val properties = Properties()
        properties.setProperty(KEY_SOURCE, settings.source.name)
        properties.setProperty(KEY_BB_DATA, settings.bbData)
        properties.setProperty(KEY_BB_SESSION, settings.bbSession)
        properties.setProperty(KEY_CF_CLEARANCE, settings.cfClearance)
        properties.setProperty(KEY_USER_AGENT, settings.userAgent)
        properties.setProperty(KEY_CONTENT_TYPE, settings.contentType.name)
        saveFilter(properties, settings.filter)
        runCatching { file.outputStream().use { properties.store(it, "TV-Flix catalog source") } }
    }

    fun saveNavigationSettings(contentType: ContentType, filter: CatalogFilter) {
        save(load().copy(contentType = contentType, filter = filter))
    }

    private fun loadFilter(properties: Properties): CatalogFilter = when (properties.getProperty(KEY_FILTER_TYPE)) {
        FILTER_YEAR -> properties.getProperty(KEY_FILTER_YEAR)?.toIntOrNull()?.let(CatalogFilter::Year)
            ?: CatalogFilter.New
        FILTER_GENRE -> properties.getProperty(KEY_FILTER_SLUG)?.takeIf { it.isNotBlank() }
            ?.let(CatalogFilter::Genre) ?: CatalogFilter.New
        FILTER_FORUM -> properties.getProperty(KEY_FILTER_FORUM_ID)?.toIntOrNull()?.let { id ->
            CatalogFilter.Forum(
                forumId = id,
                title = properties.getProperty(KEY_FILTER_FORUM_TITLE, "Категория")
            )
        } ?: CatalogFilter.New
        else -> CatalogFilter.New
    }

    private fun saveFilter(properties: Properties, filter: CatalogFilter) {
        when (filter) {
            CatalogFilter.New -> properties.setProperty(KEY_FILTER_TYPE, FILTER_NEW)
            is CatalogFilter.Year -> {
                properties.setProperty(KEY_FILTER_TYPE, FILTER_YEAR)
                properties.setProperty(KEY_FILTER_YEAR, filter.year.toString())
            }
            is CatalogFilter.Genre -> {
                properties.setProperty(KEY_FILTER_TYPE, FILTER_GENRE)
                properties.setProperty(KEY_FILTER_SLUG, filter.slug)
            }
            is CatalogFilter.Forum -> {
                properties.setProperty(KEY_FILTER_TYPE, FILTER_FORUM)
                properties.setProperty(KEY_FILTER_FORUM_ID, filter.forumId.toString())
                properties.setProperty(KEY_FILTER_FORUM_TITLE, filter.title)
            }
        }
    }

    private companion object {
        const val KEY_SOURCE = "source"
        const val KEY_BB_DATA = "bbData"
        const val KEY_BB_SESSION = "bbSession"
        const val KEY_CF_CLEARANCE = "cfClearance"
        const val KEY_USER_AGENT = "userAgent"
        const val KEY_CONTENT_TYPE = "contentType"
        const val KEY_FILTER_TYPE = "filterType"
        const val KEY_FILTER_YEAR = "filterYear"
        const val KEY_FILTER_SLUG = "filterSlug"
        const val KEY_FILTER_FORUM_ID = "filterForumId"
        const val KEY_FILTER_FORUM_TITLE = "filterForumTitle"
        const val FILTER_NEW = "new"
        const val FILTER_YEAR = "year"
        const val FILTER_GENRE = "genre"
        const val FILTER_FORUM = "forum"
    }
}
