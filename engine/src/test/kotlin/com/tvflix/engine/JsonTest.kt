package com.tvflix.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class JsonTest {
    @Test
    fun parsesTorrentResponseAndEscapedStrings() {
        val value = Json.parse(
            """
            {
              "hash": "abc123",
              "title": "Film \"Director's cut\"\n2026",
              "preloaded_bytes": 512,
              "preload_size": 1024,
              "download_speed": 12.5,
              "poster": null,
              "file_stats": [{"id": 2, "path": "folder/film.mkv", "length": 4096}]
            }
            """.trimIndent()
        ).asJsonObject()

        assertEquals("abc123", value.jsonString("hash"))
        assertEquals("Film \"Director's cut\"\n2026", value.jsonString("title"))
        assertEquals(512L, value.jsonLong("preloaded_bytes"))
        assertEquals(1024L, value.jsonLong("preload_size"))
        assertEquals(12.5, value["download_speed"])
        assertNull(value["poster"])
        val file = value["file_stats"].asJsonArray().single().asJsonObject()
        assertEquals(2L, file.jsonLong("id"))
        assertEquals("folder/film.mkv", file.jsonString("path"))
        assertEquals(4096L, file.jsonLong("length"))
    }

    @Test
    fun serializesNestedSettingsAndEscapesControlCharacters() {
        val json = Json.stringify(
            mapOf(
                "action" to "set",
                "sets" to mapOf("CacheSize" to 1024L, "FriendlyName" to "TV\n\"Flix\"")
            )
        )

        assertEquals(
            """{"action":"set","sets":{"CacheSize":1024,"FriendlyName":"TV\n\"Flix\""}}""",
            json
        )
        assertEquals(
            mapOf(
                "action" to "set",
                "sets" to mapOf("CacheSize" to 1024L, "FriendlyName" to "TV\n\"Flix\"")
            ),
            Json.parse(json)
        )
    }
}
