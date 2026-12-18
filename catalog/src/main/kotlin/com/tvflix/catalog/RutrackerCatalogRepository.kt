package com.tvflix.catalog

import com.tvflix.shared.catalog.CatalogRepository
import com.tvflix.shared.model.CatalogCategory
import com.tvflix.shared.model.CatalogFilter
import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.CatalogPage
import com.tvflix.shared.model.ContentType
import com.tvflix.shared.model.Quality
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

class RutrackerCatalogRepository(
    private val client: RutrackerClient,
    private val cacheTtlMillis: Long = DEFAULT_CACHE_TTL_MILLIS,
    private val clock: () -> Long = System::currentTimeMillis
) : CatalogRepository {
    private val pageCache = ConcurrentHashMap<String, CachedPage>()
    private val bytesCache = ConcurrentHashMap<String, CachedBytes>()
    private val detailsUrls = ConcurrentHashMap<String, String>()

    init {
        require(cacheTtlMillis > 0) { "Cache TTL must be positive" }
    }

    override suspend fun itemsPage(type: ContentType, filter: CatalogFilter, page: Int): CatalogPage {
        require(page >= 1) { "Page must be positive" }
        val forumId = when (filter) {
            CatalogFilter.New -> newForumId(type)
            is CatalogFilter.Year -> newForumId(type)
            is CatalogFilter.Forum -> filter.forumId
            // Rutracker has no flat genre listings; genres live inside topic titles.
            is CatalogFilter.Genre -> return CatalogPage(emptyList(), page, hasNext = false)
        }
        val start = (page - 1) * TOPICS_PER_PAGE
        val path = forumPath(forumId, start)
        val html = page(path)
        val topics = RutrackerParser.parseForumTopics(html, type)
            .filter { topic ->
                topic.item.type == type &&
                    (filter !is CatalogFilter.Year || topic.item.year == filter.year)
            }
        rememberDetailsUrls(topics)
        return CatalogPage(
            items = topics.map { it.item },
            page = page,
            hasNext = RutrackerParser.hasNextPage(html, start)
        )
    }

    override fun categories(type: ContentType): List<CatalogCategory> =
        RutrackerCategories.byType(type)

    override suspend fun details(item: CatalogItem): CatalogItem {
        val topicId = topicId(item) ?: return item
        val detailsUrl = detailsUrls[item.id] ?: "viewtopic.php?t=$topicId"
        val details = RutrackerParser.parseTopicDetails(page(detailsUrl))
        return item.copy(
            title = item.title.ifBlank { details.title.title },
            originalTitle = item.originalTitle ?: details.title.originalTitle,
            year = item.year ?: details.year,
            country = details.country ?: item.country,
            genres = details.genres.ifEmpty { item.genres },
            durationMinutes = details.durationMinutes ?: item.durationMinutes,
            dubbing = details.dubbing ?: item.dubbing,
            director = details.director ?: item.director,
            cast = details.cast ?: item.cast,
            qualityLabel = details.qualityLabel ?: item.qualityLabel,
            quality = if (item.quality == Quality.UNKNOWN) details.quality else item.quality,
            posterUrl = details.posterUrl ?: item.posterUrl,
            description = details.description ?: item.description,
            magnet = details.magnet ?: item.magnet
        )
    }

    override suspend fun years(type: ContentType): List<Int> =
        RutrackerParser.parseForumTopics(page(forumPath(newForumId(type), 0)), type)
            .mapNotNull { it.item.year }
            .distinct()
            .sortedDescending()

    override suspend fun search(query: String, type: ContentType?): List<CatalogItem> {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isEmpty()) return emptyList()
        val encodedQuery = URLEncoder.encode(trimmedQuery, Charsets.UTF_8.name()).replace("+", "%20")
        val topics = RutrackerParser.parseForumTopics(
            page("$SEARCH_PATH$encodedQuery"),
            type ?: ContentType.MOVIE
        )
            .filter { topic -> type == null || topic.item.type == type }
        rememberDetailsUrls(topics)
        return topics.map { it.item }
    }

    suspend fun resolveMagnet(item: CatalogItem): String? {
        if (item.magnet.startsWith("magnet:")) return item.magnet
        val topicId = topicId(item) ?: return null
        val detailsUrl = detailsUrls[item.id] ?: "viewtopic.php?t=$topicId"
        RutrackerParser.parseTopicDetails(page(detailsUrl)).magnet?.let { return it }
        return TorrentMagnet.fromTorrent(bytes("dl.php?t=$topicId"))
    }

    private fun topicId(item: CatalogItem): Int? =
        item.id.removePrefix("rutracker-").toIntOrNull()

    private fun rememberDetailsUrls(topics: List<ParsedTopic>) {
        topics.forEach { detailsUrls[it.item.id] = it.detailsUrl }
    }

    private suspend fun page(path: String): String {
        val now = clock()
        pageCache[path]?.let { cached ->
            if (now - cached.createdAtMillis < cacheTtlMillis) return cached.html
        }
        val html = client.fetchPage(path)
        pageCache[path] = CachedPage(html, now)
        return html
    }

    private suspend fun bytes(path: String): ByteArray {
        val now = clock()
        bytesCache[path]?.let { cached ->
            if (now - cached.createdAtMillis < cacheTtlMillis) return cached.bytes
        }
        val bytes = client.fetchBytes(path)
        bytesCache[path] = CachedBytes(bytes, now)
        return bytes
    }

    private fun newForumId(type: ContentType): Int = when (type) {
        ContentType.MOVIE -> NEW_MOVIES_FORUM_ID
        ContentType.SERIES -> NEW_SERIES_FORUM_ID
    }

    private data class CachedPage(val html: String, val createdAtMillis: Long)
    private data class CachedBytes(val bytes: ByteArray, val createdAtMillis: Long)

    companion object {
        const val DEFAULT_CACHE_TTL_MILLIS = 30L * 60 * 1000
        const val TOPICS_PER_PAGE = 50

        // «Новинки» для фильмов — самый свежий подраздел зарубежного кино (Фильмы 2021-2025).
        internal const val NEW_MOVIES_FORUM_ID = 1950

        // «Новинки» для сериалов — подраздел «Новинки и сериалы в стадии показа».
        internal const val NEW_SERIES_FORUM_ID = 842

        internal const val SEARCH_PATH = "tracker.php?nm="

        internal fun forumPath(forumId: Int, start: Int): String =
            if (start <= 0) "viewforum.php?f=$forumId" else "viewforum.php?f=$forumId&start=$start"
    }
}
