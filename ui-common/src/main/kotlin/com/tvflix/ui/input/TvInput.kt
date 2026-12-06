package com.tvflix.ui.input

import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp

val TvFocusColor = Color(0xFF66BBFF)

fun Modifier.tvFocusBorder(shape: Shape = RoundedCornerShape(8.dp)): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    onFocusChanged { focused = it.isFocused }
        .border(
            width = if (focused) 2.dp else 0.dp,
            color = if (focused) TvFocusColor else Color.Transparent,
            shape = shape
        )
}

fun isTvActivationKeyEvent(key: Key, type: KeyEventType): Boolean =
    type == KeyEventType.KeyUp &&
        (key == Key.Enter || key == Key.NumPadEnter || key == Key.DirectionCenter)

fun Modifier.tvActivate(onActivate: () -> Unit): Modifier = tvFocusBorder().onKeyEvent { event ->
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
