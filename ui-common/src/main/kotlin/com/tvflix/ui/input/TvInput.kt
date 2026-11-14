package com.tvflix.ui.input

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type

fun isTvActivationKeyEvent(key: Key, type: KeyEventType): Boolean =
    type == KeyEventType.KeyUp &&
        (key == Key.Enter || key == Key.NumPadEnter || key == Key.DirectionCenter)

fun Modifier.tvActivate(onActivate: () -> Unit): Modifier = onKeyEvent { event ->
    if (isTvActivationKeyEvent(event.key, event.type)) {
        onActivate()
        true
    } else {
        false
    }
}

fun Modifier.tvBack(onBack: () -> Unit): Modifier = onPreviewKeyEvent { event ->
    if (event.type == KeyEventType.KeyUp && (event.key == Key.Escape || event.key == Key.Backspace)) {
        onBack()
        true
    } else {
        false
    }
}
