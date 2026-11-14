package com.tvflix.catalog

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

interface RutorClient {
    suspend fun fetchPage(url: String): String
}

class HttpRutorClient(
    private val mirrors: List<String> = listOf(DEFAULT_MIRROR),
    private val connectTimeoutMillis: Int = 10_000,
    private val readTimeoutMillis: Int = 20_000
) : RutorClient {
    init {
        require(mirrors.isNotEmpty()) { "At least one rutor mirror is required" }
    }

    override suspend fun fetchPage(url: String): String = withContext(Dispatchers.IO) {
        val candidates = if (url.startsWith("http://") || url.startsWith("https://")) {
            listOf(url)
        } else {
            mirrors.map { "${it.trimEnd('/')}/${url.trimStart('/')}" }
        }
        var lastFailure: IOException? = null
        for (candidate in candidates) {
            try {
                return@withContext fetch(candidate)
            } catch (failure: IOException) {
                lastFailure = failure
            }
        }
        throw lastFailure ?: IOException("No rutor mirrors configured")
    }

    private fun fetch(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        return try {
            connection.requestMethod = "GET"
            connection.instanceFollowRedirects = true
            connection.connectTimeout = connectTimeoutMillis
            connection.readTimeout = readTimeoutMillis
            connection.setRequestProperty("User-Agent", "TV-Flix/1.0")
            connection.setRequestProperty("Accept", "text/html,application/xhtml+xml")
            val status = connection.responseCode
            if (status !in 200..299) {
                throw IOException("Rutor returned HTTP $status for $url")
            }
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        const val DEFAULT_MIRROR = "https://rutor.org.in"
    }
}
