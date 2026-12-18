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
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.TorrentFile
import com.tvflix.shared.model.TorrentVariant
import com.tvflix.ui.formatBytes
import com.tvflix.ui.formatDuration
import com.tvflix.ui.input.tvActivate
import com.tvflix.ui.input.tvBack
import com.tvflix.ui.itemQualityLabel
import com.tvflix.ui.peersLabel
import com.tvflix.ui.player.PlaybackUiState

@Composable
fun DetailsScreen(
    item: CatalogItem,
    playbackState: PlaybackUiState,
    detailsLoading: Boolean = false,
    detailsError: String? = null,
    resumePositionSeconds: Long? = null,
    onWatch: () -> Unit,
    onResume: () -> Unit,
    onQualitySelected: (TorrentVariant) -> Unit,
    onFileSelected: (TorrentFile) -> Unit,
    onCancelPreload: () -> Unit,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onPlayAll: () -> Unit = {},
    lastWatchedFileIndex: Int? = null
) {
    val backFocus = remember { FocusRequester() }
    val watchFocus = remember { FocusRequester() }
    LaunchedEffect(item.id) { backFocus.requestFocus() }

    Column(
        modifier = Modifier.fillMaxSize().padding(40.dp).tvBack(onBack),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                onClick = onBack,
                modifier = Modifier.focusRequester(backFocus).tvActivate(onBack)
                    .onKeyEvent { event ->
                        if (event.type == KeyEventType.KeyUp && event.key == Key.DirectionDown) {
                            watchFocus.requestFocus()
                            true
                        } else {
                            false
                        }
                    }
            ) { Text("← Назад") }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onOpenSettings, modifier = Modifier.tvActivate(onOpenSettings)) {
                Text("Настройки")
            }
        }
        Text(item.title, style = MaterialTheme.typography.headlineLarge)
        MetadataBlock(item)
        if (detailsLoading) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp))
                Text("Загрузка описания…", style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (detailsError != null) {
            Text(detailsError, color = MaterialTheme.colorScheme.error)
        }
        Text(
            item.description ?: "Описание отсутствует",
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(0.8f)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = onWatch,
                enabled = playbackState !is PlaybackUiState.Preloading,
                modifier = Modifier.focusRequester(watchFocus).tvActivate(onWatch)
                    .onKeyEvent { event ->
                        if (event.type == KeyEventType.KeyUp && event.key == Key.DirectionUp) {
                            backFocus.requestFocus()
                            true
                        } else {
                            false
                        }
                    }
            ) {
                Text("Смотреть с начала")
            }
            if (resumePositionSeconds != null) {
                Button(
                    onClick = onResume,
                    enabled = playbackState !is PlaybackUiState.Preloading,
                    modifier = Modifier.tvActivate(onResume)
                ) {
                    Text("Продолжить с ${formatPlaybackPosition(resumePositionSeconds)}")
                }
            }
        }
        if (playbackState is PlaybackUiState.Playing) {
            Text(
                if (playbackState.queueSize > 1) {
                    "Воспроизведение запущено — серия ${playbackState.queuePosition} из ${playbackState.queueSize}"
                } else {
                    "Воспроизведение запущено"
                },
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (playbackState is PlaybackUiState.Error) {
            Text(playbackState.message, color = MaterialTheme.colorScheme.error)
        }
    }

    when (playbackState) {
        is PlaybackUiState.Preloading -> CacheLoadingDialog(playbackState, onCancelPreload)
        is PlaybackUiState.SelectingQuality -> QualityPickerDialog(
            playbackState,
            onQualitySelected,
            onCancelPreload
        )
        is PlaybackUiState.SelectingFile -> SeriesPickerDialog(
            state = playbackState,
            onFileSelected = onFileSelected,
            onCancel = onCancelPreload,
            onPlayAll = onPlayAll,
            lastWatchedFileIndex = lastWatchedFileIndex
        )
        else -> Unit
    }
}

private fun formatPlaybackPosition(seconds: Long): String {
    val hours = seconds / 3600
    val minutes = seconds % 3600 / 60
    val remainingSeconds = seconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, remainingSeconds)
    } else {
        "%d:%02d".format(minutes, remainingSeconds)
    }
}

@Composable
private fun MetadataBlock(item: CatalogItem) {
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth(0.8f)
    ) {
        val facts = buildList {
            item.year?.let { add(it.toString()) }
            if (item.genres.isNotEmpty()) add(item.genres.joinToString())
        }
        if (facts.isNotEmpty()) {
            Text(facts.joinToString(" · "), style = MaterialTheme.typography.titleMedium)
        }
        item.country?.let {
            Text("Страна: $it", style = MaterialTheme.typography.bodyMedium)
        }
        item.durationMinutes?.let {
            Text("Продолжительность: ${formatDuration(it)}", style = MaterialTheme.typography.bodyMedium)
        }
        item.dubbing?.let {
            Text("Озвучивание: $it", style = MaterialTheme.typography.bodyMedium)
        }
        item.director?.let {
            Text("Режиссёр: $it", style = MaterialTheme.typography.bodyMedium)
        }
        item.cast?.let {
            Text(
                "В ролях: $it",
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        val playbackMeta = "Качество: ${itemQualityLabel(item)} · Размер: ${formatBytes(item.sizeBytes)}"
        Text(
            if (item.seeds == 0 && item.leeches == 0) {
                playbackMeta
            } else {
                "$playbackMeta · Сиды: ${peersLabel(item.seeds, item.leeches)}"
            },
            style = MaterialTheme.typography.titleMedium
        )
    }
}

@Composable
fun QualityPickerDialog(
    state: PlaybackUiState.SelectingQuality,
    onQualitySelected: (TorrentVariant) -> Unit,
    onCancel: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Выберите качество") },
        text = {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)
            ) {
                items(state.variants, key = { it.id }) { variant ->
                    TextButton(
                        onClick = { onQualitySelected(variant) },
                        modifier = Modifier.fillMaxWidth().tvActivate { onQualitySelected(variant) }
                    ) {
                        Text(variant.label, modifier = Modifier.fillMaxWidth())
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
fun SeriesPickerDialog(
    state: PlaybackUiState.SelectingFile,
    onFileSelected: (TorrentFile) -> Unit,
    onCancel: () -> Unit,
    onPlayAll: () -> Unit = {},
    lastWatchedFileIndex: Int? = null
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Выберите серию") },
        text = {
            Column {
                Button(
                    onClick = onPlayAll,
                    modifier = Modifier.fillMaxWidth().tvActivate(onPlayAll)
                ) {
                    Text("▶ Проиграть все файлы (${state.files.size})")
                }
                Spacer(Modifier.height(12.dp))
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp)
                ) {
                    items(state.files, key = { it.index }) { file ->
                        TextButton(
                            onClick = { onFileSelected(file) },
                            modifier = Modifier.fillMaxWidth().tvActivate { onFileSelected(file) }
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    file.name.substringAfterLast('/') +
                                        if (file.index == lastWatchedFileIndex) "  •  смотрели" else ""
                                )
                                Text(
                                    formatBytes(file.sizeBytes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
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
        title = {
            Text(
                if (state.progress == 0f && state.downloadSpeedBytesPerSecond == 0L) {
                    "Подготовка раздачи…"
                } else {
                    "Загрузка кэша"
                }
            )
        },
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
                Text("%.1f%% · кэш %s".format(state.progress * 100, formatBytes(state.cacheBytes)))
                Text("Скорость: ${formatBytes(state.downloadSpeedBytesPerSecond)}/с")
                Text("Подключено сидов: ${state.connectedSeeds}")
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onCancel, modifier = Modifier.tvActivate(onCancel)) { Text("Отмена") }
        }
    )
}
