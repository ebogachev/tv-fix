package com.tvflix.shared.catalog

import com.tvflix.shared.model.CatalogCategory
import com.tvflix.shared.model.CatalogFilter
import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.CatalogPage
import com.tvflix.shared.model.ContentType

interface CatalogRepository {
    suspend fun items(type: ContentType, filter: CatalogFilter): List<CatalogItem> =
        itemsPage(type, filter, 1).items

    suspend fun itemsPage(type: ContentType, filter: CatalogFilter, page: Int): CatalogPage
    suspend fun enrichPeers(items: List<CatalogItem>): List<CatalogItem> = items
    suspend fun details(item: CatalogItem): CatalogItem = item
    fun categories(type: ContentType): List<CatalogCategory> = emptyList()
    suspend fun years(type: ContentType): List<Int>
    suspend fun search(query: String, type: ContentType? = null): List<CatalogItem>
}
