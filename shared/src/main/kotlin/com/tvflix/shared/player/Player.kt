package com.tvflix.shared.player

interface Player {
    suspend fun play(streamUrl: String, title: String)

    suspend fun play(streamUrl: String, title: String, startPositionSeconds: Long) {
        play(streamUrl, title)
    }

    suspend fun playbackPositionSeconds(): Long? = null

    suspend fun isPlaying(): Boolean? = null

    suspend fun stop()
}
