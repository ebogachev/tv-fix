package com.tvflix.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tvflix.ui.input.tvActivate

/** Экранная клавиатура для ввода запроса геймпадом (D-pad + A). */
@Composable
fun OnScreenKeyboard(
    onChar: (Char) -> Unit,
    onBackspace: () -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        KEY_ROWS.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { char ->
                    KeyboardKey(char.toString()) { onChar(char) }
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
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = Modifier.tvActivate(onClick),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (accent) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.surfaceVariant
        ),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = if (wide) 20.dp else 12.dp,
            vertical = 6.dp
        )
    ) {
        Text(text, modifier = Modifier.padding(0.dp))
    }
}

private val KEY_ROWS = listOf(
    "ЙЦУКЕНГШЩЗХЪ",
    "ФЫВАПРОЛДЖЭ",
    "ЯЧСМИТЬБЮ"
)
