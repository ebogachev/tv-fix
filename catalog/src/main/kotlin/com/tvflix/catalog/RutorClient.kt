package com.tvflix.catalog

/** HTTP-слой rutor. Реализует агент 1. Домен — из конфигурируемого списка зеркал. */
interface RutorClient {
    /** Загрузить HTML страницы новинок или категории. */
    suspend fun fetchPage(url: String): String
}
