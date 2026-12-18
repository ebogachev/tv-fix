package com.tvflix.desktop.gamepad

import com.tvflix.desktop.DesktopPaths
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.awt.Robot
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

interface GamepadActionHandler {
    fun isPlaying(): Boolean
    fun perform(action: GamepadAppAction)
}

/** Отправляет клавиши в активное окно: в TV-Flix или во внешний плеер (VLC/mpv). */
class RobotKeySender {
    private val robot: Robot? = try {
        Robot()
    } catch (_: Throwable) {
        null
    }

    fun send(awtKeyCode: Int) {
        val robot = robot ?: return
        try {
            robot.keyPress(awtKeyCode)
            robot.keyRelease(awtKeyCode)
        } catch (_: Throwable) {
        }
    }
}

class GamepadController(
    private val keySender: RobotKeySender = RobotKeySender(),
    private val actionHandler: GamepadActionHandler
) {
    private val mutableActive = MutableStateFlow(false)
    val active: StateFlow<Boolean> = mutableActive.asStateFlow()

    private val scheduler = Executors.newSingleThreadScheduledExecutor { runnable ->
        Thread(runnable, "tvflix-gamepad-repeat").apply { isDaemon = true }
    }
    private val repeatTasks = mutableMapOf<GamepadDirection, ScheduledFuture<*>>()

    fun onEvent(event: GamepadEvent) {
        mutableActive.value = true
        logEvent(event)
        when (event) {
            is GamepadEvent.Direction -> onDirection(event)
            is GamepadEvent.Button -> if (event.pressed) onButton(event.button)
        }
    }

    private fun logEvent(event: GamepadEvent) {
        runCatching {
            val text = when (event) {
                is GamepadEvent.Button -> "button ${event.button} pressed=${event.pressed}"
                is GamepadEvent.Direction -> "direction ${event.direction} pressed=${event.pressed}"
            }
            File(logPath).appendText("${System.currentTimeMillis()} $text playing=${actionHandler.isPlaying()}\n")
        }
    }

    fun stop() {
        synchronized(repeatTasks) {
            repeatTasks.values.forEach { it.cancel(false) }
            repeatTasks.clear()
        }
        scheduler.shutdownNow()
    }

    private fun onDirection(event: GamepadEvent.Direction) {
        val command = GamepadCommandMapping.direction(event.direction)
        if (!event.pressed) {
            synchronized(repeatTasks) {
                repeatTasks.remove(event.direction)?.cancel(false)
            }
            return
        }
        keySender.send(command.awtKeyCode)
        val task = scheduler.scheduleWithFixedDelay(
            { keySender.send(command.awtKeyCode) },
            REPEAT_INITIAL_DELAY_MS, REPEAT_INTERVAL_MS, TimeUnit.MILLISECONDS
        )
        synchronized(repeatTasks) {
            repeatTasks.put(event.direction, task)?.cancel(false)
        }
    }

    private fun onButton(button: GamepadButton) {
        when (val command = GamepadCommandMapping.button(button, actionHandler.isPlaying())) {
            is GamepadCommand.SendKey -> keySender.send(command.awtKeyCode)
            is GamepadCommand.AppAction -> actionHandler.perform(command.action)
            null -> Unit
        }
    }

    companion object {
        private const val REPEAT_INITIAL_DELAY_MS = 400L
        private const val REPEAT_INTERVAL_MS = 120L
        private val logPath = File(DesktopPaths.current().logDir, "gamepad.log").path
    }
}
