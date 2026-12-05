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
        CatalogSource.TORRENTGAMES -> TorrentGamesCatalogRepository(HttpTorrentGamesClient())
    }

    /**
     * GET viewforum.php with the given cookies/UA: true only when the page loads
     * (HTTP 2xx, no Cloudflare challenge) and shows a logged-in marker.
     * index.php is not suitable: it answers 200 even for anonymous sessions,
     * while forum pages return 403 once bb_data/cf_clearance go stale.
     */
    suspend fun checkRutrackerAccess(
        cookies: Map<String, String>,
        userAgent: String = DEFAULT_USER_AGENT
    ): Boolean {
        val html = try {
            HttpRutrackerClient(cookies = cookies, userAgent = userAgent)
                .fetchPage("viewforum.php?f=1950")
        } catch (error: Exception) {
            return false
        }
        return !html.contains("Just a moment") && !html.contains("cf-chl") && html.contains("Выход")
    }

    // cf_clearance is bound to the User-Agent, so it must match the browser the cookies came from.
    private const val DEFAULT_USER_AGENT =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/131.0.0.0 Safari/537.36"
}
