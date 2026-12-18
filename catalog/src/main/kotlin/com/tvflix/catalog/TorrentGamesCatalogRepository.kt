package com.tvflix.catalog

import com.tvflix.shared.catalog.CatalogRepository
import com.tvflix.shared.model.CatalogCategory
import com.tvflix.shared.model.CatalogFilter
import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.CatalogPage
import com.tvflix.shared.model.ContentType
import com.tvflix.shared.model.Quality
import com.tvflix.shared.model.TorrentVariant
import java.net.URI
import java.util.concurrent.ConcurrentHashMap

class TorrentGamesCatalogRepository(
    private val client: TorrentGamesClient,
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
        val basePath = when (filter) {
            CatalogFilter.New -> NEW_PATH
            is CatalogFilter.Year -> categoryPath(type)
            is CatalogFilter.Genre -> genrePath(filter.slug)
            is CatalogFilter.Forum -> forumPath(type, filter.forumId)
        }
        val forumId = (filter as? CatalogFilter.Forum)?.forumId
        val top100 = forumId == TorrentGamesCategories.TOP_100_FORUM_ID
        val only4k = forumId == TorrentGamesCategories.MOVIES_4K_FORUM_ID ||
            forumId == TorrentGamesCategories.SERIES_4K_FORUM_ID
        var currentPage = page
        var scannedPages = 0
        while (true) {
            val path = if (top100 || currentPage == 1) basePath else "${basePath}page/$currentPage/"
            val html = page(path)
            val defaultType = if (filter == CatalogFilter.New || top100) ContentType.MOVIE else type
            val releases = TorrentGamesParser.parseReleases(
                html,
                defaultType,
                seriesCategory = basePath in SERIES_CATEGORIES
            ).filter { release ->
                (basePath == ANIME_PATH || release.item.type == type) &&
                    (!only4k || release.item.quality == Quality.UHD_2160) &&
                    (filter !is CatalogFilter.Year || release.item.year == filter.year)
            }
            rememberDetailsUrls(releases)
            val hasNext = !top100 && TorrentGamesParser.hasNextPage(html)
            scannedPages++
            if (releases.isNotEmpty() || !hasNext || scannedPages >= MAX_FILTERED_PAGE_SCAN) {
                return CatalogPage(
                    items = releases.map { it.item },
                    page = currentPage,
                    hasNext = hasNext
                )
            }
            currentPage++
        }
    }

    override fun categories(type: ContentType): List<CatalogCategory> =
        TorrentGamesCategories.byType(type)

    override suspend fun details(item: CatalogItem): CatalogItem {
        val detailsUrl = detailsUrls[item.id] ?: return item
        val details = TorrentGamesParser.parseDetails(page(relativeUrl(detailsUrl)))
        return item.copy(
            sizeBytes = details.sizeBytes ?: item.sizeBytes,
            posterUrl = details.posterUrl ?: item.posterUrl,
            description = details.description ?: item.description,
            genres = details.genres.ifEmpty { item.genres },
            country = details.country ?: item.country,
            durationMinutes = details.durationMinutes ?: item.durationMinutes,
            dubbing = details.dubbing ?: item.dubbing,
            director = details.director ?: item.director,
            cast = details.cast ?: item.cast
        )
    }

    override suspend fun years(type: ContentType): List<Int> =
        TorrentGamesParser.parseReleases(
            page(categoryPath(type)),
            ContentType.MOVIE,
            seriesCategory = type == ContentType.SERIES
        )
            .filter { it.item.type == type }
            .mapNotNull { it.item.year }
            .distinct()
            .sortedDescending()

    override suspend fun search(query: String, type: ContentType?): List<CatalogItem> {
        val trimmedQuery = query.trim()
        if (trimmedQuery.isEmpty()) return emptyList()
        val releases = TorrentGamesParser.parseReleases(
            cachedPage("$SEARCH_CACHE_PREFIX$trimmedQuery") { client.fetchSearch(trimmedQuery) },
            type ?: ContentType.MOVIE
        ).filter { release -> type == null || release.item.type == type }
        rememberDetailsUrls(releases)
        return releases.map { it.item }
    }

    suspend fun variants(item: CatalogItem): List<TorrentVariant> {
        val detailsUrl = detailsUrls[item.id] ?: return emptyList()
        return TorrentGamesParser.parseDetails(page(relativeUrl(detailsUrl))).variants
    }

    suspend fun resolveMagnet(item: CatalogItem, variantId: String? = null): String? {
        if (item.magnet.startsWith("magnet:")) return item.magnet
        val detailsUrl = detailsUrls[item.id] ?: return null
        val details = TorrentGamesParser.parseDetails(page(relativeUrl(detailsUrl)))
        val downloadId = variantId ?: details.downloadId
            ?: throw IllegalStateException("No torrent download at $detailsUrl")
        return TorrentMagnet.fromTorrent(bytes("$DOWNLOAD_PATH$downloadId"))
    }

    private fun rememberDetailsUrls(releases: List<ParsedRelease>) {
        releases.forEach { detailsUrls[it.item.id] = it.detailsUrl }
    }

    private suspend fun page(path: String): String = cachedPage(path) { client.fetchPage(path) }

    private suspend fun cachedPage(key: String, fetch: suspend () -> String): String {
        val now = clock()
        pageCache[key]?.let { cached ->
            if (now - cached.createdAtMillis < cacheTtlMillis) return cached.html
        }
        val html = fetch()
        pageCache[key] = CachedPage(html, now)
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

    private fun forumPath(type: ContentType, forumId: Int): String =
        if (forumId == TorrentGamesCategories.TOP_100_FORUM_ID) {
            TOP_100_PATH
        } else {
            TorrentGamesCategories.path(forumId)?.let { genrePath(it) } ?: categoryPath(type)
        }

    private fun genrePath(slug: String): String = "/load/${slug.trim('/')}/"

    private data class CachedPage(val html: String, val createdAtMillis: Long)
    private data class CachedBytes(val bytes: ByteArray, val createdAtMillis: Long)

    companion object {
        const val DEFAULT_CACHE_TTL_MILLIS = 30L * 60 * 1000
        internal const val NEW_PATH = "/load/novinki_filmyy/"
        internal const val MOVIES_PATH = "/load/movieee/"
        internal const val SERIES_PATH = "/load/serialy/"
        internal const val TOP_100_PATH = "/topmoviee1.html"
        internal const val ANIME_PATH = "/load/anime/"
        internal const val DOWNLOAD_PATH = "/index.php?do=download&id="
        private const val SEARCH_CACHE_PREFIX = "search:"
        private const val MAX_FILTERED_PAGE_SCAN = 20
        private val SERIES_CATEGORIES = setOf(SERIES_PATH, "/load/anime/")
    }
}
