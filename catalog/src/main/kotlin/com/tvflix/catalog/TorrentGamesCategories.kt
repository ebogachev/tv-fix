package com.tvflix.catalog

import com.tvflix.shared.model.CatalogCategory
import com.tvflix.shared.model.ContentType

object TorrentGamesCategories {
    const val TOP_100_FORUM_ID = 35
    const val MOVIES_4K_FORUM_ID = 1001
    const val SERIES_4K_FORUM_ID = 1002

    private val paths = mapOf(
        1 to "movieee",
        2 to "novinki_filmyy",
        3 to "serialy",
        4 to "multiplikacija",
        5 to "anime",
        MOVIES_4K_FORUM_ID to "movieee",
        SERIES_4K_FORUM_ID to "serialy",
        6 to "movieee/film-short",
        7 to "movieee/film-drama",
        8 to "movieee/film-romance",
        9 to "komedii",
        10 to "movieee/film-family",
        11 to "movieee/film-biography",
        12 to "movieee/film-music",
        13 to "movieee/film-musical",
        14 to "boeviki",
        15 to "prikljuchenija",
        16 to "vestern",
        17 to "istoricheskie",
        18 to "movieee/film-war",
        19 to "filmy_sport",
        20 to "trillery",
        21 to "detektiv",
        22 to "movieee/film-crime",
        23 to "movieee/film-science-fiction",
        24 to "movieee/film-fantasy",
        25 to "movieee/film-horror",
        26 to "mistika",
        27 to "dokumentalnye",
        28 to "tv_peredachi",
        29 to "top_gear",
        30 to "video_dlja_sporta",
        31 to "movieee/concerts-music-video",
        32 to "filmografii",
        33 to "melodrama_drama",
        34 to "fantastika"
    )

    val MOVIES: List<CatalogCategory> = listOf(
        leaf(MOVIES_4K_FORUM_ID, "Фильмы в 4K"),
        leaf(5, "Аниме"),
        category(
            100, "Драма, комедия и семья",
            leaf(7, "Драмы"),
            leaf(8, "Мелодрамы"),
            leaf(9, "Комедии"),
            leaf(10, "Семейные"),
            leaf(11, "Биографические"),
            leaf(12, "Музыкальные"),
            leaf(13, "Мюзиклы"),
            leaf(33, "Мелодрама-Драма (подборка)")
        ),
        category(
            101, "Экшен, приключения и история",
            leaf(14, "Боевики"),
            leaf(15, "Приключения"),
            leaf(16, "Вестерн"),
            leaf(17, "Исторические"),
            leaf(18, "Военные"),
            leaf(19, "Спортивные фильмы")
        ),
        category(
            102, "Триллеры, детективы и криминал",
            leaf(20, "Триллеры"),
            leaf(21, "Детектив"),
            leaf(22, "Криминал")
        ),
        category(
            103, "Фантастика, фэнтези и ужасы",
            leaf(23, "Фантастика"),
            leaf(24, "Фэнтези"),
            leaf(25, "Ужасы"),
            leaf(26, "Мистика"),
            leaf(34, "Фантастика/Ужасы (подборка)")
        ),
        category(
            104, "Документальное и передачи",
            leaf(27, "Документальные"),
            leaf(28, "Телепередачи"),
            leaf(29, "Top Gear"),
            leaf(30, "Спортивное видео"),
            leaf(31, "Концерты"),
            leaf(32, "Фильмографии")
        ),
        leaf(4, "Мультфильмы"),
        leaf(6, "Короткометражные"),
        leaf(TOP_100_FORUM_ID, "Топ 100")
    )

    val SERIES: List<CatalogCategory> = listOf(
        leaf(SERIES_4K_FORUM_ID, "Сериалы в 4K"),
        leaf(3, "Сериалы"),
        leaf(5, "Аниме")
    )

    fun byType(type: ContentType): List<CatalogCategory> = when (type) {
        ContentType.MOVIE -> MOVIES
        ContentType.SERIES -> SERIES
    }

    fun path(forumId: Int): String? = paths[forumId]

    private fun category(forumId: Int, title: String, vararg children: CatalogCategory) =
        CatalogCategory(forumId, title, children.toList())

    private fun leaf(forumId: Int, title: String) = CatalogCategory(forumId, title)
}
