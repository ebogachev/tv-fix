package com.tvflix.catalog

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.zip.GZIPInputStream

interface TorrentGamesClient {
    suspend fun fetchPage(url: String): String
    suspend fun fetchBytes(url: String): ByteArray
    suspend fun fetchSearch(query: String): String
}

class HttpTorrentGamesClient(
    private val mirrors: List<String> = listOf(DEFAULT_MIRROR),
    private val connectTimeoutMillis: Int = 10_000,
    private val readTimeoutMillis: Int = 20_000
) : TorrentGamesClient {
    init {
        require(mirrors.isNotEmpty()) { "At least one Torrent-Games mirror is required" }
    }

    override suspend fun fetchPage(url: String): String = withContext(Dispatchers.IO) {
        fetchCandidates(url, "text/html,application/xhtml+xml") { connection ->
            decodedStream(connection).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }
    }

    override suspend fun fetchBytes(url: String): ByteArray = withContext(Dispatchers.IO) {
        fetchCandidates(url, "application/x-bittorrent,application/octet-stream,*/*") { connection ->
            connection.inputStream.use { it.readBytes() }
        }
    }

    override suspend fun fetchSearch(query: String): String = withContext(Dispatchers.IO) {
        val body = "do=search&subaction=search&story=" +
            URLEncoder.encode(query, Charsets.UTF_8.name())
        fetchCandidates(
            SEARCH_PATH,
            "text/html,application/xhtml+xml",
            method = "POST",
            body = body.toByteArray(Charsets.UTF_8)
        ) { connection ->
            decodedStream(connection).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }
    }

    private fun decodedStream(connection: HttpURLConnection) =
        if (connection.contentEncoding.equals("gzip", ignoreCase = true)) {
            GZIPInputStream(connection.inputStream)
        } else {
            connection.inputStream
        }

    private fun <T> fetchCandidates(
        url: String,
        accept: String,
        method: String = "GET",
        body: ByteArray? = null,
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
                    connection.requestMethod = method
                    connection.instanceFollowRedirects = true
                    connection.connectTimeout = connectTimeoutMillis
                    connection.readTimeout = readTimeoutMillis
                    connection.setRequestProperty("User-Agent", "TV-Flix/1.0")
                    connection.setRequestProperty("Accept", accept)
                    if (body != null) {
                        connection.doOutput = true
                        connection.setRequestProperty(
                            "Content-Type",
                            "application/x-www-form-urlencoded; charset=UTF-8"
                        )
                        connection.setFixedLengthStreamingMode(body.size)
                        connection.outputStream.use { it.write(body) }
                    }
                    val status = connection.responseCode
                    if (status !in 200..299) {
                        throw IOException("Torrent-Games returned HTTP $status for $candidate")
                    }
                    return reader(connection)
                } finally {
                    connection.disconnect()
                }
            } catch (failure: IOException) {
                lastFailure = failure
            }
        }
        throw lastFailure ?: IOException("No Torrent-Games mirrors configured")
    }

    companion object {
        const val DEFAULT_MIRROR = "https://torrent-games.games"
        private const val SEARCH_PATH = "/index.php?do=search"
    }
}
