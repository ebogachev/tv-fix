package com.tvflix.ui.input

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class GamepadHint(val button: String, val label: String)

val NavigationHints = listOf(
    GamepadHint("A", "выбрать"),
    GamepadHint("B", "назад"),
    GamepadHint("X", "поиск"),
    GamepadHint("Y", "фильмы/сериалы"),
    GamepadHint("LB/RB", "страницы"),
    GamepadHint("Start", "настройки")
)

val SearchHints = listOf(
    GamepadHint("A", "ввод/выбрать"),
    GamepadHint("B", "назад"),
    GamepadHint("D-pad", "клавиатура и результаты")
)

val PlaybackHints = listOf(
    GamepadHint("A", "пауза"),
    GamepadHint("B", "стоп"),
    GamepadHint("←/→", "перемотка"),
    GamepadHint("↑/↓", "громкость"),
    GamepadHint("Start", "полный экран")
)

@Composable
fun GamepadHintsBar(hints: List<GamepadHint>, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth()
            .background(Color(0xFF171A21))
            .padding(horizontal = 24.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        hints.forEach { hint ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = hint.button,
                    color = Color(0xFF101218),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier
                        .background(TvFocusColor, RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                )
                Text(
                    text = hint.label,
                    color = Color(0xFFC7D5E0),
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}
