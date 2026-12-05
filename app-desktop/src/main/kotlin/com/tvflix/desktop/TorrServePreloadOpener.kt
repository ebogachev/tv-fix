package com.tvflix.desktop

import com.tvflix.engine.TorrServeEngineRepository
import com.tvflix.ui.player.PreloadHandle
import com.tvflix.ui.player.PreloadOpener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URI
import java.io.InputStream
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

class TorrServePreloadOpener(
    private val engine: TorrServeEngineRepository
) : PreloadOpener {
    override suspend fun open(hash: String, fileIndex: Int): PreloadHandle = withContext(Dispatchers.IO) {
        val connection = URI.create(engine.preloadUrl(hash, fileIndex)).toURL().openConnection() as HttpURLConnection
        connection.connectTimeout = 30_000
        connection.readTimeout = 300_000
        connection.connect()
        val inputRef = AtomicReference<InputStream?>(null)
        val closed = AtomicBoolean(false)
        val reader = Thread {
            try {
                val input = connection.inputStream
                inputRef.set(input)
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                while (!closed.get() && input.read(buffer) >= 0) {
                    // Consuming the response drives TorrServe preload mode.
                }
            } catch (_: Exception) {
                if (!closed.get()) connection.disconnect()
            }
        }
        reader.name = "tvflix-preload-$hash-$fileIndex"
        reader.isDaemon = true
        reader.start()
        PreloadHandle {
            if (closed.compareAndSet(false, true)) {
                try {
                    inputRef.get()?.close()
                } catch (_: Exception) {
                }
                connection.disconnect()
            }
        }
    }
}
