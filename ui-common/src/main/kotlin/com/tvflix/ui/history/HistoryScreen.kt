package com.tvflix.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.tvflix.shared.model.CatalogItem
import com.tvflix.ui.input.tvActivate
import com.tvflix.ui.input.tvBack
import com.tvflix.ui.player.PlaybackHistoryEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    entries: List<PlaybackHistoryEntry>,
    onOpen: (CatalogItem) -> Unit,
    onRemove: (String) -> Unit,
    onBack: () -> Unit
) {
    val backFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { backFocus.requestFocus() } }

    Column(
        modifier = Modifier.fillMaxSize().background(Color(0xFF101218)).padding(24.dp)
            .verticalScroll(rememberScrollState()).tvBack(onBack),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                onClick = onBack,
                modifier = Modifier.focusRequester(backFocus).tvActivate(onBack)
            ) { Text("← Назад") }
            Spacer(Modifier.width(16.dp))
            Text("История просмотра", style = MaterialTheme.typography.headlineMedium, color = Color.White)
        }
        if (entries.isEmpty()) {
            Text("Пока ничего не смотрели", color = Color.LightGray)
        }
        entries.forEach { entry ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { onOpen(entry.item) },
                    modifier = Modifier.weight(1f).tvActivate { onOpen(entry.item) },
                    colors = ButtonDefaults.textButtonColors(contentColor = Color.White)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(entry.item.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            buildString {
                                append(entry.file.name.substringAfterLast('/'))
                                append(" — ")
                                append(formatPosition(entry.positionSeconds))
                                append(" — ")
                                append(formatDate(entry.updatedAtMillis))
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.LightGray
                        )
                    }
                }
                TextButton(
                    onClick = { onRemove(entry.itemId) },
                    modifier = Modifier.tvActivate { onRemove(entry.itemId) }
                ) { Text("Удалить") }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

private fun formatPosition(seconds: Long): String {
    val hours = seconds / 3600
    val minutes = seconds % 3600 / 60
    val secs = seconds % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, secs)
    else "%d:%02d".format(minutes, secs)
}

private fun formatDate(millis: Long): String =
    if (millis <= 0) "давно"
    else SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(millis))
