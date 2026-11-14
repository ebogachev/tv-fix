package com.tvflix.shared.model

enum class ContentType { MOVIE, SERIES }

enum class Quality { CAMRIP, SD, HD_720, FHD_1080, UHD_2160, REMUX, UNKNOWN }

sealed interface CatalogFilter {
    data object New : CatalogFilter
    data class Year(val year: Int) : CatalogFilter
}

data class CatalogItem(
    val id: String,
    val type: ContentType,
    val title: String,
    val year: Int?,
    val quality: Quality,
    val sizeBytes: Long,
    val seeds: Int,
    val magnet: String,
    val posterUrl: String? = null,
    val description: String? = null
)

data class TorrentFile(
    val index: Int,
    val name: String,
    val sizeBytes: Long
)

data class CacheSettings(
    val auto: Boolean = true,
    val manualMb: Int = 64
)
