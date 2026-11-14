package com.tvflix.ui.input

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TvInputTest {
    @Test
    fun `enter numpad enter and dpad center activate on key up`() {
        assertTrue(isTvActivationKeyEvent(Key.Enter, KeyEventType.KeyUp))
        assertTrue(isTvActivationKeyEvent(Key.NumPadEnter, KeyEventType.KeyUp))
        assertTrue(isTvActivationKeyEvent(Key.DirectionCenter, KeyEventType.KeyUp))
    }

    @Test
    fun `key down and navigation keys do not activate`() {
        assertFalse(isTvActivationKeyEvent(Key.Enter, KeyEventType.KeyDown))
        assertFalse(isTvActivationKeyEvent(Key.DirectionRight, KeyEventType.KeyUp))
        assertFalse(isTvActivationKeyEvent(Key.A, KeyEventType.KeyUp))
    }
}
