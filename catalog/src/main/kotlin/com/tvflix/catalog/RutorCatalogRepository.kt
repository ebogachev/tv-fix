package com.tvflix.catalog

import com.tvflix.shared.catalog.CatalogRepository
import com.tvflix.shared.model.CatalogFilter
import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.CatalogPage
import com.tvflix.shared.model.ContentType
import java.io.IOException
import java.net.URI
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException

class RutorCatalogRepository(
    private val client: RutorClient,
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
        val path = pagedPath(
            when (filter) {
                CatalogFilter.New -> TOP_PATH
                is CatalogFilter.Year -> categoryPath(type)
                is CatalogFilter.Genre -> "/filmi/${filter.slug}/"
                is CatalogFilter.Forum -> categoryPath(type)
            },
            page
        )
        val html = page(path)
        val releases = RutorParser.parseReleases(html, type, inferType = filter == CatalogFilter.New)
            .filter { release ->
                release.item.type == type &&
                    (filter !is CatalogFilter.Year || release.item.year == filter.year)
            }
        rememberDetailsUrls(releases)
        return CatalogPage(
            items = enrichPeers(releases.map { it.item }),
            page = page,
            hasNext = RutorParser.hasNextPage(html)
        )
    }

    override suspend fun enrichPeers(items: List<CatalogItem>): List<CatalogItem> {
        if (items.isEmpty()) return items
        val newsIds = items.mapNotNull { item ->
            detailsUrls[item.id]?.let { newsIdRegex.find(it) }?.groupValues?.get(1)
        }.distinct()
        if (newsIds.isEmpty()) return items
        val stats = mutableMapOf<String, Int>()
        newsIds.chunked(30).forEach { chunk ->
            try {
                stats += RutorParser.parsePeerStats(page("$PEER_STATS_PATH${chunk.joinToString(",")}"))
            } catch (e: CancellationException) {
                throw e
            } catch (_: IOException) {
                return items
            } catch (_: RuntimeException) {
                return items
            }
        }
        return items.map { item ->
            val newsId = detailsUrls[item.id]?.let { newsIdRegex.find(it) }?.groupValues?.get(1)
            val seeds = stats[newsId]
            if (seeds == null) item else item.copy(seeds = seeds)
        }
    }

    override suspend fun years(type: ContentType): List<Int> =
        RutorParser.parseReleases(page(categoryPath(type)), type)
            .filter { it.item.type == type }
            .mapNotNull { it.item.year }
            .distinct()
            .sortedDescending()

    override suspend fun search(query: String, type: ContentType?): List<CatalogItem> {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isEmpty()) return emptyList()
        val encodedQuery = URLEncoder.encode(trimmedQuery, Charsets.UTF_8.name()).replace("+", "%20")
        val releases = RutorParser.parseReleases(
            page("$SEARCH_PATH$encodedQuery"),
            type ?: ContentType.MOVIE,
            inferType = type == null
        )
            .filter { release ->
                (type == null || release.item.type == type) &&
                    release.item.title.contains(trimmedQuery, ignoreCase = true)
            }
        rememberDetailsUrls(releases)
        return releases.map { it.item }
    }

    suspend fun resolveMagnet(item: CatalogItem): String? {
        if (item.magnet.startsWith("magnet:")) return item.magnet
        val detailsUrl = detailsUrls[item.id] ?: return null
        return withMagnet(ParsedRelease(detailsUrl, item)).magnet.takeIf { it.isNotBlank() }
    }

    private fun rememberDetailsUrls(releases: List<ParsedRelease>) {
        releases.forEach { detailsUrls[it.item.id] = it.detailsUrl }
    }

    private suspend fun withMagnet(release: ParsedRelease): CatalogItem {
        if (release.item.magnet.startsWith("magnet:")) return release.item
        val details = page(relativeUrl(release.detailsUrl))
        RutorParser.magnetFromDetails(details)?.let { return release.item.copy(magnet = it) }
        val torrentUrl = RutorParser.torrentUrlFromDetails(details)
            ?: throw IllegalStateException("No magnet or torrent download at ${release.detailsUrl}")
        val magnet = TorrentMagnet.fromTorrent(bytes(relativeUrl(torrentUrl)))
        return release.item.copy(magnet = magnet)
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

    private fun relativeUrl(url: String): String {
        if (!url.startsWith("http://") && !url.startsWith("https://")) return url
        val uri = URI.create(url)
        return uri.rawPath + (uri.rawQuery?.let { "?$it" }.orEmpty())
    }

    private fun categoryPath(type: ContentType): String = when (type) {
        ContentType.MOVIE -> MOVIES_PATH
        ContentType.SERIES -> SERIES_PATH
    }

    private fun pagedPath(basePath: String, page: Int): String =
        if (page == 1) basePath else "${basePath}page/$page/"

    private data class CachedPage(val html: String, val createdAtMillis: Long)
    private data class CachedBytes(val bytes: ByteArray, val createdAtMillis: Long)

    companion object {
        const val DEFAULT_CACHE_TTL_MILLIS = 30L * 60 * 1000
        internal const val TOP_PATH = "/filmi/novinki-filmy/"
        internal const val MOVIES_PATH = "/filmi/"
        internal const val SERIES_PATH = "/filmi/serialy/"
        internal const val SEARCH_PATH = "/index.php?do=search&subaction=search&story="
        internal const val PEER_STATS_PATH =
            "/index.php?controller=ajax&mod=rutor_peer_stats&news_ids="
        private val newsIdRegex = Regex("/filmi/(?:[^/]+/)?(\\d+)-[^/]+\\.html(?:$|[?#])")
    }
}
