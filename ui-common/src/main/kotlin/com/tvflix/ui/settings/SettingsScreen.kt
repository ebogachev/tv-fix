package com.tvflix.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import com.tvflix.ui.details.formatBytes
import com.tvflix.ui.input.tvActivate
import com.tvflix.ui.input.tvBack

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    fileSizeBytes: Long,
    resolvedCacheBytes: Long,
    onAutoChanged: (Boolean) -> Unit,
    onManualMbChanged: (Int) -> Unit,
    onBack: () -> Unit
) {
    val backFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { backFocus.requestFocus() }

    Column(
        modifier = Modifier.fillMaxSize().padding(40.dp).tvBack(onBack),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        TextButton(
            onClick = onBack,
            modifier = Modifier.focusRequester(backFocus).tvActivate(onBack)
        ) { Text("← Назад") }
        Text("Настройки", style = MaterialTheme.typography.headlineLarge)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Авто кэш (по размеру файла)", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (state.settings.auto) "Размер выбирается автоматически"
                    else "Используется ручной размер",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(24.dp))
            Switch(
                checked = state.settings.auto,
                onCheckedChange = onAutoChanged,
                modifier = Modifier.tvActivate { onAutoChanged(!state.settings.auto) }
            )
        }
        Column {
            Text("Размер кэша: ${state.settings.manualMb} МБ", style = MaterialTheme.typography.titleMedium)
            Slider(
                value = state.settings.manualMb.toFloat(),
                onValueChange = { onManualMbChanged(it.toInt()) },
                valueRange = 16f..512f,
                steps = 495,
                enabled = !state.settings.auto,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Text("Свободно на диске: ${formatBytes(state.freeDiskBytes)}", style = MaterialTheme.typography.titleMedium)
        Text(
            "Итоговый размер кэша: ${formatBytes(resolvedCacheBytes)}",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary
        )
    }
}
