package com.tvflix.desktop.rutracker

import kotlin.test.Test
import kotlin.test.assertTrue

class RutrackerUserAgentTest {
    @Test
    fun `Windows browser uses Windows user agent`() {
        assertTrue(browserUserAgent("Windows 11").contains("Windows NT 10.0; Win64; x64"))
    }

    @Test
    fun `Linux browser keeps Linux user agent`() {
        assertTrue(browserUserAgent("Linux").contains("X11; Linux x86_64"))
    }
}
