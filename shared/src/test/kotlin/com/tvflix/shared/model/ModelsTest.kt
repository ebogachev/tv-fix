package com.tvflix.shared.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ModelsTest {

    private fun minimalItem() = CatalogItem(
        id = "id-1",
        type = ContentType.MOVIE,
        title = "Фильм",
        year = 2026,
        quality = Quality.HD_720,
        sizeBytes = 1024,
        seeds = 10,
        magnet = "magnet:?xt=urn:btih:test"
    )

    @Test
    fun catalogItemDefaults() {
        val item = minimalItem()
        assertNull(item.originalTitle)
        assertNull(item.country)
        assertTrue(item.genres.isEmpty())
        assertNull(item.durationMinutes)
        assertNull(item.director)
        assertNull(item.cast)
        assertNull(item.qualityLabel)
        assertEquals(0, item.leeches)
    }

    @Test
    fun catalogSourceValues() {
        assertEquals(
            listOf(CatalogSource.RUTOR, CatalogSource.RUTRACKER, CatalogSource.TORRENTGAMES),
            CatalogSource.entries.toList()
        )
    }

    @Test
    fun catalogCategoryDefaults() {
        val category = CatalogCategory(forumId = 7, title = "Зарубежное кино")
        assertTrue(category.children.isEmpty())
    }

    @Test
    fun forumFilter() {
        val filter: CatalogFilter = CatalogFilter.Forum(forumId = 2200, title = "Зарубежное кино 2016-2020")
        val forum = filter as CatalogFilter.Forum
        assertEquals(2200, forum.forumId)
        assertEquals("Зарубежное кино 2016-2020", forum.title)
    }
}
