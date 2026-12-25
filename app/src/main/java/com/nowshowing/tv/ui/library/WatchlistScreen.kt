package com.nowshowing.tv.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nowshowing.tv.R
import com.nowshowing.tv.ui.common.*
import com.nowshowing.tv.ui.theme.*
import kotlinx.coroutines.delay

private enum class WatchlistMenu { TYPE, SORT }

@Composable
fun WatchlistScreen(
    viewModel: WatchlistViewModel,
    onNavigate: (String) -> Unit,
    onTitleClick: (String, String) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val gridState = rememberLazyGridState()

    var selectedType by rememberSaveable { mutableStateOf(WatchlistType.ALL) }
    var selectedSort by rememberSaveable { mutableStateOf(WatchlistSort.RECENT) }
    var isRemoveMode by rememberSaveable { mutableStateOf(false) }

    val visibleItems = remember(uiState.items, selectedType, selectedSort) {
        presentWatchlist(uiState.items, selectedType, selectedSort)
    }

    var menu by remember { mutableStateOf<WatchlistMenu?>(null) }
    when (menu) {
        WatchlistMenu.TYPE -> SidePanel(stringResource(R.string.filter_title_type), { menu = null },
            WatchlistType.entries.map { PanelChoice(it.label, selected = it == selectedType) { selectedType = it } })
        WatchlistMenu.SORT -> SidePanel(stringResource(R.string.filter_title_sort), { menu = null },
            WatchlistSort.entries.map { PanelChoice(it.label, selected = it == selectedSort) { selectedSort = it } })
        null -> Unit
    }

    val actions = LocalTitleActions.current
    val changes by LibraryChanges.version.collectAsStateWithLifecycle()
    LaunchedEffect(changes) {
        viewModel.loadWatchlist()
    }

    // Auto-dismiss undo message after 5 seconds
    LaunchedEffect(uiState.undoMessage) {
        if (uiState.undoMessage != null) {
            delay(5000)
            viewModel.dismissUndo()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NsBackground)
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            Column(Modifier.fillMaxSize()) {
                PageHeader(stringResource(R.string.watchlist_title), pluralStringResource(R.plurals.title_count, visibleItems.size, visibleItems.size))
                LazyRow(contentPadding = PaddingValues(horizontal = NsSpacing.pageMargin, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    item { NsActionButton(selectedType.label, null) { menu = WatchlistMenu.TYPE } }
                    item { NsActionButton(stringResource(R.string.filter_sort, selectedSort.label), null) { menu = WatchlistMenu.SORT } }
                    item {
                        NsActionButton(
                            stringResource(if (isRemoveMode) R.string.watchlist_remove_done else R.string.watchlist_remove_start), null,
                            isDestructive = isRemoveMode
                        ) { isRemoveMode = !isRemoveMode }
                    }
                    item { NsActionButton(stringResource(R.string.watchlist_find), null) { onNavigate("search") } }
                }

                if (uiState.isLoading) {
                    PosterGridPlaceholder()
                } else if (visibleItems.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        NsStateMessage(
                            title = if (uiState.items.isEmpty()) "Your Watchlist is Empty" else "No saved ${selectedType.label.lowercase()}",
                            message = if (uiState.items.isEmpty()) stringResource(R.string.watchlist_save_movies_and_series_for) else stringResource(R.string.watchlist_try_changing_the_filter_to),
                            actionLabel = if (uiState.items.isEmpty()) stringResource(R.string.watchlist_find_titles_to_watch) else stringResource(R.string.watchlist_reset_filter),
                            onAction = {
                                if (uiState.items.isEmpty()) onNavigate("search")
                                else selectedType = WatchlistType.ALL
                            }
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Adaptive(minSize = 150.dp),
                        contentPadding = PaddingValues(start = NsSpacing.pageMargin, end = NsSpacing.pageMargin, top = 12.dp, bottom = 48.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(items = visibleItems, key = { it.imdbID }) { movie ->
                            NsPosterCard(
                                focusKey = FocusKey.of("watchlist", movie.imdbID),
                                title = movie.title,
                                posterUrl = movie.poster,
                                year = movie.year,
                                badge = if (isRemoveMode) stringResource(R.string.watchlist_remove_badge) else if (movie.type == "series") "Series" else null,
                                onClick = {
                                    if (isRemoveMode) {
                                        viewModel.removeItem(movie)
                                    } else {
                                        onTitleClick(movie.imdbID, movie.type)
                                    }
                                },
                                onContextAction = { actions(TitleRef(movie.imdbID, movie.title, movie.year, movie.type, movie.poster)) }
                            )
                        }
                    }
                }
            }
        }

        // Undo Toast notification
        val undoMsg = uiState.undoMessage
        if (undoMsg != null) {
            NsToast(
                message = undoMsg,
                actionLabel = stringResource(R.string.watchlist_undo),
                onAction = { viewModel.undoRemove() },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

