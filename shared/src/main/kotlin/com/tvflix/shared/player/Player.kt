package com.tvflix.shared.player

interface Player {
    suspend fun play(streamUrl: String, title: String)
    suspend fun stop()
}
