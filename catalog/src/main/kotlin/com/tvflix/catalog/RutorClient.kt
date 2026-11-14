package com.tvflix.catalog

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

interface RutorClient {
    suspend fun fetchPage(url: String): String
    suspend fun fetchBytes(url: String): ByteArray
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
        fetchCandidates(url, "text/html,application/xhtml+xml") { connection ->
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        }
    }

    override suspend fun fetchBytes(url: String): ByteArray = withContext(Dispatchers.IO) {
        fetchCandidates(url, "application/x-bittorrent,application/octet-stream,*/*") { connection ->
            connection.inputStream.use { it.readBytes() }
        }
    }

    private fun <T> fetchCandidates(
        url: String,
        accept: String,
        reader: (HttpURLConnection) -> T
    ): T {
        val candidates = if (url.startsWith("http://") || url.startsWith("https://")) {
            listOf(url)
        } else {
            mirrors.map { "${it.trimEnd('/')}/${url.trimStart('/')}" }
        }
        var lastFailure: IOException? = null
        for (candidate in candidates) {
            try {
                val connection = URL(candidate).openConnection() as HttpURLConnection
                try {
                    connection.requestMethod = "GET"
                    connection.instanceFollowRedirects = true
                    connection.connectTimeout = connectTimeoutMillis
                    connection.readTimeout = readTimeoutMillis
                    connection.setRequestProperty("User-Agent", "TV-Flix/1.0")
                    connection.setRequestProperty("Accept", accept)
                    val status = connection.responseCode
                    if (status !in 200..299) {
                        throw IOException("Rutor returned HTTP $status for $candidate")
                    }
                    return reader(connection)
                } finally {
                    connection.disconnect()
                }
            } catch (failure: IOException) {
                lastFailure = failure
            }
        }
        throw lastFailure ?: IOException("No rutor mirrors configured")
    }

    companion object {
        const val DEFAULT_MIRROR = "https://rutor.org.in"
    }
}
