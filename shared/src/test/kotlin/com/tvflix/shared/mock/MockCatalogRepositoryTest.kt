package com.tvflix.shared.mock

import com.tvflix.shared.model.CatalogFilter
import com.tvflix.shared.model.ContentType
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class MockCatalogRepositoryTest {

    private val repository = MockCatalogRepository()

    @Test
    fun itemsHaveFilledMetadata() = runBlocking {
        val movie = repository.items(ContentType.MOVIE, CatalogFilter.New).first()
        assertNotNull(movie.originalTitle)
        assertNotNull(movie.country)
        assertTrue(movie.genres.isNotEmpty())
        assertNotNull(movie.durationMinutes)
        assertNotNull(movie.director)
        assertNotNull(movie.cast)
        assertNotNull(movie.qualityLabel)
        assertTrue(movie.leeches > 0)

        val series = repository.items(ContentType.SERIES, CatalogFilter.New).first()
        assertNotNull(series.country)
        assertTrue(series.genres.isNotEmpty())
        assertNotNull(series.qualityLabel)
        assertTrue(series.leeches > 0)
    }

    @Test
    fun categoriesAreNotEmpty() {
        val movieCategories = repository.categories(ContentType.MOVIE)
        assertTrue(movieCategories.isNotEmpty())
        assertTrue(movieCategories.all { it.children.isNotEmpty() })
        assertTrue(movieCategories.all { it.forumId > 0 && it.title.isNotBlank() })

        val seriesCategories = repository.categories(ContentType.SERIES)
        assertTrue(seriesCategories.isNotEmpty())
        assertTrue(seriesCategories.all { it.children.isNotEmpty() })
    }

    @Test
    fun detailsLoadsFullDescription() = runBlocking {
        val listed = repository.items(ContentType.MOVIE, CatalogFilter.New).first()
        val detailed = repository.details(listed)
        assertEquals(listed.id, detailed.id)
        assertNotNull(detailed.description)
        assertTrue(detailed.description!!.startsWith(listed.description!!))
        assertTrue(detailed.description!!.length > listed.description!!.length)
        assertEquals(listed.country, detailed.country)
        assertEquals(listed.genres, detailed.genres)
    }

    @Test
    fun detailsOfUnknownItemReturnsItem() = runBlocking {
        val foreign = repository.items(ContentType.MOVIE, CatalogFilter.New).first().copy(id = "unknown-1")
        assertEquals(foreign, repository.details(foreign))
    }

    @Test
    fun forumFilterReturnsItems() = runBlocking {
        val items = repository.items(ContentType.MOVIE, CatalogFilter.Forum(2200, "Зарубежное кино 2016-2020"))
        assertTrue(items.isNotEmpty())
        assertTrue(items.all { it.type == ContentType.MOVIE })
    }
}
