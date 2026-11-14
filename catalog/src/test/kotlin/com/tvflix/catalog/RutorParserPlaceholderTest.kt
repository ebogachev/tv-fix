package com.tvflix.catalog

import kotlin.test.Test
import kotlin.test.assertTrue

class RutorParserPlaceholderTest {
    @Test
    fun fixturesDirExists() {
        val url = javaClass.classLoader.getResource("fixtures/FIXTURES-README.md")
        assertTrue(url != null, "fixtures dir should exist")
    }
}
