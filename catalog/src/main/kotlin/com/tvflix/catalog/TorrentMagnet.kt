package com.tvflix.catalog

import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

internal object TorrentMagnet {
    fun fromTorrent(torrent: ByteArray): String {
        val trackers = findTrackers(torrent).joinToString("") {
            "&tr=${URLEncoder.encode(it, StandardCharsets.UTF_8.name())}"
        }
        return "magnet:?xt=urn:btih:${infoHash(torrent)}$trackers"
    }

    private fun findTrackers(torrent: ByteArray): List<String> {
        if (torrent.firstOrNull()?.toInt()?.toChar() != 'd') invalid()
        val trackers = mutableListOf<String>()
        var index = 1
        while (index < torrent.size && torrent[index].toInt().toChar() != 'e') {
            val keyStart = index
            val valueStart = byteStringEnd(torrent, index)
            val key = torrent.copyOfRange(keyStart, valueStart).decodeToString()
            val valueEnd = valueEnd(torrent, valueStart)
            when {
                key.endsWith(":announce") -> trackers += decodeString(torrent, valueStart)
                key.endsWith(":announce-list") -> collectStrings(torrent, valueStart, trackers)
            }
            index = valueEnd
        }
        return trackers.filter { it.isNotBlank() }.distinct()
    }

    private fun collectStrings(data: ByteArray, start: Int, output: MutableList<String>) {
        var index = start + 1
        while (index < data.size && data[index].toInt().toChar() != 'e') {
            when (data[index].toInt().toChar()) {
                'l' -> collectStrings(data, index, output)
                in '0'..'9' -> output += decodeString(data, index)
                else -> invalid()
            }
            index = valueEnd(data, index)
        }
        if (index >= data.size) invalid()
    }

    private fun decodeString(data: ByteArray, start: Int): String {
        val end = byteStringEnd(data, start)
        val colon = data.copyOfRange(start, end).indexOfFirst { it.toInt().toChar() == ':' }
        return data.copyOfRange(start + colon + 1, end).decodeToString()
    }

    internal fun infoHash(torrent: ByteArray): String {
        val info = findInfoValue(torrent)
        return MessageDigest.getInstance("SHA-1").digest(info).joinToString("") {
            (it.toInt() and 0xff).toString(16).padStart(2, '0')
        }
    }

    private fun findInfoValue(torrent: ByteArray): ByteArray {
        if (torrent.firstOrNull()?.toInt()?.toChar() != 'd') invalid()
        var index = 1
        while (index < torrent.size && torrent[index].toInt().toChar() != 'e') {
            val keyStart = index
            val valueStart = byteStringEnd(torrent, index)
            val key = torrent.copyOfRange(keyStart, valueStart).decodeToString()
            val valueEnd = valueEnd(torrent, valueStart)
            if (key.endsWith(":info")) return torrent.copyOfRange(valueStart, valueEnd)
            index = valueEnd
        }
        throw IllegalArgumentException("Torrent info dictionary is missing")
    }

    private fun valueEnd(data: ByteArray, start: Int): Int {
        if (start >= data.size) invalid()
        return when (val marker = data[start].toInt().toChar()) {
            'i' -> {
                var end = start + 1
                while (end < data.size && data[end].toInt().toChar() != 'e') end++
                if (end >= data.size) invalid()
                end + 1
            }
            'l' -> listOrDictionaryEnd(data, start, false)
            'd' -> listOrDictionaryEnd(data, start, true)
            in '0'..'9' -> byteStringEnd(data, start)
            else -> throw IllegalArgumentException("Unsupported bencode marker '$marker'")
        }
    }

    private fun listOrDictionaryEnd(data: ByteArray, start: Int, dictionary: Boolean): Int {
        var index = start + 1
        while (index < data.size && data[index].toInt().toChar() != 'e') {
            if (dictionary) index = byteStringEnd(data, index)
            index = valueEnd(data, index)
        }
        if (index >= data.size) invalid()
        return index + 1
    }

    private fun byteStringEnd(data: ByteArray, start: Int): Int {
        var colon = start
        while (colon < data.size && data[colon].toInt().toChar() in '0'..'9') colon++
        if (colon == start || colon >= data.size || data[colon].toInt().toChar() != ':') invalid()
        val length = data.copyOfRange(start, colon).decodeToString().toIntOrNull() ?: invalid()
        val end = colon + 1 + length
        if (length < 0 || end > data.size) invalid()
        return end
    }

    private fun invalid(): Nothing = throw IllegalArgumentException("Invalid bencoded torrent")
}
