package com.tvflix.shared.catalog

import com.tvflix.shared.model.CatalogFilter
import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.CatalogPage
import com.tvflix.shared.model.ContentType
import com.tvflix.shared.model.Quality
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertSame
import kotlin.test.assertTrue

class CatalogRepositoryDefaultsTest {

    private val item = CatalogItem(
        id = "id-1",
        type = ContentType.MOVIE,
        title = "Фильм",
        year = 2026,
        quality = Quality.HD_720,
        sizeBytes = 1024,
        seeds = 10,
        magnet = "magnet:?xt=urn:btih:test"
    )

    private val repository = object : CatalogRepository {
        override suspend fun itemsPage(type: ContentType, filter: CatalogFilter, page: Int) =
            CatalogPage(listOf(item), page, hasNext = false)

        override suspend fun years(type: ContentType): List<Int> = listOf(2026)

        override suspend fun search(query: String, type: ContentType?): List<CatalogItem> = listOf(item)
    }

    @Test
    fun detailsDefaultsToSameItem() = runBlocking {
        assertSame(item, repository.details(item))
    }

    @Test
    fun categoriesDefaultsToEmpty() {
        assertTrue(repository.categories(ContentType.MOVIE).isEmpty())
        assertTrue(repository.categories(ContentType.SERIES).isEmpty())
    }
}
