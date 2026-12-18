package com.tvflix.shared.model

enum class ContentType { MOVIE, SERIES }

enum class Quality { CAMRIP, SD, HD_720, FHD_1080, UHD_2160, REMUX, UNKNOWN }

sealed interface CatalogFilter {
    data object New : CatalogFilter
    data class Year(val year: Int) : CatalogFilter
    data class Genre(val slug: String) : CatalogFilter
    data class Forum(val forumId: Int, val title: String) : CatalogFilter
}

enum class CatalogSource { RUTOR, RUTRACKER, TORRENTGAMES }

data class CatalogCategory(
    val forumId: Int,
    val title: String,
    val children: List<CatalogCategory> = emptyList()
)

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
    val description: String? = null,
    val originalTitle: String? = null,
    val country: String? = null,
    val genres: List<String> = emptyList(),
    val durationMinutes: Int? = null,
    val director: String? = null,
    val cast: String? = null,
    val dubbing: String? = null,
    val qualityLabel: String? = null,
    val leeches: Int = 0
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

data class TorrentVariant(
    val id: String,
    val label: String
)

data class CacheSettings(
    val auto: Boolean = true,
    val manualMb: Int = 64
)
