package com.tvflix.shared.mock

import com.tvflix.shared.catalog.CatalogRepository
import com.tvflix.shared.model.CatalogCategory
import com.tvflix.shared.model.CatalogFilter
import com.tvflix.shared.model.CatalogGenre
import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.CatalogPage
import com.tvflix.shared.model.ContentType
import com.tvflix.shared.model.Quality

class MockCatalogRepository : CatalogRepository {

    private val movies = (1..20).map {
        CatalogItem(
            id = "movie-$it",
            type = ContentType.MOVIE,
            title = "Тестовый фильм $it",
            year = 2026 - (it % 5),
            quality = Quality.FHD_1080,
            sizeBytes = 2L * 1024 * 1024 * 1024,
            seeds = 100 + it,
            magnet = "magnet:?xt=urn:btih:mock$it",
            posterUrl = "https://example.test/posters/movie-$it.jpg",
            description = "Описание тестового фильма $it",
            originalTitle = "Test Movie $it",
            country = "США",
            genres = listOf("боевик", "триллер"),
            durationMinutes = 90 + it,
            director = "Тестовый Режиссёр $it",
            cast = "Актёр Первый, Актриса Вторая, Актёр Третий",
            qualityLabel = "WEB-DLRip 1080p",
            leeches = 20 + it
        )
    }

    private val series = (1..15).map {
        CatalogItem(
            id = "series-$it",
            type = ContentType.SERIES,
            title = "Тестовый сериал $it",
            year = 2026 - (it % 4),
            quality = Quality.FHD_1080,
            sizeBytes = 6L * 1024 * 1024 * 1024,
            seeds = 50 + it,
            magnet = "magnet:?xt=urn:btih:mock-s$it",
            posterUrl = "https://example.test/posters/series-$it.jpg",
            description = "Описание тестового сериала $it",
            originalTitle = "Test Series $it",
            country = "Великобритания",
            genres = listOf("драма", "детектив"),
            durationMinutes = 45 + it,
            director = "Тестовый Шоураннер $it",
            cast = "Актриса Первой, Актёр Второй",
            qualityLabel = "HDTV 1080i",
            leeches = 5 + it
        )
    }

    override suspend fun itemsPage(type: ContentType, filter: CatalogFilter, page: Int): CatalogPage {
        require(page >= 1) { "Page must be positive" }
        val source = if (type == ContentType.MOVIE) movies else series
        val filtered = when (filter) {
            is CatalogFilter.New -> source.sortedByDescending { it.seeds }
            is CatalogFilter.Year -> source.filter { it.year == filter.year }
            is CatalogFilter.Genre -> source.filter { genreSlug(it) == filter.slug }
            is CatalogFilter.Forum -> source
        }
        val fromIndex = (page - 1) * PAGE_SIZE
        return CatalogPage(
            items = filtered.drop(fromIndex).take(PAGE_SIZE),
            page = page,
            hasNext = fromIndex + PAGE_SIZE < filtered.size
        )
    }

    private fun genreSlug(item: CatalogItem): String {
        val index = item.id.substringAfterLast('-').toInt() - 1
        return CatalogGenre.entries[index % CatalogGenre.entries.size].slug
    }

    override suspend fun details(item: CatalogItem): CatalogItem {
        val full = (movies + series).firstOrNull { it.id == item.id } ?: return item
        return full.copy(
            description = "${full.description}. Полное описание, догруженное со страницы раздачи."
        )
    }

    override fun categories(type: ContentType): List<CatalogCategory> =
        if (type == ContentType.MOVIE) movieCategories else seriesCategories

    override suspend fun years(type: ContentType): List<Int> {
        val source = if (type == ContentType.MOVIE) movies else series
        return source.mapNotNull { it.year }.distinct().sortedDescending()
    }

    override suspend fun search(query: String, type: ContentType?): List<CatalogItem> {
        return (movies + series)
            .filter { type == null || it.type == type }
            .filter { it.title.contains(query, ignoreCase = true) }
    }

    companion object {
        private const val PAGE_SIZE = 10

        private fun category(forumId: Int, title: String, vararg children: CatalogCategory) =
            CatalogCategory(forumId, title, children.toList())

        private val movieCategories = listOf(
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

        private val seriesCategories = listOf(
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
    }
}
