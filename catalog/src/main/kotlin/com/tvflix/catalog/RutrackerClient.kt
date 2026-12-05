package com.tvflix.catalog

import java.io.IOException
import java.net.HttpURLConnection
import java.nio.charset.Charset
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class RutrackerAuthExpiredException(message: String) : IOException(message)

interface RutrackerClient {
    suspend fun fetchPage(url: String): String
    suspend fun fetchBytes(url: String): ByteArray
}

class HttpRutrackerClient(
    private val cookies: Map<String, String>,
    private val userAgent: String,
    private val mirrors: List<String> = DEFAULT_MIRRORS,
    private val connectTimeoutMillis: Int = 10_000,
    private val readTimeoutMillis: Int = 20_000
) : RutrackerClient {
    init {
        require(mirrors.isNotEmpty()) { "At least one rutracker mirror is required" }
    }

    override suspend fun fetchPage(url: String): String = withContext(Dispatchers.IO) {
        fetchCandidates(url, "text/html,application/xhtml+xml") { connection ->
            connection.inputStream.bufferedReader(responseCharset(connection)).use { it.readText() }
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
            val path = url.trimStart('/').let { if (it.startsWith("forum/")) it else "forum/$it" }
            mirrors.map { "${it.trimEnd('/')}/$path" }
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
                    connection.setRequestProperty("User-Agent", userAgent)
                    connection.setRequestProperty("Accept", accept)
                    if (cookies.isNotEmpty()) {
                        connection.setRequestProperty("Cookie", cookieHeader())
                    }
                    val status = connection.responseCode
                    if (status == HttpURLConnection.HTTP_FORBIDDEN) {
                        throw RutrackerAuthExpiredException(
                            "Rutracker returned HTTP 403 for $candidate — refresh bb_data/cf_clearance cookies"
                        )
                    }
                    if (status !in 200..299) {
                        throw IOException("Rutracker returned HTTP $status for $candidate")
                    }
                    return reader(connection)
                } finally {
                    connection.disconnect()
                }
            } catch (expired: RutrackerAuthExpiredException) {
                throw expired
            } catch (failure: IOException) {
                lastFailure = failure
            }
        }
        throw lastFailure ?: IOException("No rutracker mirrors configured")
    }

    private fun cookieHeader(): String =
        cookies.entries.joinToString("; ") { (name, value) -> "$name=$value" }

    private fun responseCharset(connection: HttpURLConnection): Charset {
        val declared = charsetRegex.find(connection.contentType.orEmpty())
            ?.groupValues?.get(1)
            ?.trim('"', ' ')
        return declared?.let { runCatching { charset(it) }.getOrNull() } ?: DEFAULT_CHARSET
    }

    companion object {
        val DEFAULT_MIRRORS = listOf("https://rutracker.org", "https://rutracker.net")
        private val charsetRegex = Regex("(?i)charset=([^;]+)")
        private val DEFAULT_CHARSET = charset("windows-1251")
    }
}
