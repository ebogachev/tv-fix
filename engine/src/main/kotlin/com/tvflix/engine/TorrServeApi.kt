package com.tvflix.engine

import com.tvflix.shared.model.TorrentFile
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.nio.charset.StandardCharsets

internal data class TorrentStatus(
    val hash: String,
    val title: String,
    val files: List<TorrentFile>,
    val preloadedBytes: Long,
    val preloadSize: Long,
    val downloadSpeedBytesPerSecond: Long = 0,
    val connectedSeeds: Int = 0
)

internal interface TorrServeApi {
    fun echo(): String
    fun shutdown()
    fun add(magnet: String): TorrentStatus
    fun get(hash: String): TorrentStatus
    fun remove(hash: String)
    fun getSettings(): MutableMap<String, Any?>
    fun setSettings(settings: Map<String, Any?>)
}

internal class HttpTorrServeApi(
    baseUrl: String,
    private val connectTimeoutMillis: Int = 5_000,
    private val readTimeoutMillis: Int = 5_000
) : TorrServeApi {
    private val baseUrl = baseUrl.trimEnd('/')

    override fun echo(): String = request("GET", "/echo")

    override fun shutdown() {
        request("GET", "/shutdown")
    }

    override fun add(magnet: String): TorrentStatus {
        val body = Json.stringify(
            mapOf(
                "action" to "add",
                "hash" to "",
                "link" to magnet,
                "title" to "",
                "poster" to "",
                "category" to "",
                "data" to "",
                "save_to_db" to false
            )
        )
        return parseTorrent(request("POST", "/torrents", body))
    }

    override fun get(hash: String): TorrentStatus =
        parseTorrent(request("POST", "/torrents", actionWithHash("get", hash)))

    override fun remove(hash: String) {
        request("POST", "/torrents", actionWithHash("rem", hash))
    }

    override fun getSettings(): MutableMap<String, Any?> =
        Json.parse(request("POST", "/settings", Json.stringify(mapOf("action" to "get"))))
            .asJsonObject()
            .toMutableMap()

    override fun setSettings(settings: Map<String, Any?>) {
        val body = Json.stringify(mapOf("action" to "set", "sets" to settings))
        request("POST", "/settings", body)
    }

    private fun actionWithHash(action: String, hash: String): String =
        Json.stringify(mapOf("action" to action, "hash" to hash))

    private fun request(method: String, path: String, body: String? = null): String {
        val connection = URI.create("$baseUrl$path").toURL().openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = connectTimeoutMillis
            connection.readTimeout = readTimeoutMillis
            connection.setRequestProperty("Accept", "application/json")
            if (body != null) {
                val bytes = body.toByteArray(StandardCharsets.UTF_8)
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                connection.setFixedLengthStreamingMode(bytes.size)
                connection.outputStream.use { it.write(bytes) }
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                throw IOException("TorrServe $method $path returned HTTP $status: $response")
            }
            return response
        } finally {
            connection.disconnect()
        }
    }

    private fun parseTorrent(json: String): TorrentStatus {
        val torrent = Json.parse(json).asJsonObject()
        val hash = torrent.jsonString("hash")
        val files = torrent["file_stats"]?.asJsonArray().orEmpty().map { item ->
            val file = item.asJsonObject()
            TorrentFile(
                index = file.jsonLong("id").toInt(),
                name = file.jsonString("path"),
                sizeBytes = file.jsonLong("length")
            )
        }
        return TorrentStatus(
            hash = hash,
            title = torrent.jsonString("title").ifEmpty { torrent.jsonString("name", hash) },
            files = files,
            preloadedBytes = torrent.jsonLong("preloaded_bytes"),
            preloadSize = torrent.jsonLong("preload_size"),
            downloadSpeedBytesPerSecond = torrent.jsonLong("download_speed"),
            connectedSeeds = torrent.jsonLong("connected_seeders").toInt()
        )
    }
}
