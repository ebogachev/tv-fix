package com.tvflix.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import com.tvflix.shared.model.CatalogSource
import com.tvflix.ui.formatBytes
import com.tvflix.ui.input.tvActivate
import com.tvflix.ui.input.tvBack

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    fileSizeBytes: Long,
    resolvedCacheBytes: Long,
    onAutoChanged: (Boolean) -> Unit,
    onManualMbChanged: (Int) -> Unit,
    onSourceChanged: (CatalogSource) -> Unit,
    onBbDataChanged: (String) -> Unit,
    onCfClearanceChanged: (String) -> Unit,
    onUserAgentChanged: (String) -> Unit,
    onCheckAccess: () -> Unit,
    onBack: () -> Unit,
    onBrowserLogin: (() -> Unit)? = null
) {
    val backFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { backFocus.requestFocus() }

    Column(
        modifier = Modifier.fillMaxSize().padding(40.dp).verticalScroll(rememberScrollState()).tvBack(onBack),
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
        SourceSection(
            state = state,
            onSourceChanged = onSourceChanged,
            onBbDataChanged = onBbDataChanged,
            onCfClearanceChanged = onCfClearanceChanged,
            onUserAgentChanged = onUserAgentChanged,
            onCheckAccess = onCheckAccess,
            onBrowserLogin = onBrowserLogin
        )
    }
}

@Composable
private fun SourceSection(
    state: SettingsUiState,
    onSourceChanged: (CatalogSource) -> Unit,
    onBbDataChanged: (String) -> Unit,
    onCfClearanceChanged: (String) -> Unit,
    onUserAgentChanged: (String) -> Unit,
    onCheckAccess: () -> Unit,
    onBrowserLogin: (() -> Unit)? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Источник каталога", style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CatalogSource.entries.forEach { source ->
                val label = when (source) {
                    CatalogSource.RUTOR -> "Rutor"
                    CatalogSource.RUTRACKER -> "RuTracker"
                    CatalogSource.TORRENTGAMES -> "Torrent-Games"
                }
                val selected = state.sourceSettings.source == source
                if (selected) {
                    Button(onClick = { onSourceChanged(source) }, modifier = Modifier.tvActivate { onSourceChanged(source) }) {
                        Text(label)
                    }
                } else {
                    TextButton(onClick = { onSourceChanged(source) }, modifier = Modifier.tvActivate { onSourceChanged(source) }) {
                        Text(label)
                    }
                }
            }
        }
        if (state.sourceSettings.source == CatalogSource.RUTRACKER) {
            if (onBrowserLogin != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Button(
                        onClick = onBrowserLogin,
                        modifier = Modifier.tvActivate { onBrowserLogin() }
                    ) {
                        Text("Войти через браузер")
                    }
                    state.browserLoginMessage?.let { message ->
                        Text(
                            message,
                            color = if (state.browserLoginIsError) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Text(
                    "Или вставьте cookies вручную из браузера, где выполнен вход на rutracker.org",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    "Вставьте cookies из браузера, где выполнен вход на rutracker.org",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            OutlinedTextField(
                value = state.sourceSettings.bbData,
                onValueChange = onBbDataChanged,
                label = { Text("bb_data") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(0.7f)
            )
            OutlinedTextField(
                value = state.sourceSettings.cfClearance,
                onValueChange = onCfClearanceChanged,
                label = { Text("cf_clearance") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(0.7f)
            )
            OutlinedTextField(
                value = state.sourceSettings.userAgent,
                onValueChange = onUserAgentChanged,
                label = { Text("User-Agent") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(0.7f)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Button(
                    onClick = onCheckAccess,
                    enabled = state.canCheckAccess,
                    modifier = Modifier.tvActivate { if (state.canCheckAccess) onCheckAccess() }
                ) {
                    Text("Проверить доступ")
                }
                when (state.accessCheck) {
                    AccessCheckState.Checking -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp))
                        Text("Проверка…")
                    }
                    AccessCheckState.Success -> Text("Доступ OK", color = MaterialTheme.colorScheme.primary)
                    AccessCheckState.Failure -> Text(
                        "Нет доступа — обновите cookies",
                        color = MaterialTheme.colorScheme.error
                    )
                    AccessCheckState.Idle -> Unit
                }
            }
        }
    }
}
