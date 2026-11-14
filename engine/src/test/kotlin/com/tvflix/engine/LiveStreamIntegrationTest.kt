package com.tvflix.engine

import com.tvflix.shared.cache.CachePolicy
import com.tvflix.shared.model.CacheSettings
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.net.HttpURLConnection
import java.net.URL
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Живой интеграционный тест. Запуск:
 * TVFLIX_LIVE_TEST=1 TVFLIX_TORRSERVER_BINARY=$PWD/bin/TorrServer ./gradlew :engine:test --tests "*LiveStream*"
 * Требует запущенный или доступный TorrServe Server и интернет.
 */
class LiveStreamIntegrationTest {

    @Test
    fun dexterStreamPreloadsAndServesBytes() {
        if (System.getenv("TVFLIX_LIVE_TEST") != "1") return
        val magnet = "magnet:?xt=urn:btih:a45e8f16d37c842ebf75acffec172d870f479bf9"
        val repo = TorrServeEngineRepository()

        runBlocking {
            repo.startServer()
            val info = repo.add(magnet)
            println("Added torrent: ${info.hash} ${info.title}")
            repo.awaitMetadata(info.hash)

            val files = repo.files(info.hash)
            println("Files: ${files.map { "${it.index}: ${it.name} (${it.sizeBytes / 1024 / 1024} MB)" }}")
            assertTrue(files.isNotEmpty(), "no files in torrent")

            val video = files.filter {
                it.name.endsWith(".mkv") || it.name.endsWith(".mp4") || it.name.endsWith(".avi")
            }.maxByOrNull { it.sizeBytes } ?: files.maxBy { it.sizeBytes }

            val cache = CachePolicy.resolve(CacheSettings(), video.sizeBytes, Long.MAX_VALUE)
            println("Selected file ${video.name}, cache ${cache / 1024 / 1024} MB")
            repo.setCacheSizeBytes(cache)
            // setSettings перезапускает BT-клиент и дропает несохранённые торренты —
            // поэтому после смены кэша торрент добавляем заново.
            repo.add(magnet)
            repo.awaitMetadata(info.hash)

            // Preload в TorrServe запускается только при открытии /stream?preload;
            // режим preload не отдаёт видео (Content-Length: 0), поэтому после
            // заполнения кэша читаем play-URL.
            val preloadConn = URL(repo.preloadUrl(info.hash, video.index)).openConnection() as HttpURLConnection
            preloadConn.connectTimeout = 30_000
            preloadConn.readTimeout = 300_000
            val opener = Thread {
                try {
                    preloadConn.inputStream.use { it.readBytes() }
                } catch (e: Exception) {
                    println("Preload stream error: $e")
                }
            }
            opener.isDaemon = true
            opener.start()

            withTimeout(300_000) {
                repo.preloadProgress(info.hash).collect { p ->
                    println("Preload: ${(p * 100).toInt()}%")
                }
            }
            preloadConn.disconnect()

            val url = repo.streamUrl(info.hash, video.index)
            println("Stream URL: $url")
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 30_000
            conn.readTimeout = 60_000
            conn.setRequestProperty("Range", "bytes=0-65535")
            conn.inputStream.use { input ->
                val buf = ByteArray(64 * 1024)
                var total = 0
                while (total < buf.size) {
                    val n = input.read(buf, total, buf.size - total)
                    if (n <= 0) break
                    total += n
                }
                println("Read $total bytes from stream")
                assertTrue(total > 0, "stream returned no bytes")
            }
            conn.disconnect()

            repo.remove(info.hash)
        }
    }
}
