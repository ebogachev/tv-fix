package com.tvflix.ui.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.Quality
import com.tvflix.shared.model.TorrentFile
import com.tvflix.ui.input.tvActivate
import com.tvflix.ui.input.tvBack
import com.tvflix.ui.player.PlaybackUiState
import java.util.Locale

@Composable
fun DetailsScreen(
    item: CatalogItem,
    playbackState: PlaybackUiState,
    onWatch: () -> Unit,
    onFileSelected: (TorrentFile) -> Unit,
    onCancelPreload: () -> Unit,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val backFocus = remember { FocusRequester() }
    LaunchedEffect(item.id) { backFocus.requestFocus() }

    Column(
        modifier = Modifier.fillMaxSize().padding(40.dp).tvBack(onBack),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                onClick = onBack,
                modifier = Modifier.focusRequester(backFocus).tvActivate(onBack)
            ) { Text("← Назад") }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onOpenSettings, modifier = Modifier.tvActivate(onOpenSettings)) {
                Text("Настройки")
            }
        }
        Text(item.title, style = MaterialTheme.typography.headlineLarge)
        Text(
            item.description ?: "Описание отсутствует",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.fillMaxWidth(0.8f)
        )
        Spacer(Modifier.height(8.dp))
        Text("Сиды: ${item.seeds}", style = MaterialTheme.typography.titleMedium)
        Text("Размер: ${formatBytes(item.sizeBytes)}", style = MaterialTheme.typography.titleMedium)
        Text("Качество: ${qualityLabel(item.quality)}", style = MaterialTheme.typography.titleMedium)
        Button(
            onClick = onWatch,
            enabled = playbackState !is PlaybackUiState.Preloading,
            modifier = Modifier.tvActivate(onWatch)
        ) {
            Text("Смотреть")
        }
        if (playbackState is PlaybackUiState.Playing) {
            Text("Воспроизведение запущено", color = MaterialTheme.colorScheme.primary)
        }
        if (playbackState is PlaybackUiState.Error) {
            Text(playbackState.message, color = MaterialTheme.colorScheme.error)
        }
    }

    when (playbackState) {
        is PlaybackUiState.Preloading -> CacheLoadingDialog(playbackState, onCancelPreload)
        is PlaybackUiState.SelectingFile -> SeriesPickerDialog(playbackState, onFileSelected, onCancelPreload)
        else -> Unit
    }
}

@Composable
fun SeriesPickerDialog(
    state: PlaybackUiState.SelectingFile,
    onFileSelected: (TorrentFile) -> Unit,
    onCancel: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Выберите серию") },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)
            ) {
                items(state.files, key = { it.index }) { file ->
                    TextButton(
                        onClick = { onFileSelected(file) },
                        modifier = Modifier.fillMaxWidth().tvActivate { onFileSelected(file) }
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(file.name.substringAfterLast('/'))
                            Text(
                                formatBytes(file.sizeBytes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onCancel, modifier = Modifier.tvActivate(onCancel)) { Text("Отмена") }
        }
    )
}

@Composable
fun CacheLoadingDialog(state: PlaybackUiState.Preloading, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text("Загрузка кэша") },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                CircularProgressIndicator()
                LinearProgressIndicator(
                    progress = { state.progress },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("${(state.progress * 100).toInt()}% · кэш ${formatBytes(state.cacheBytes)}")
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onCancel, modifier = Modifier.tvActivate(onCancel)) { Text("Отмена") }
        }
    )
}

internal fun qualityLabel(quality: Quality): String = when (quality) {
    Quality.CAMRIP -> "CAMRip"
    Quality.SD -> "SD"
    Quality.HD_720 -> "720p HD"
    Quality.FHD_1080 -> "1080p Full HD"
    Quality.UHD_2160 -> "2160p UHD"
    Quality.REMUX -> "REMUX"
    Quality.UNKNOWN -> "Не указано"
}

internal fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes Б"
    val units = listOf("КБ", "МБ", "ГБ", "ТБ")
    var value = bytes.toDouble()
    var unitIndex = -1
    while (value >= 1024 && unitIndex < units.lastIndex) {
        value /= 1024
        unitIndex++
    }
    return String.format(Locale.US, "%.1f %s", value, units[unitIndex])
}
