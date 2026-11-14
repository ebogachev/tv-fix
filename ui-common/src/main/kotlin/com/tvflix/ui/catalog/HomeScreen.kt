package com.tvflix.ui.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tvflix.shared.model.CatalogFilter
import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.ContentType

private const val GRID_COLUMNS = 4

@Composable
fun HomeScreen(
    state: CatalogUiState,
    onContentTypeSelected: (ContentType) -> Unit,
    onFilterSelected: (CatalogFilter) -> Unit,
    onMoveFocus: (GridDirection) -> Unit,
    onItemSelected: (CatalogItem) -> Unit,
    onOpenSettings: () -> Unit
) {
    val categoryFocus = remember { FocusRequester() }
    val requesters = remember(state.items) { state.items.map { FocusRequester() } }

    Row(modifier = Modifier.fillMaxSize().background(Color(0xFF101218)).padding(24.dp)) {
        CatalogPanel(
            state = state,
            onContentTypeSelected = onContentTypeSelected,
            onFilterSelected = onFilterSelected,
            onOpenSettings = onOpenSettings,
            modifier = Modifier.width(240.dp).fillMaxHeight(),
            categoryFocus = categoryFocus,
            onLeaveToGrid = {
                requesters.getOrNull(state.focusedIndex)?.requestFocus()
            }
        )
        Spacer(Modifier.width(24.dp))
        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
            when {
                state.isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                state.error != null -> Text(
                    text = state.error,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.align(Alignment.Center)
                )
                state.items.isEmpty() -> Text("Ничего не найдено", modifier = Modifier.align(Alignment.Center))
                else -> PosterGrid(
                    state = state,
                    requesters = requesters,
                    onMoveFocus = onMoveFocus,
                    onItemSelected = onItemSelected,
                    onFocusFilters = { categoryFocus.requestFocus() }
                )
            }
        }
    }
}

@Composable
private fun CatalogPanel(
    state: CatalogUiState,
    onContentTypeSelected: (ContentType) -> Unit,
    onFilterSelected: (CatalogFilter) -> Unit,
    onOpenSettings: () -> Unit,
    onLeaveToGrid: () -> Unit,
    categoryFocus: FocusRequester,
    modifier: Modifier = Modifier
) {
    var filtersExpanded by remember { mutableStateOf(false) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("TV-Flix", style = MaterialTheme.typography.headlineMedium, color = Color.White)
        Spacer(Modifier.height(8.dp))
        ContentType.entries.forEach { type ->
            val selected = state.contentType == type
            Button(
                onClick = { onContentTypeSelected(type) },
                modifier = Modifier.fillMaxWidth().then(
                    if (type == ContentType.MOVIE) Modifier.focusRequester(categoryFocus) else Modifier
                ).onKeyEvent { event ->
                    if (event.type == KeyEventType.KeyUp && event.key == Key.DirectionRight) {
                        onLeaveToGrid()
                        true
                    } else false
                },
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (selected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurface
                )
            ) {
                Text(if (type == ContentType.MOVIE) "Фильмы" else "Сериалы")
            }
        }
        Text("Раздел", style = MaterialTheme.typography.labelLarge, color = Color.LightGray)
        Box {
            OutlinedButton(onClick = { filtersExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                Text(
                    when (val filter = state.filter) {
                        CatalogFilter.New -> "Новинки"
                        is CatalogFilter.Year -> filter.year.toString()
                    }
                )
            }
            DropdownMenu(expanded = filtersExpanded, onDismissRequest = { filtersExpanded = false }) {
                DropdownMenuItem(
                    text = { Text("Новинки") },
                    onClick = {
                        onFilterSelected(CatalogFilter.New)
                        filtersExpanded = false
                    }
                )
                state.years.forEach { year ->
                    DropdownMenuItem(
                        text = { Text(year.toString()) },
                        onClick = {
                            onFilterSelected(CatalogFilter.Year(year))
                            filtersExpanded = false
                        }
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        TextButton(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
            Text("Настройки")
        }
    }
}

@Composable
private fun PosterGrid(
    state: CatalogUiState,
    requesters: List<FocusRequester>,
    onMoveFocus: (GridDirection) -> Unit,
    onItemSelected: (CatalogItem) -> Unit,
    onFocusFilters: () -> Unit
) {

    LaunchedEffect(state.focusedIndex, state.items) {
        requesters.getOrNull(state.focusedIndex)?.requestFocus()
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(GRID_COLUMNS),
        contentPadding = PaddingValues(8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        itemsIndexed(state.items, key = { _, item -> item.id }) { index, item ->
            var focused by remember(item.id) { mutableStateOf(false) }
            Card(
                onClick = { onItemSelected(item) },
                modifier = Modifier.height(250.dp).fillMaxWidth()
                    .focusRequester(requesters[index])
                    .onFocusChanged { focused = it.isFocused }
                    .onKeyEvent { event ->
                        if (event.type != KeyEventType.KeyUp) return@onKeyEvent false
                        when (event.key) {
                            Key.DirectionLeft -> {
                                if (index % GRID_COLUMNS == 0) onFocusFilters()
                                else onMoveFocus(GridDirection.LEFT)
                                true
                            }
                            Key.DirectionRight -> {
                                onMoveFocus(GridDirection.RIGHT)
                                true
                            }
                            Key.DirectionUp -> {
                                onMoveFocus(GridDirection.UP)
                                true
                            }
                            Key.DirectionDown -> {
                                onMoveFocus(GridDirection.DOWN)
                                true
                            }
                            else -> false
                        }
                    }
                    .border(
                        width = if (focused) 3.dp else 0.dp,
                        color = if (focused) Color(0xFF66BBFF) else Color.Transparent,
                        shape = RoundedCornerShape(12.dp)
                    )
                    .focusable(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF242936))
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f)
                        .background(if (item.type == ContentType.MOVIE) Color(0xFF324B6E) else Color(0xFF58416E)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = item.title,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        item.year?.toString() ?: "Год неизвестен",
                        color = Color.LightGray,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text("Сиды: ${item.seeds}", color = Color(0xFF8DD68C))
                }
            }
        }
    }
}
