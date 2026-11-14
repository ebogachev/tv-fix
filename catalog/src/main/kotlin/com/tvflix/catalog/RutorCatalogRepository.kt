package com.tvflix.catalog

import com.tvflix.shared.catalog.CatalogRepository
import com.tvflix.shared.model.CatalogFilter
import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.ContentType

/**
 * TODO(агент 1): реализовать по дизайн-документу
 * /home/evgeny/torrent-aggregator-design.md, раздел «Модули -> catalog».
 * Парсить только fixtures из src/test/resources/fixtures (см. FIXTURES-README.md).
 */
class RutorCatalogRepository(private val client: RutorClient) : CatalogRepository {
    override suspend fun items(type: ContentType, filter: CatalogFilter): List<CatalogItem> {
        TODO("agent-1: implement rutor scraping")
    }

    override suspend fun years(type: ContentType): List<Int> {
        TODO("agent-1")
    }

    override suspend fun search(query: String, type: ContentType?): List<CatalogItem> {
        TODO("agent-1")
    }
}
