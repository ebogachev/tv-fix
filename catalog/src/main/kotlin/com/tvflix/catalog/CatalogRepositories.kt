package com.tvflix.catalog

import com.tvflix.shared.catalog.CatalogRepository
import com.tvflix.shared.model.CatalogSource

object CatalogRepositories {
    fun create(
        source: CatalogSource,
        rutrackerCookies: Map<String, String> = emptyMap(),
        rutrackerUserAgent: String = DEFAULT_USER_AGENT
    ): CatalogRepository = when (source) {
        CatalogSource.RUTOR -> RutorCatalogRepository(HttpRutorClient())
        CatalogSource.RUTRACKER -> RutrackerCatalogRepository(
            HttpRutrackerClient(cookies = rutrackerCookies, userAgent = rutrackerUserAgent)
        )
    }

    /**
     * GET index.php with the given cookies/UA: true when the page loads (HTTP 2xx)
     * and shows no Cloudflare challenge markers.
     */
    suspend fun checkRutrackerAccess(
        cookies: Map<String, String>,
        userAgent: String = DEFAULT_USER_AGENT
    ): Boolean {
        val html = try {
            HttpRutrackerClient(cookies = cookies, userAgent = userAgent).fetchPage("index.php")
        } catch (error: Exception) {
            return false
        }
        return !html.contains("Just a moment") && !html.contains("cf-chl")
    }

    // cf_clearance is bound to the User-Agent, so it must match the browser the cookies came from.
    private const val DEFAULT_USER_AGENT =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/131.0.0.0 Safari/537.36"
}
