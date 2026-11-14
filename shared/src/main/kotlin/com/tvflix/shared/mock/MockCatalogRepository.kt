package com.tvflix.shared.mock

import com.tvflix.shared.catalog.CatalogRepository
import com.tvflix.shared.model.CatalogFilter
import com.tvflix.shared.model.CatalogItem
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
            posterUrl = null,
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
            posterUrl = null,
            description = "Описание тестового сериала $it"
        )
    }

    override suspend fun items(type: ContentType, filter: CatalogFilter): List<CatalogItem> {
        val source = if (type == ContentType.MOVIE) movies else series
        return when (filter) {
            is CatalogFilter.New -> source.sortedByDescending { it.seeds }
            is CatalogFilter.Year -> source.filter { it.year == filter.year }
        }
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
}
