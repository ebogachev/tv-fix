package com.tvflix.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import com.tvflix.ui.input.tvActivate

/** Экранная клавиатура для ввода запроса геймпадом (D-pad + A). */
@Composable
fun OnScreenKeyboard(
    onChar: (Char) -> Unit,
    onBackspace: () -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
    firstKeyFocus: FocusRequester? = null,
    onLeaveUp: () -> Unit = {}
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        KEY_ROWS.forEachIndexed { rowIndex, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEachIndexed { columnIndex, char ->
                    KeyboardKey(
                        text = char.toString(),
                        onClick = { onChar(char) },
                        modifier = if (rowIndex == 0 && columnIndex == 0 && firstKeyFocus != null) {
                            Modifier.focusRequester(firstKeyFocus)
                        } else {
                            Modifier
                        },
                        onLeaveUp = if (rowIndex == 0) onLeaveUp else null
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            KeyboardKey("Пробел", wide = true) { onChar(' ') }
            KeyboardKey("⌫ Стереть", wide = true, onClick = onBackspace)
            KeyboardKey("Найти", wide = true, accent = true, onClick = onSearch)
        }
    }
}

@Composable
private fun KeyboardKey(
    text: String,
    wide: Boolean = false,
    accent: Boolean = false,
    modifier: Modifier = Modifier,
    onLeaveUp: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier.tvActivate(onClick).onKeyEvent { event ->
            if (onLeaveUp != null && event.type == KeyEventType.KeyUp &&
                event.key == Key.DirectionUp
            ) {
                onLeaveUp()
                true
            } else {
                false
            }
        },
        colors = ButtonDefaults.buttonColors(
            containerColor = if (accent) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.surfaceVariant
        ),
        contentPadding = PaddingValues(
            horizontal = if (wide) 20.dp else 12.dp,
            vertical = 6.dp
        )
    ) {
        Text(text)
    }
}

private val KEY_ROWS = listOf(
    "ЙЦУКЕНГШЩЗХЪ",
    "ФЫВАПРОЛДЖЭ",
    "ЯЧСМИТЬБЮ"
)
