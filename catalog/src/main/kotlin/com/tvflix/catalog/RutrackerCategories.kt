package com.tvflix.catalog

import com.tvflix.shared.model.CatalogCategory
import com.tvflix.shared.model.ContentType

object RutrackerCategories {
    val MOVIES: List<CatalogCategory> = listOf(
        category(
            22, "Наше кино",
            CatalogCategory(941, "Кино СССР"),
            CatalogCategory(1666, "Детские отечественные"),
            CatalogCategory(376, "Авторские дебюты"),
            CatalogCategory(106, "На нац. языках [без перевода]")
        ),
        category(
            7, "Зарубежное кино",
            CatalogCategory(187, "Классика"),
            CatalogCategory(2090, "Зарубежное кино до 1990"),
            CatalogCategory(2221, "Зарубежное кино 1991-2000"),
            CatalogCategory(2091, "Зарубежное кино 2001-2005"),
            CatalogCategory(2092, "Зарубежное кино 2006-2010"),
            CatalogCategory(2093, "Зарубежное кино 2011-2015"),
            CatalogCategory(2200, "Зарубежное кино 2016-2020"),
            CatalogCategory(1950, "Зарубежное кино 2021-2025"),
            CatalogCategory(252, "Зарубежное кино 2026"),
            CatalogCategory(2540, "Кино ближнего зарубежья"),
            CatalogCategory(934, "Азиатские фильмы"),
            CatalogCategory(505, "Индийское кино"),
            CatalogCategory(212, "Сборники фильмов")
        ),
        category(
            124, "Арт-хаус и авторское кино",
            CatalogCategory(1543, "Короткий метр"),
            CatalogCategory(1577, "Арт-хаус (анимация)")
        ),
        category(
            93, "DVD Video",
            CatalogCategory(905, "Классика мирового кино (DVD)"),
            CatalogCategory(101, "Зарубежное кино (DVD)"),
            CatalogCategory(100, "Наше кино (DVD)"),
            CatalogCategory(877, "Кино ближнего зарубежья (DVD)"),
            CatalogCategory(1576, "Азиатские фильмы (DVD)")
        ),
        category(
            2198, "HD Video",
            CatalogCategory(2199, "Классика мирового кино (HD)"),
            CatalogCategory(313, "Зарубежное кино (HD)"),
            CatalogCategory(312, "Наше кино (HD)"),
            CatalogCategory(1247, "Кино ближнего зарубежья (HD)"),
            CatalogCategory(2201, "Азиатские фильмы (HD)"),
            CatalogCategory(2339, "Арт-хаус и авторское кино (HD)"),
            CatalogCategory(140, "Индийское кино (HD)")
        ),
        category(
            718, "UHD Video",
            CatalogCategory(775, "Классика мирового кино (UHD)"),
            CatalogCategory(1457, "Зарубежное кино (UHD)"),
            CatalogCategory(1940, "Наше кино (UHD)"),
            CatalogCategory(272, "Азиатские фильмы (UHD)"),
            CatalogCategory(271, "Арт-хаус и авторское кино (UHD)")
        ),
        category(
            4, "Мультфильмы",
            CatalogCategory(84, "Мультфильмы (UHD)"),
            CatalogCategory(2343, "Отечественные мультфильмы (HD)"),
            CatalogCategory(930, "Иностранные мультфильмы (HD)"),
            CatalogCategory(208, "Отечественные мультфильмы"),
            CatalogCategory(539, "Отечественные полнометражные мультфильмы"),
            CatalogCategory(209, "Иностранные мультфильмы"),
            CatalogCategory(822, "Сборники мультфильмов")
        ),
        category(
            921, "Мультсериалы",
            CatalogCategory(815, "Мультсериалы (SD)"),
            CatalogCategory(816, "Мультсериалы (DVD)"),
            CatalogCategory(1460, "Мультсериалы (HD)"),
            CatalogCategory(498, "Мультсериалы (UHD)")
        ),
        category(
            33, "Аниме",
            CatalogCategory(1106, "Онгоинги (HD)"),
            CatalogCategory(1105, "Аниме (HD)"),
            CatalogCategory(599, "Аниме (DVD)"),
            CatalogCategory(1389, "Аниме (SD)")
        )
    )

    val SERIES: List<CatalogCategory> = listOf(
        category(
            9, "Русские сериалы",
            CatalogCategory(812, "Русские сериалы (UHD)"),
            CatalogCategory(81, "Русские сериалы (HD)"),
            CatalogCategory(920, "Русские сериалы (DVD)")
        ),
        category(
            189, "Зарубежные сериалы",
            CatalogCategory(842, "Новинки и сериалы в стадии показа"),
            CatalogCategory(235, "Сериалы США и Канады"),
            CatalogCategory(242, "Сериалы Великобритании"),
            CatalogCategory(819, "Скандинавские сериалы"),
            CatalogCategory(1102, "Европейские сериалы"),
            CatalogCategory(489, "Сериалы Ближнего Зарубежья")
        ),
        category(
            2366, "Зарубежные сериалы (HD)",
            CatalogCategory(1803, "Новинки и сериалы в стадии показа (HD)"),
            CatalogCategory(266, "Сериалы США и Канады (HD)"),
            CatalogCategory(193, "Сериалы Великобритании (HD)"),
            CatalogCategory(1459, "Европейские сериалы (HD)")
        ),
        category(
            119, "Зарубежные сериалы (UHD)",
            CatalogCategory(1171, "Новинки и сериалы в стадии показа (UHD)"),
            CatalogCategory(1669, "Сериалы США и Канады (UHD)")
        ),
        category(
            911, "Сериалы Латинской Америки, Турции и Индии",
            CatalogCategory(704, "Сериалы Турции"),
            CatalogCategory(1301, "Сериалы Индии"),
            CatalogCategory(1574, "Сериалы с озвучкой")
        ),
        category(
            2100, "Азиатские сериалы",
            CatalogCategory(820, "Азиатские сериалы (UHD)"),
            CatalogCategory(915, "Корейские сериалы"),
            CatalogCategory(1242, "Корейские сериалы (HD)"),
            CatalogCategory(717, "Китайские сериалы"),
            CatalogCategory(1939, "Японские сериалы")
        )
    )

    fun byType(type: ContentType): List<CatalogCategory> = when (type) {
        ContentType.MOVIE -> MOVIES
        ContentType.SERIES -> SERIES
    }

    fun contains(type: ContentType, forumId: Int): Boolean =
        byType(type).any { section ->
            section.forumId == forumId || section.children.any { it.forumId == forumId }
        }

    private fun category(forumId: Int, title: String, vararg children: CatalogCategory) =
        CatalogCategory(forumId, title, children.toList())
}
