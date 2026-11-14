package com.tvflix.shared.model

enum class ContentType { MOVIE, SERIES }

enum class Quality { CAMRIP, SD, HD_720, FHD_1080, UHD_2160, REMUX, UNKNOWN }

sealed interface CatalogFilter {
    data object New : CatalogFilter
    data class Year(val year: Int) : CatalogFilter
    data class Genre(val slug: String) : CatalogFilter
}

enum class CatalogGenre(val slug: String, val displayName: String) {
    BOEVIKI("boeviki", "Боевики"),
    DETEKTIV("detektiv", "Детектив"),
    FANTASTIKA_UZHASY("filmy-fantastika-uzhasy", "Фантастика / Ужасы"),
    ISTORICHESKIE("istoricheskie", "Исторические"),
    KOMEDII("komedii", "Комедии"),
    MELODRAMA_DRAMA("melodrama-drama", "Мелодрама-Драма"),
    MULTIPLIKACIJA("multiplikacija", "Мультипликация"),
    MUZYKA("muzyka", "Музыка"),
    TRILLERY("trillery", "Триллеры")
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

data class CatalogPage(
    val items: List<CatalogItem>,
    val page: Int,
    val hasNext: Boolean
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
