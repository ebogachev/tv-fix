package com.tvflix.ui.player

import com.tvflix.shared.model.TorrentFile

data class PlaybackHistoryEntry(
    val itemId: String,
    val file: TorrentFile,
    val positionSeconds: Long
)

interface PlaybackHistoryStore {
    fun get(itemId: String): PlaybackHistoryEntry?
    fun save(entry: PlaybackHistoryEntry)
}

object NoopPlaybackHistoryStore : PlaybackHistoryStore {
    override fun get(itemId: String): PlaybackHistoryEntry? = null
    override fun save(entry: PlaybackHistoryEntry) = Unit
}
