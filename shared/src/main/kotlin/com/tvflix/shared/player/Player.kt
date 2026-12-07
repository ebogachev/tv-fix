package com.tvflix.shared.player

interface Player {
    suspend fun play(streamUrl: String, title: String)

    suspend fun play(streamUrl: String, title: String, startPositionSeconds: Long) {
        play(streamUrl, title)
    }

    /** Плейлист из нескольких файлов; по умолчанию играется только первый. */
    suspend fun play(
        streamUrls: List<String>,
        title: String,
        startPositionSeconds: Long = 0,
        itemTitles: List<String> = emptyList()
    ) {
        require(streamUrls.isNotEmpty()) { "Stream URL list must not be empty" }
        play(streamUrls.first(), title, startPositionSeconds)
    }

    suspend fun playbackPositionSeconds(): Long? = null

    suspend fun isPlaying(): Boolean? = null

    /** Индекс файла раздачи, который играется в плейлисте, если плеер это сообщает. */
    suspend fun playlistFileIndex(): Int? = null

    suspend fun stop()
}
