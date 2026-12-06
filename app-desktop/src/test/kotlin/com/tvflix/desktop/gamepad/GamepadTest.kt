package com.tvflix.desktop.gamepad

import java.awt.event.KeyEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class JsEventParserTest {
    private fun event(type: Int, number: Int, value: Int): ByteArray = byteArrayOf(
        0, 0, 0, 0,
        (value and 0xFF).toByte(),
        ((value shr 8) and 0xFF).toByte(),
        type.toByte(),
        number.toByte()
    )

    @Test
    fun `кнопка A разбирается как нажатие и отпускание`() {
        val parser = JsEventParser()
        assertEquals(
            listOf(GamepadEvent.Button(GamepadButton.A, true)),
            parser.parse(event(0x01, 0, 1))
        )
        assertEquals(
            listOf(GamepadEvent.Button(GamepadButton.A, false)),
            parser.parse(event(0x01, 0, 0))
        )
    }

    @Test
    fun `D-pad вправо и отпускание`() {
        val parser = JsEventParser()
        assertEquals(
            listOf(GamepadEvent.Direction(GamepadDirection.RIGHT, true)),
            parser.parse(event(0x02, 6, 32767))
        )
        assertEquals(
            listOf(GamepadEvent.Direction(GamepadDirection.RIGHT, false)),
            parser.parse(event(0x02, 6, 0))
        )
        assertTrue(parser.parse(event(0x02, 6, 0)).isEmpty())
    }

    @Test
    fun `стик ниже мёртвой зоны игнорируется`() {
        val parser = JsEventParser()
        assertTrue(parser.parse(event(0x02, 0, 5000)).isEmpty())
    }

    @Test
    fun `стик вверх при отрицательном значении оси Y`() {
        val parser = JsEventParser()
        assertEquals(
            listOf(GamepadEvent.Direction(GamepadDirection.UP, true)),
            parser.parse(event(0x02, 1, -32767))
        )
    }

    @Test
    fun `смена направления стика без нуля отпускает старое направление`() {
        val parser = JsEventParser()
        parser.parse(event(0x02, 0, -32767))
        assertEquals(
            listOf(
                GamepadEvent.Direction(GamepadDirection.LEFT, false),
                GamepadEvent.Direction(GamepadDirection.RIGHT, true)
            ),
            parser.parse(event(0x02, 0, 32767))
        )
    }

    @Test
    fun `событие инициализации устройства обрабатывается`() {
        val parser = JsEventParser()
        assertEquals(
            listOf(GamepadEvent.Button(GamepadButton.B, true)),
            parser.parse(event(0x81, 1, 1))
        )
    }
}

class GamepadCommandMappingTest {
    @Test
    fun `в режиме навигации A это Enter, B это Escape`() {
        assertEquals(
            GamepadCommand.SendKey(KeyEvent.VK_ENTER),
            GamepadCommandMapping.button(GamepadButton.A, playing = false)
        )
        assertEquals(
            GamepadCommand.SendKey(KeyEvent.VK_ESCAPE),
            GamepadCommandMapping.button(GamepadButton.B, playing = false)
        )
    }

    @Test
    fun `в плеере A это пауза, B останавливает воспроизведение`() {
        assertEquals(
            GamepadCommand.SendKey(KeyEvent.VK_SPACE),
            GamepadCommandMapping.button(GamepadButton.A, playing = true)
        )
        assertEquals(
            GamepadCommand.AppAction(GamepadAppAction.STOP_PLAYBACK),
            GamepadCommandMapping.button(GamepadButton.B, playing = true)
        )
    }

    @Test
    fun `X открывает поиск, Start настройки, Select домашний экран`() {
        assertEquals(
            GamepadCommand.AppAction(GamepadAppAction.OPEN_SEARCH),
            GamepadCommandMapping.button(GamepadButton.X, playing = false)
        )
        assertEquals(
            GamepadCommand.AppAction(GamepadAppAction.OPEN_SETTINGS),
            GamepadCommandMapping.button(GamepadButton.START, playing = false)
        )
        assertEquals(
            GamepadCommand.AppAction(GamepadAppAction.GO_HOME),
            GamepadCommandMapping.button(GamepadButton.BACK, playing = false)
        )
    }

    @Test
    fun `в плеере Start переключает полный экран`() {
        assertEquals(
            GamepadCommand.SendKey(KeyEvent.VK_F),
            GamepadCommandMapping.button(GamepadButton.START, playing = true)
        )
    }

    @Test
    fun `неизвестные кнопки в плеере игнорируются`() {
        assertNull(GamepadCommandMapping.button(GamepadButton.X, playing = true))
        assertNull(GamepadCommandMapping.button(GamepadButton.LEFT_STICK, playing = false))
    }

    @Test
    fun `направления преобразуются в стрелки`() {
        assertEquals(
            GamepadCommand.SendKey(KeyEvent.VK_UP),
            GamepadCommandMapping.direction(GamepadDirection.UP)
        )
        assertEquals(
            GamepadCommand.SendKey(KeyEvent.VK_DOWN),
            GamepadCommandMapping.direction(GamepadDirection.DOWN)
        )
    }
}
