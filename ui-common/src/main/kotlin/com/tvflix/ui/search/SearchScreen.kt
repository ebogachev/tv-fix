package com.tvflix.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.tvflix.ui.catalog.GridDirection
import com.tvflix.ui.catalog.PosterGrid
import com.tvflix.ui.input.tvActivate
import com.tvflix.ui.input.tvBack

@Composable
fun SearchScreen(
    state: SearchUiState,
    onQueryChanged: (String) -> Unit,
    onSearch: () -> Unit,
    onMoveFocus: (GridDirection) -> Unit,
    onItemSelected: (CatalogItem) -> Unit,
    onBack: () -> Unit
) {
    val queryFocus = remember { FocusRequester() }
    val requesters = remember(state.results) { state.results.map { FocusRequester() } }

    LaunchedEffect(Unit) { queryFocus.requestFocus() }

    Column(
        modifier = Modifier.fillMaxSize().background(Color(0xFF101218)).padding(24.dp)
            .tvBack(onBack),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack, modifier = Modifier.tvActivate(onBack)) {
                Text("← Назад")
            }
            Spacer(Modifier.width(16.dp))
            Text("Поиск", style = MaterialTheme.typography.headlineMedium, color = Color.White)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = state.query,
                onValueChange = onQueryChanged,
                label = { Text("Название фильма или сериала") },
                singleLine = true,
                modifier = Modifier.weight(1f).focusRequester(queryFocus).tvActivate(onSearch)
            )
            Button(onClick = onSearch, modifier = Modifier.height(56.dp).tvActivate(onSearch)) {
                Text("Найти")
            }
        }
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            when {
                state.isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                state.error != null -> Text(
                    state.error,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.align(Alignment.Center)
                )
                state.results.isEmpty() -> Text(
                    if (state.query.isBlank()) "Введите название и нажмите Enter" else "Ничего не найдено",
                    color = Color.LightGray,
                    modifier = Modifier.align(Alignment.Center)
                )
                else -> PosterGrid(
                    items = state.results,
                    focusedIndex = state.focusedIndex,
                    isLoadingMore = false,
                    error = null,
                    requesters = requesters,
                    onMoveFocus = onMoveFocus,
                    onLoadNext = {},
                    onItemSelected = onItemSelected,
                    onFocusFilters = { queryFocus.requestFocus() }
                )
            }
        }
    }
}
