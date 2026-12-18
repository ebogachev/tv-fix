package com.tvflix.ui.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.VerticalScrollbar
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.tvflix.shared.model.CatalogFilter
import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.ContentType
import com.tvflix.ui.cardMetaLine
import com.tvflix.ui.input.tvActivate
import kotlinx.coroutines.launch

private const val GRID_COLUMNS = 4
private const val PREFETCH_ITEM_COUNT = 4

@Composable
fun HomeScreen(
    state: CatalogUiState,
    searchQuery: String,
    onSearchQueryChanged: (String) -> Unit,
    onSearch: () -> Unit,
    onContentTypeSelected: (ContentType) -> Unit,
    onFilterSelected: (CatalogFilter) -> Unit,
    onMoveFocus: (GridDirection) -> Unit,
    onLoadNextPage: () -> Unit,
    onItemSelected: (CatalogItem) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit = {}
) {
    val requesters = remember(state.items) { state.items.map { FocusRequester() } }
    val panelRequesters = remember { mutableMapOf<String, FocusRequester>() }
    val panelFocusKey = remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        runCatching { panelRequesters["type_MOVIE"]?.requestFocus() }
    }

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFF101218)).padding(24.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChanged,
                label = { Text("Название фильма или сериала") },
                singleLine = true,
                modifier = Modifier.weight(1f).tvActivate(onSearch)
            )
            Button(onClick = onSearch, modifier = Modifier.height(56.dp).tvActivate(onSearch)) {
                Text("Найти")
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            CatalogPanel(
                state = state,
                onContentTypeSelected = onContentTypeSelected,
                onFilterSelected = onFilterSelected,
                onOpenSettings = onOpenSettings,
                onOpenHistory = onOpenHistory,
                modifier = Modifier.width(260.dp).fillMaxHeight(),
                requesters = panelRequesters,
                focusKey = panelFocusKey,
                onLeaveToGrid = {
                    runCatching { requesters.getOrNull(state.focusedIndex)?.requestFocus() }
                }
            )
            Spacer(Modifier.width(24.dp))
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                when {
                    state.isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    state.error != null && state.items.isEmpty() -> Text(
                        text = state.error,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.align(Alignment.Center)
                    )
                    state.items.isEmpty() -> Text("Ничего не найдено", modifier = Modifier.align(Alignment.Center))
                    else -> PosterGrid(
                        items = state.items,
                        focusedIndex = state.focusedIndex,
                        isLoadingMore = state.isLoadingMore,
                        error = state.error,
                        requesters = requesters,
                        onMoveFocus = onMoveFocus,
                        onLoadNext = onLoadNextPage,
                        onItemSelected = onItemSelected,
                        onFocusFilters = {
                            runCatching {
                                panelRequesters[panelFocusKey.value]?.requestFocus()
                                    ?: panelRequesters["type_MOVIE"]?.requestFocus()
                            }
                        }
                    )
                }
            }
        }
    }
}

private data class PanelEntry(
    val key: String,
    val text: String,
    val selected: Boolean,
    val indent: androidx.compose.ui.unit.Dp,
    val onClick: () -> Unit
)

@Composable
private fun CatalogPanel(
    state: CatalogUiState,
    onContentTypeSelected: (ContentType) -> Unit,
    onFilterSelected: (CatalogFilter) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit,
    onLeaveToGrid: () -> Unit,
    requesters: MutableMap<String, FocusRequester>,
    focusKey: androidx.compose.runtime.MutableState<String?>,
    modifier: Modifier = Modifier
) {
    var expandedType by remember { mutableStateOf(state.contentType) }
    var yearsExpanded by remember { mutableStateOf(false) }
    var expandedForumId by remember(state.contentType, state.source) { mutableStateOf<Int?>(null) }

    val entries = buildList {
        ContentType.entries.forEach { type ->
            add(PanelEntry(
                key = "type_$type",
                text = if (type == ContentType.MOVIE) "Фильмы" else "Сериалы",
                selected = state.contentType == type,
                indent = 0.dp,
                onClick = {
                    expandedType = type
                    onContentTypeSelected(type)
                }
            ))
            if (expandedType == type) {
                add(PanelEntry("filter_new", "Новинки", state.filter == CatalogFilter.New, 12.dp) {
                    onFilterSelected(CatalogFilter.New)
                })
                state.categories.forEach { section ->
                    val sectionFilter = categoryFilter(state.source, section)
                    val expanded = expandedForumId == section.forumId
                    add(PanelEntry(
                        key = "section_${section.forumId}",
                        text = when {
                            section.children.isEmpty() -> section.title
                            expanded -> "${section.title} ▾"
                            else -> "${section.title} ▸"
                        },
                        selected = state.filter == sectionFilter ||
                            section.children.any { state.filter == categoryFilter(state.source, it) },
                        indent = 12.dp,
                        onClick = {
                            if (section.children.isEmpty()) {
                                onFilterSelected(sectionFilter)
                            } else {
                                expandedForumId = if (expanded) null else section.forumId
                            }
                        }
                    ))
                    if (expanded) {
                        section.children.forEach { child ->
                            val childFilter = categoryFilter(state.source, child)
                            add(PanelEntry(
                                key = "child_${child.forumId}",
                                text = child.title,
                                selected = state.filter == childFilter,
                                indent = 28.dp,
                                onClick = { onFilterSelected(childFilter) }
                            ))
                        }
                    }
                }
                if (state.years.isNotEmpty()) {
                    add(PanelEntry(
                        key = "years",
                        text = if (yearsExpanded) "Годы ▾" else "Годы ▸",
                        selected = state.filter is CatalogFilter.Year,
                        indent = 12.dp,
                        onClick = { yearsExpanded = !yearsExpanded }
                    ))
                    if (yearsExpanded) {
                        state.years.forEach { year ->
                            add(PanelEntry(
                                key = "year_$year",
                                text = year.toString(),
                                selected = state.filter == CatalogFilter.Year(year),
                                indent = 28.dp,
                                onClick = {
                                    onFilterSelected(CatalogFilter.Year(year))
                                    yearsExpanded = false
                                }
                            ))
                        }
                    }
                }
            }
        }
        add(PanelEntry("history", "История", false, 0.dp, onOpenHistory))
        add(PanelEntry("settings", "Настройки", false, 0.dp, onOpenSettings))
    }

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("TV-Flix", style = MaterialTheme.typography.headlineMedium, color = Color.White)
        Spacer(Modifier.height(4.dp))
        entries.forEachIndexed { index, entry ->
            val requester = requesters.getOrPut(entry.key) { FocusRequester() }
            PanelButton(
                text = entry.text,
                selected = entry.selected,
                onClick = entry.onClick,
                onLeaveToGrid = onLeaveToGrid,
                indent = entry.indent,
                modifier = Modifier.focusRequester(requester)
                    .onFocusChanged { if (it.isFocused) focusKey.value = entry.key }
                    .onKeyEvent { event ->
                        if (event.type != KeyEventType.KeyUp) return@onKeyEvent false
                        val delta = when (event.key) {
                            Key.DirectionUp -> -1
                            Key.DirectionDown -> 1
                            else -> return@onKeyEvent false
                        }
                        val target = entries.getOrNull(index + delta) ?: return@onKeyEvent true
                        runCatching { requesters[target.key]?.requestFocus() }
                        true
                    }
            )
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun PanelButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    onLeaveToGrid: () -> Unit,
    modifier: Modifier = Modifier,
    indent: androidx.compose.ui.unit.Dp = 0.dp
) {
    val bringIntoView = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().padding(start = indent)
            .bringIntoViewRequester(bringIntoView)
            .onFocusChanged {
                if (it.isFocused) scope.launch { bringIntoView.bringIntoView() }
            }
            .onKeyEvent { event ->
                if (event.type == KeyEventType.KeyUp && event.key == Key.DirectionRight) {
                    onLeaveToGrid()
                    true
                } else {
                    false
                }
            }
            .tvActivate(onClick),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.surfaceVariant,
            contentColor = if (selected) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurface
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun PosterGrid(
    items: List<CatalogItem>,
    focusedIndex: Int,
    isLoadingMore: Boolean,
    error: String?,
    requesters: List<FocusRequester>,
    onMoveFocus: (GridDirection) -> Unit,
    onLoadNext: () -> Unit,
    onItemSelected: (CatalogItem) -> Unit,
    onFocusFilters: () -> Unit
) {
    val gridState = rememberLazyGridState()
    LaunchedEffect(focusedIndex, items.firstOrNull()?.id) {
        if (items.isEmpty()) return@LaunchedEffect
        val index = focusedIndex.coerceIn(0, items.lastIndex)
        gridState.scrollToItem(index)
        runCatching { requesters.getOrNull(index)?.requestFocus() }
    }

    var scrollbarVisible by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(GRID_COLUMNS),
            contentPadding = PaddingValues(8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
        itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
            var focused by remember(item.id) { mutableStateOf(false) }
            if (index >= items.size - PREFETCH_ITEM_COUNT) {
                LaunchedEffect(item.id) { onLoadNext() }
            }
            Card(
                onClick = { onItemSelected(item) },
                modifier = Modifier.height(290.dp).fillMaxWidth()
                    .focusRequester(requesters[index])
                    .onFocusChanged {
                        focused = it.isFocused
                        if (it.isFocused && index >= items.size - PREFETCH_ITEM_COUNT) onLoadNext()
                    }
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
                    .tvActivate { onItemSelected(item) }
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
                    if (item.posterUrl != null) {
                        AsyncImage(
                            model = item.posterUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        item.title,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        item.year?.toString() ?: "Год неизвестен",
                        color = Color.LightGray,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        cardMetaLine(item),
                        color = Color(0xFF8DD68C),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (isLoadingMore || error != null) {
            item(span = { GridItemSpan(GRID_COLUMNS) }) {
                Box(modifier = Modifier.fillMaxWidth().height(64.dp), contentAlignment = Alignment.Center) {
                    if (isLoadingMore) {
                        CircularProgressIndicator(modifier = Modifier.size(32.dp))
                    } else {
                        TextButton(onClick = onLoadNext, modifier = Modifier.tvActivate(onLoadNext)) {
                            Text(error ?: "Повторить", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
    Box(
        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(28.dp)
                .background(Color.White.copy(alpha = if (scrollbarVisible) 0.06f else 0f))
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            when (awaitPointerEvent().type) {
                                PointerEventType.Enter -> scrollbarVisible = true
                                PointerEventType.Exit -> scrollbarVisible = false
                                else -> Unit
                            }
                        }
                    }
                }
        ) {
            if (scrollbarVisible) {
                VerticalScrollbar(
                    adapter = rememberScrollbarAdapter(gridState),
                    modifier = Modifier.fillMaxHeight().width(12.dp).align(Alignment.Center)
                )
            }
        }
    }
}
