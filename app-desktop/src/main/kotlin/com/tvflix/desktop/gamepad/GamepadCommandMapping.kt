package com.tvflix.desktop.gamepad

import java.awt.event.KeyEvent

enum class GamepadAppAction {
    OPEN_SEARCH, OPEN_SETTINGS, GO_HOME, NEXT_CONTENT_TYPE, STOP_PLAYBACK
}

sealed interface GamepadCommand {
    data class SendKey(val awtKeyCode: Int) : GamepadCommand
    data class AppAction(val action: GamepadAppAction) : GamepadCommand
}

/** Маппинг кнопок в команды отдельно для режима навигации и режима воспроизведения. */
object GamepadCommandMapping {
    fun direction(direction: GamepadDirection): GamepadCommand.SendKey = GamepadCommand.SendKey(
        when (direction) {
            GamepadDirection.UP -> KeyEvent.VK_UP
            GamepadDirection.DOWN -> KeyEvent.VK_DOWN
            GamepadDirection.LEFT -> KeyEvent.VK_LEFT
            GamepadDirection.RIGHT -> KeyEvent.VK_RIGHT
        }
    )

    fun button(button: GamepadButton, playing: Boolean): GamepadCommand? = if (playing) {
        when (button) {
            GamepadButton.A -> GamepadCommand.SendKey(KeyEvent.VK_SPACE)
            GamepadButton.B -> GamepadCommand.AppAction(GamepadAppAction.STOP_PLAYBACK)
            GamepadButton.START -> GamepadCommand.SendKey(KeyEvent.VK_F)
            GamepadButton.LB -> GamepadCommand.SendKey(KeyEvent.VK_LEFT)
            GamepadButton.RB -> GamepadCommand.SendKey(KeyEvent.VK_RIGHT)
            else -> null
        }
    } else {
        when (button) {
            GamepadButton.A -> GamepadCommand.SendKey(KeyEvent.VK_ENTER)
            GamepadButton.B -> GamepadCommand.SendKey(KeyEvent.VK_ESCAPE)
            GamepadButton.X -> GamepadCommand.AppAction(GamepadAppAction.OPEN_SEARCH)
            GamepadButton.Y -> GamepadCommand.AppAction(GamepadAppAction.NEXT_CONTENT_TYPE)
            GamepadButton.START -> GamepadCommand.AppAction(GamepadAppAction.OPEN_SETTINGS)
            GamepadButton.BACK -> GamepadCommand.AppAction(GamepadAppAction.GO_HOME)
            GamepadButton.LB -> GamepadCommand.SendKey(KeyEvent.VK_PAGE_UP)
            GamepadButton.RB -> GamepadCommand.SendKey(KeyEvent.VK_PAGE_DOWN)
            else -> null
        }
    }
}
