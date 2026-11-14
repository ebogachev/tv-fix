package com.tvflix.android.server

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class TorrServerAssetsTest {
    @Test
    fun selectsArm64Binary() {
        assertEquals(
            "torrserver/torrserver-arm64",
            TorrServerAssets.select(listOf("arm64-v8a", "armeabi-v7a"))
        )
    }

    @Test
    fun selectsArm7BinaryWhenArm64IsUnavailable() {
        assertEquals(
            "torrserver/torrserver-arm7",
            TorrServerAssets.select(listOf("armeabi-v7a"))
        )
    }

    @Test
    fun rejectsUnsupportedAbi() {
        assertFailsWith<IllegalArgumentException> {
            TorrServerAssets.select(listOf("x86_64"))
        }
    }
}
