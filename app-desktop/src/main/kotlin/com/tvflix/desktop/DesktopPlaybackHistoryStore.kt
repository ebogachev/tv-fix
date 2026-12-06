package com.tvflix.desktop

import com.tvflix.shared.model.TorrentFile
import com.tvflix.ui.player.PlaybackHistoryEntry
import com.tvflix.ui.player.PlaybackHistoryStore
import java.io.File
import java.util.Base64
import java.util.Properties

class DesktopPlaybackHistoryStore(cacheDir: File) : PlaybackHistoryStore {
    private val storage = File(cacheDir, "playback-history.properties")
    private val entries = loadEntries().toMutableMap()

    @Synchronized
    override fun get(itemId: String): PlaybackHistoryEntry? = entries[itemId]

    @Synchronized
    override fun save(entry: PlaybackHistoryEntry) {
        entries[entry.itemId] = entry
        val properties = Properties()
        entries.values.forEach { saved ->
            val prefix = prefix(saved.itemId)
            properties.setProperty("$prefix.file.index", saved.file.index.toString())
            properties.setProperty("$prefix.file.name", saved.file.name)
            properties.setProperty("$prefix.file.size", saved.file.sizeBytes.toString())
            properties.setProperty("$prefix.position", saved.positionSeconds.toString())
        }
        storage.parentFile.mkdirs()
        storage.outputStream().use { properties.store(it, "TV-Flix playback history") }
    }

    private fun loadEntries(): Map<String, PlaybackHistoryEntry> {
        if (!storage.isFile) return emptyMap()
        val properties = Properties()
        runCatching { storage.inputStream().use { properties.load(it) } }
        return properties.stringPropertyNames()
            .filter { it.startsWith("entry.") && it.endsWith(".position") }
            .mapNotNull { positionKey ->
                val prefix = positionKey.removeSuffix(".position")
                val itemId = runCatching {
                    String(Base64.getUrlDecoder().decode(prefix.removePrefix("entry.")))
                }.getOrNull() ?: return@mapNotNull null
                val position = properties.getProperty(positionKey)?.toLongOrNull() ?: return@mapNotNull null
                val index = properties.getProperty("$prefix.file.index")?.toIntOrNull() ?: return@mapNotNull null
                val name = properties.getProperty("$prefix.file.name") ?: return@mapNotNull null
                val size = properties.getProperty("$prefix.file.size")?.toLongOrNull() ?: return@mapNotNull null
                itemId to PlaybackHistoryEntry(itemId, TorrentFile(index, name, size), position)
            }
            .toMap()
    }

    private fun prefix(itemId: String): String =
        "entry." + Base64.getUrlEncoder().withoutPadding().encodeToString(itemId.toByteArray())
}
