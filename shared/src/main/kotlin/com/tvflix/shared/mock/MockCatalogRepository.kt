package com.tvflix.shared.mock

import com.tvflix.shared.catalog.CatalogRepository
import com.tvflix.shared.model.CatalogFilter
import com.tvflix.shared.model.CatalogGenre
import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.CatalogPage
import com.tvflix.shared.model.ContentType
import com.tvflix.shared.model.Quality

class MockCatalogRepository : CatalogRepository {

    private val movies = (1..20).map {
        CatalogItem(
            id = "movie-$it",
            type = ContentType.MOVIE,
            title = "Тестовый фильм $it",
            year = 2026 - (it % 5),
            quality = Quality.FHD_1080,
            sizeBytes = 2L * 1024 * 1024 * 1024,
            seeds = 100 + it,
            magnet = "magnet:?xt=urn:btih:mock$it",
            posterUrl = "https://example.test/posters/movie-$it.jpg",
            description = "Описание тестового фильма $it"
        )
    }

    private val series = (1..15).map {
        CatalogItem(
            id = "series-$it",
            type = ContentType.SERIES,
            title = "Тестовый сериал $it",
            year = 2026 - (it % 4),
            quality = Quality.FHD_1080,
            sizeBytes = 6L * 1024 * 1024 * 1024,
            seeds = 50 + it,
            magnet = "magnet:?xt=urn:btih:mock-s$it",
            posterUrl = "https://example.test/posters/series-$it.jpg",
            description = "Описание тестового сериала $it"
        )
    }

    override suspend fun itemsPage(type: ContentType, filter: CatalogFilter, page: Int): CatalogPage {
        require(page >= 1) { "Page must be positive" }
        val source = if (type == ContentType.MOVIE) movies else series
        val filtered = when (filter) {
            is CatalogFilter.New -> source.sortedByDescending { it.seeds }
            is CatalogFilter.Year -> source.filter { it.year == filter.year }
            is CatalogFilter.Genre -> source.filter { genreSlug(it) == filter.slug }
        }
        val fromIndex = (page - 1) * PAGE_SIZE
        return CatalogPage(
            items = filtered.drop(fromIndex).take(PAGE_SIZE),
            page = page,
            hasNext = fromIndex + PAGE_SIZE < filtered.size
        )
    }

    private fun genreSlug(item: CatalogItem): String {
        val index = item.id.substringAfterLast('-').toInt() - 1
        return CatalogGenre.entries[index % CatalogGenre.entries.size].slug
    }

    override suspend fun years(type: ContentType): List<Int> {
        val source = if (type == ContentType.MOVIE) movies else series
        return source.mapNotNull { it.year }.distinct().sortedDescending()
    }

    override suspend fun search(query: String, type: ContentType?): List<CatalogItem> {
        return (movies + series)
            .filter { type == null || it.type == type }
            .filter { it.title.contains(query, ignoreCase = true) }
    }

    companion object {
        private const val PAGE_SIZE = 10
    }
}
