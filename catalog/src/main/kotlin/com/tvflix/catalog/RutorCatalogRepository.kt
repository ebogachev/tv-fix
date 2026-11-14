package com.tvflix.catalog

import com.tvflix.shared.catalog.CatalogRepository
import com.tvflix.shared.model.CatalogFilter
import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.ContentType
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

class RutorCatalogRepository(
    private val client: RutorClient,
    private val cacheTtlMillis: Long = DEFAULT_CACHE_TTL_MILLIS,
    private val clock: () -> Long = System::currentTimeMillis
) : CatalogRepository {
    private val cache = ConcurrentHashMap<String, CachedPage>()

    init {
        require(cacheTtlMillis > 0) { "Cache TTL must be positive" }
    }

    override suspend fun items(type: ContentType, filter: CatalogFilter): List<CatalogItem> {
        val path = when (filter) {
            CatalogFilter.New -> TOP_PATH
            is CatalogFilter.Year -> categoryPath(type)
        }
        return RutorParser.parse(page(path), type, inferType = filter == CatalogFilter.New)
            .filter { item ->
                item.type == type && (filter !is CatalogFilter.Year || item.year == filter.year)
            }
    }

    override suspend fun years(type: ContentType): List<Int> =
        RutorParser.parse(page(categoryPath(type)), type)
            .filter { it.type == type }
            .mapNotNull { it.year }
            .distinct()
            .sortedDescending()

    override suspend fun search(query: String, type: ContentType?): List<CatalogItem> {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isEmpty()) return emptyList()
        val encodedQuery = URLEncoder.encode(trimmedQuery, Charsets.UTF_8.name()).replace("+", "%20")
        return RutorParser.parse(page("$SEARCH_PATH$encodedQuery"), type ?: ContentType.MOVIE)
            .filter { item ->
                (type == null || item.type == type) &&
                    item.title.contains(trimmedQuery, ignoreCase = true)
            }
    }

    private suspend fun page(path: String): String {
        val now = clock()
        cache[path]?.let { cached ->
            if (now - cached.createdAtMillis < cacheTtlMillis) return cached.html
        }
        val html = client.fetchPage(path)
        cache[path] = CachedPage(html, now)
        return html
    }

    private fun categoryPath(type: ContentType): String = when (type) {
        ContentType.MOVIE -> MOVIES_PATH
        ContentType.SERIES -> SERIES_PATH
    }

    private data class CachedPage(val html: String, val createdAtMillis: Long)

    companion object {
        const val DEFAULT_CACHE_TTL_MILLIS = 30L * 60 * 1000
        internal const val TOP_PATH = "/top/"
        internal const val MOVIES_PATH = "/browse/0/1/0/0"
        internal const val SERIES_PATH = "/browse/0/4/0/0"
        internal const val SEARCH_PATH = "/search/0/0/010/0/"
    }
}
