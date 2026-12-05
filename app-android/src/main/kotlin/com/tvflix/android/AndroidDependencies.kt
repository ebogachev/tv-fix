package com.tvflix.android

import android.content.Context
import com.tvflix.android.player.AndroidPlayer
import com.tvflix.android.server.AndroidTorrServerLifecycle
import com.tvflix.catalog.CatalogRepositories
import com.tvflix.catalog.RutorCatalogRepository
import com.tvflix.catalog.RutrackerCatalogRepository
import com.tvflix.catalog.SwitchableCatalogRepository
import com.tvflix.catalog.TorrentGamesCatalogRepository
import com.tvflix.engine.TorrServeEngineRepository
import com.tvflix.shared.model.CatalogFilter
import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.CatalogSource
import com.tvflix.shared.model.ContentType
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
            .putString(KEY_CONTENT_TYPE, settings.contentType.name)
            .putString(KEY_FILTER_TYPE, filterType(settings.filter))
            .putString(KEY_FILTER_YEAR, (settings.filter as? CatalogFilter.Year)?.year?.toString())
            .putString(KEY_FILTER_SLUG, (settings.filter as? CatalogFilter.Genre)?.slug)
            .putString(KEY_FILTER_FORUM_ID, (settings.filter as? CatalogFilter.Forum)?.forumId?.toString())
            .putString(KEY_FILTER_FORUM_TITLE, (settings.filter as? CatalogFilter.Forum)?.title)
            .apply()
    }

    suspend fun checkRutrackerAccess(): Boolean = CatalogRepositories.checkRutrackerAccess(
        cookies = sourceSettings.rutrackerCookies(),
        userAgent = sourceSettings.userAgent
    )

    fun saveNavigationSettings(contentType: ContentType, filter: CatalogFilter) {
        prefs.edit()
            .putString(KEY_CONTENT_TYPE, contentType.name)
            .putString(KEY_FILTER_TYPE, filterType(filter))
            .putString(KEY_FILTER_YEAR, (filter as? CatalogFilter.Year)?.year?.toString())
            .putString(KEY_FILTER_SLUG, (filter as? CatalogFilter.Genre)?.slug)
            .putString(KEY_FILTER_FORUM_ID, (filter as? CatalogFilter.Forum)?.forumId?.toString())
            .putString(KEY_FILTER_FORUM_TITLE, (filter as? CatalogFilter.Forum)?.title)
            .apply()
    }

    suspend fun resolveMagnet(item: CatalogItem): String? =
        when (val repository = catalogRepository.current) {
            is RutorCatalogRepository -> repository.resolveMagnet(item)
            is RutrackerCatalogRepository -> repository.resolveMagnet(item)
            is TorrentGamesCatalogRepository -> repository.resolveMagnet(item)
            else -> null
        }

    private fun createCatalog(settings: CatalogSourceSettings) = CatalogRepositories.create(
        source = settings.source,
        rutrackerCookies = settings.rutrackerCookies(),
        rutrackerUserAgent = settings.userAgent
    )

    private fun loadSourceSettings(): CatalogSourceSettings {
        val source = runCatching {
            CatalogSource.valueOf(prefs.getString(KEY_SOURCE, null) ?: CatalogSource.TORRENTGAMES.name)
        }.getOrDefault(CatalogSource.TORRENTGAMES)
        return CatalogSourceSettings(
            source = source,
            bbData = prefs.getString(KEY_BB_DATA, "").orEmpty(),
            bbSession = prefs.getString(KEY_BB_SESSION, "").orEmpty(),
            cfClearance = prefs.getString(KEY_CF_CLEARANCE, "").orEmpty(),
            userAgent = prefs.getString(KEY_USER_AGENT, null) ?: CatalogSourceSettings.DEFAULT_USER_AGENT,
            contentType = runCatching {
                ContentType.valueOf(prefs.getString(KEY_CONTENT_TYPE, null) ?: ContentType.MOVIE.name)
            }.getOrDefault(ContentType.MOVIE),
            filter = loadFilter()
        )
    }

    private fun loadFilter(): CatalogFilter = when (prefs.getString(KEY_FILTER_TYPE, null)) {
        FILTER_YEAR -> prefs.getString(KEY_FILTER_YEAR, null)?.toIntOrNull()?.let(CatalogFilter::Year)
            ?: CatalogFilter.New
        FILTER_GENRE -> prefs.getString(KEY_FILTER_SLUG, null)?.takeIf { it.isNotBlank() }
            ?.let(CatalogFilter::Genre) ?: CatalogFilter.New
        FILTER_FORUM -> prefs.getString(KEY_FILTER_FORUM_ID, null)?.toIntOrNull()?.let { id ->
            CatalogFilter.Forum(
                forumId = id,
                title = prefs.getString(KEY_FILTER_FORUM_TITLE, null) ?: "Категория"
            )
        } ?: CatalogFilter.New
        else -> CatalogFilter.New
    }

    private fun filterType(filter: CatalogFilter): String = when (filter) {
        CatalogFilter.New -> FILTER_NEW
        is CatalogFilter.Year -> FILTER_YEAR
        is CatalogFilter.Genre -> FILTER_GENRE
        is CatalogFilter.Forum -> FILTER_FORUM
    }

    private companion object {
        const val PREFS_NAME = "catalog_source"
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
