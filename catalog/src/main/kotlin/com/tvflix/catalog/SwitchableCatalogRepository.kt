package com.tvflix.catalog

import com.tvflix.shared.catalog.CatalogRepository
import com.tvflix.shared.model.CatalogPage
import com.tvflix.shared.model.CatalogCategory
import com.tvflix.shared.model.CatalogFilter
import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.ContentType

/**
 * Delegating [CatalogRepository] that lets the app swap the active catalog source
 * (Rutor/RuTracker/Torrent-Games) at runtime without recreating view models.
 */
class SwitchableCatalogRepository(
    @Volatile private var delegate: CatalogRepository
) : CatalogRepository {

    val current: CatalogRepository
        get() = delegate

    fun swap(repository: CatalogRepository) {
        delegate = repository
    }

    override suspend fun items(type: ContentType, filter: CatalogFilter): List<CatalogItem> =
        delegate.items(type, filter)

    override suspend fun itemsPage(type: ContentType, filter: CatalogFilter, page: Int): CatalogPage =
        delegate.itemsPage(type, filter, page)

    override suspend fun enrichPeers(items: List<CatalogItem>): List<CatalogItem> =
        delegate.enrichPeers(items)

    override suspend fun details(item: CatalogItem): CatalogItem = delegate.details(item)

    override fun categories(type: ContentType): List<CatalogCategory> = delegate.categories(type)

    override suspend fun years(type: ContentType): List<Int> = delegate.years(type)

    override suspend fun search(query: String, type: ContentType?): List<CatalogItem> =
        delegate.search(query, type)
}
