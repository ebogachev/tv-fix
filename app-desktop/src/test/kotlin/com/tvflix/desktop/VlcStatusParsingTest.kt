package com.tvflix.desktop

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class VlcStatusParsingTest {
    private val statusJson = """
        {
          "fullscreen": false,
          "time": 3725,
          "state": "playing",
          "information": {
            "category": {
              "meta": {
                "filename": "http://127.0.0.1:8090/stream/stream?link=abc123&index=7&play"
              }
            }
          }
        }
    """.trimIndent()

    @Test
    fun `время воспроизведения разбирается из статуса VLC`() {
        assertEquals(3725, ExternalProcessPlayer.parseTimeSeconds(statusJson))
    }

    @Test
    fun `индекс файла раздачи разбирается из имени текущего файла плейлиста`() {
        assertEquals(7, ExternalProcessPlayer.parseFileIndex(statusJson))
    }

    @Test
    fun `пустой или чужой ответ не ломает разбор`() {
        assertNull(ExternalProcessPlayer.parseTimeSeconds("{}"))
        assertNull(ExternalProcessPlayer.parseFileIndex("{}"))
        assertNull(ExternalProcessPlayer.parseFileIndex("""{"filename":"movie.mp4"}"""))
    }
}
