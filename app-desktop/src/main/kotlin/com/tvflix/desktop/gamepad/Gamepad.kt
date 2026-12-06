package com.tvflix.desktop.gamepad

enum class GamepadButton { A, B, X, Y, LB, RB, BACK, START, LEFT_STICK, RIGHT_STICK }

enum class GamepadDirection { UP, DOWN, LEFT, RIGHT }

sealed interface GamepadEvent {
    data class Button(val button: GamepadButton, val pressed: Boolean) : GamepadEvent
    data class Direction(val direction: GamepadDirection, val pressed: Boolean) : GamepadEvent
}

/** Раскладка Xbox 360 / Steam Deck (Steam Input) для Linux joystick API. */
object XboxMapping {
    fun button(id: Int): GamepadButton? = when (id) {
        0 -> GamepadButton.A
        1 -> GamepadButton.B
        2 -> GamepadButton.X
        3 -> GamepadButton.Y
        4 -> GamepadButton.LB
        5 -> GamepadButton.RB
        6 -> GamepadButton.BACK
        7 -> GamepadButton.START
        9 -> GamepadButton.LEFT_STICK
        10 -> GamepadButton.RIGHT_STICK
        else -> null
    }

    fun dpadDirection(axis: Int, value: Int): GamepadDirection? = when {
        axis == 6 && value < 0 -> GamepadDirection.LEFT
        axis == 6 && value > 0 -> GamepadDirection.RIGHT
        axis == 7 && value < 0 -> GamepadDirection.UP
        axis == 7 && value > 0 -> GamepadDirection.DOWN
        else -> null
    }

    fun isDpadAxis(axis: Int): Boolean = axis == 6 || axis == 7

    fun stickDirection(axis: Int, value: Int, deadzone: Int = 20000): GamepadDirection? = when {
        axis == 0 && value < -deadzone -> GamepadDirection.LEFT
        axis == 0 && value > deadzone -> GamepadDirection.RIGHT
        axis == 1 && value < -deadzone -> GamepadDirection.UP
        axis == 1 && value > deadzone -> GamepadDirection.DOWN
        else -> null
    }

    fun isLeftStickAxis(axis: Int): Boolean = axis == 0 || axis == 1
}
