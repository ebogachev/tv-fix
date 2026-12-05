package com.tvflix.ui

import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.ContentType
import com.tvflix.shared.model.Quality
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FormattersTest {
    @Test
    fun `card meta hides peers when source has no peer stats`() {
        val line = cardMetaLine(item(seeds = 0, leeches = 0))

        assertEquals("1080p Full HD · 4.0 ГБ", line)
        assertFalse(line.contains("Сиды"))
    }

    @Test
    fun `card meta shows peers when they are available`() {
        assertTrue(cardMetaLine(item(seeds = 12, leeches = 3)).endsWith(" · 12/3"))
    }

    private fun item(seeds: Int, leeches: Int) = CatalogItem(
        id = "item",
        type = ContentType.MOVIE,
        title = "Фильм",
        year = 2026,
        quality = Quality.FHD_1080,
        sizeBytes = 4L * 1024 * 1024 * 1024,
        seeds = seeds,
        leeches = leeches,
        magnet = ""
    )
}
