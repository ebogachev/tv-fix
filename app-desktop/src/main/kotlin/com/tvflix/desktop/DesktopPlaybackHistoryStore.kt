package com.tvflix.desktop

import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.ContentType
import com.tvflix.shared.model.Quality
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
    override fun all(): List<PlaybackHistoryEntry> =
        entries.values.sortedByDescending { it.updatedAtMillis }

    @Synchronized
    override fun save(entry: PlaybackHistoryEntry) {
        entries[entry.itemId] = entry
        persist()
    }

    @Synchronized
    override fun remove(itemId: String) {
        if (entries.remove(itemId) != null) persist()
    }

    private fun persist() {
        val properties = Properties()
        entries.values.forEach { saved ->
            val prefix = prefix(saved.itemId)
            properties.setProperty("$prefix.file.index", saved.file.index.toString())
            properties.setProperty("$prefix.file.name", saved.file.name)
            properties.setProperty("$prefix.file.size", saved.file.sizeBytes.toString())
            properties.setProperty("$prefix.position", saved.positionSeconds.toString())
            properties.setProperty("$prefix.updatedAt", saved.updatedAtMillis.toString())
            properties.setProperty("$prefix.item.type", saved.item.type.name)
            properties.setProperty("$prefix.item.title", saved.item.title)
            properties.setProperty("$prefix.item.year", saved.item.year?.toString() ?: "")
            properties.setProperty("$prefix.item.quality", saved.item.quality.name)
            properties.setProperty("$prefix.item.size", saved.item.sizeBytes.toString())
            properties.setProperty("$prefix.item.seeds", saved.item.seeds.toString())
            properties.setProperty("$prefix.item.magnet", saved.item.magnet)
            properties.setProperty("$prefix.item.poster", saved.item.posterUrl ?: "")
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
                val file = TorrentFile(index, name, size)
                // Записи старого формата без данных о раздаче сохраняем с именем файла вместо названия.
                val item = CatalogItem(
                    id = itemId,
                    type = enumOrDefault(properties.getProperty("$prefix.item.type"), ContentType.MOVIE),
                    title = properties.getProperty("$prefix.item.title") ?: name.substringAfterLast('/'),
                    year = properties.getProperty("$prefix.item.year")?.toIntOrNull(),
                    quality = enumOrDefault(properties.getProperty("$prefix.item.quality"), Quality.UNKNOWN),
                    sizeBytes = properties.getProperty("$prefix.item.size")?.toLongOrNull() ?: size,
                    seeds = properties.getProperty("$prefix.item.seeds")?.toIntOrNull() ?: 0,
                    magnet = properties.getProperty("$prefix.item.magnet") ?: "",
                    posterUrl = properties.getProperty("$prefix.item.poster")?.takeIf { it.isNotBlank() }
                )
                val updatedAt = properties.getProperty("$prefix.updatedAt")?.toLongOrNull() ?: 0L
                itemId to PlaybackHistoryEntry(item, file, position, updatedAt)
            }
            .toMap()
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(value: String?, default: T): T =
        value?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: default

    private fun prefix(itemId: String): String =
        "entry." + Base64.getUrlEncoder().withoutPadding().encodeToString(itemId.toByteArray())
}
