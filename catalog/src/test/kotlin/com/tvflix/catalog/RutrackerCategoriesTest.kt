package com.tvflix.catalog

import com.tvflix.shared.model.ContentType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RutrackerCategoriesTest {
    @Test
    fun exposesMovieTreeFromDesignSnapshot() {
        val sections = RutrackerCategories.MOVIES

        assertEquals(listOf(22, 7, 124, 93, 2198, 718, 4, 921, 33), sections.map { it.forumId })
        val zarubezhnoe = sections.single { it.forumId == 7 }
        assertEquals("Зарубежное кино", zarubezhnoe.title)
        assertEquals(
            listOf(187, 2090, 2221, 2091, 2092, 2093, 2200, 1950, 252, 2540, 934, 505, 212),
            zarubezhnoe.children.map { it.forumId }
        )
        assertEquals(
            "Зарубежное кино 2021-2025",
            zarubezhnoe.children.single { it.forumId == 1950 }.title
        )
        assertTrue(sections.all { it.children.isNotEmpty() })
    }

    @Test
    fun exposesSeriesTreeFromDesignSnapshot() {
        val sections = RutrackerCategories.SERIES

        assertEquals(listOf(9, 189, 2366, 119, 911, 2100), sections.map { it.forumId })
        val russkie = sections.single { it.forumId == 9 }
        assertEquals(listOf(812, 81, 920), russkie.children.map { it.forumId })
        val zarubezhnye = sections.single { it.forumId == 189 }
        assertEquals(842, zarubezhnye.children.first().forumId)
        assertEquals("Новинки и сериалы в стадии показа", zarubezhnye.children.first().title)
    }

    @Test
    fun resolvesTreeByContentTypeAndForumMembership() {
        assertEquals(RutrackerCategories.MOVIES, RutrackerCategories.byType(ContentType.MOVIE))
        assertEquals(RutrackerCategories.SERIES, RutrackerCategories.byType(ContentType.SERIES))
        assertTrue(RutrackerCategories.contains(ContentType.MOVIE, 7))
        assertTrue(RutrackerCategories.contains(ContentType.MOVIE, 1950))
        assertTrue(RutrackerCategories.contains(ContentType.SERIES, 842))
        assertFalse(RutrackerCategories.contains(ContentType.MOVIE, 842))
        assertFalse(RutrackerCategories.contains(ContentType.SERIES, 1950))
    }
}
