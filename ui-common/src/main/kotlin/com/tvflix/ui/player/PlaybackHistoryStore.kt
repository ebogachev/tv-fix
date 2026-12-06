package com.tvflix.ui.player

import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.TorrentFile

data class PlaybackHistoryEntry(
    val item: CatalogItem,
    val file: TorrentFile,
    val positionSeconds: Long,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    val itemId: String get() = item.id
}

interface PlaybackHistoryStore {
    fun get(itemId: String): PlaybackHistoryEntry?
    fun save(entry: PlaybackHistoryEntry)
    fun all(): List<PlaybackHistoryEntry> = emptyList()
    fun remove(itemId: String) = Unit
}

object NoopPlaybackHistoryStore : PlaybackHistoryStore {
    override fun get(itemId: String): PlaybackHistoryEntry? = null
    override fun save(entry: PlaybackHistoryEntry) = Unit
}
