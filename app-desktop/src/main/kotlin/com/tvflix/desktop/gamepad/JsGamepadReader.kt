package com.tvflix.desktop.gamepad

import java.io.File
import java.io.IOException
import java.io.InputStream

/**
 * Читает события геймпада из Linux joystick API (/dev/input/jsN).
 * В Game Mode Steam Deck предоставляет виртуальный Xbox-контроллер.
 */
class JsGamepadReader(
    private val devicePaths: List<String> = listOf("/dev/input/js0", "/dev/input/js1"),
    private val onEvent: (GamepadEvent) -> Unit
) {
    @Volatile
    private var running = false
    private var thread: Thread? = null

    fun start() {
        if (running) return
        running = true
        thread = Thread({ runLoop() }, "tvflix-gamepad").apply {
            isDaemon = true
            start()
        }
    }

    fun stop() {
        running = false
        thread?.interrupt()
        thread = null
    }

    private fun runLoop() {
        val parser = JsEventParser()
        while (running) {
            val device = devicePaths.map(::File).firstOrNull { it.exists() && it.canRead() }
            if (device == null) {
                sleepQuietly(2000)
                continue
            }
            try {
                device.inputStream().buffered().use { input ->
                    val event = ByteArray(EVENT_SIZE)
                    while (running) {
                        if (!readFully(input, event)) break
                        parser.parse(event).forEach(onEvent)
                    }
                }
            } catch (_: IOException) {
            } catch (_: InterruptedException) {
                return
            }
            if (running) sleepQuietly(1000)
        }
    }

    private fun readFully(input: InputStream, buffer: ByteArray): Boolean {
        var offset = 0
        while (offset < buffer.size) {
            val read = input.read(buffer, offset, buffer.size - offset)
            if (read < 0) return false
            offset += read
        }
        return true
    }

    private fun sleepQuietly(millis: Long) {
        try {
            Thread.sleep(millis)
        } catch (_: InterruptedException) {
        }
    }

    companion object {
        const val EVENT_SIZE = 8
    }
}

/** Разбор struct js_event: u32 time, s16 value, u8 type, u8 number (little endian). */
class JsEventParser {
    private val dpadState = mutableMapOf<Int, GamepadDirection>()
    private val stickState = mutableMapOf<Int, GamepadDirection>()

    fun parse(bytes: ByteArray): List<GamepadEvent> {
        val value = ((bytes[5].toInt() and 0xFF) shl 8) or (bytes[4].toInt() and 0xFF)
        val signedValue = value.toShort().toInt()
        val type = bytes[6].toInt() and 0x7F
        val number = bytes[7].toInt() and 0xFF
        return when (type) {
            TYPE_BUTTON -> XboxMapping.button(number)
                ?.let { listOf(GamepadEvent.Button(it, signedValue != 0)) }
                ?: emptyList()
            TYPE_AXIS -> when {
                XboxMapping.isDpadAxis(number) -> axisEvents(
                    dpadState, number, XboxMapping.dpadDirection(number, signedValue)
                )
                XboxMapping.isLeftStickAxis(number) -> axisEvents(
                    stickState, number, XboxMapping.stickDirection(number, signedValue)
                )
                else -> emptyList()
            }
            else -> emptyList()
        }
    }

    private fun axisEvents(
        state: MutableMap<Int, GamepadDirection>,
        axis: Int,
        direction: GamepadDirection?
    ): List<GamepadEvent> {
        val previous = state[axis]
        if (previous == direction) return emptyList()
        if (direction == null) state.remove(axis) else state[axis] = direction
        return listOfNotNull(
            previous?.let { GamepadEvent.Direction(it, false) },
            direction?.let { GamepadEvent.Direction(it, true) }
        )
    }

    companion object {
        private const val TYPE_BUTTON = 0x01
        private const val TYPE_AXIS = 0x02
    }
}
