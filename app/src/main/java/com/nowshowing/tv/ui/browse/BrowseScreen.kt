package com.nowshowing.tv.ui.browse

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nowshowing.tv.R
import com.nowshowing.tv.ui.common.FocusKey
import com.nowshowing.tv.ui.common.LocalTitleActions
import com.nowshowing.tv.ui.common.NsActionButton
import com.nowshowing.tv.ui.common.NsPosterCard
import com.nowshowing.tv.ui.common.PageHeader
import com.nowshowing.tv.ui.common.PanelChoice
import com.nowshowing.tv.ui.common.PosterGridPlaceholder
import com.nowshowing.tv.ui.common.SidePanel
import com.nowshowing.tv.ui.common.TitleRef
import com.nowshowing.tv.ui.theme.NsBackground
import com.nowshowing.tv.ui.theme.NsSpacing
import com.nowshowing.tv.ui.theme.NsTextPrimary
import com.nowshowing.tv.ui.theme.NsTextTertiary

private enum class BrowseMenu { GENRE, YEAR, SORT }

@Composable
fun BrowseScreen(
    kind: String,
    viewModel: BrowseViewModel,
    onNavigate: (String) -> Unit,
    onTitleClick: (String, String) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val gridState = rememberLazyGridState()
    val actions = LocalTitleActions.current
    var menu by remember { mutableStateOf<BrowseMenu?>(null) }
    val any = stringResource(R.string.filter_any)
    menu?.let { open ->
        val (title, choices) = when (open) {
            BrowseMenu.GENRE -> R.string.filter_title_genre to (listOf<String?>(null) + uiState.genres)
                .map { PanelChoice(it ?: any, selected = it == uiState.genre) { viewModel.setGenre(it) } }
            BrowseMenu.YEAR -> R.string.filter_title_year to (listOf<Int?>(null) + uiState.years)
                .map { PanelChoice(it?.toString() ?: any, selected = it == uiState.year) { viewModel.setYear(it) } }
            BrowseMenu.SORT -> R.string.filter_title_sort to SortMode.entries
                .map { PanelChoice(it.label, selected = it == uiState.sortMode) { viewModel.setSortMode(it) } }
        }
        SidePanel(stringResource(title), { menu = null }, choices)
    }
    val failure by com.nowshowing.tv.data.repository.MetadataHealth.failure.collectAsStateWithLifecycle()

    LaunchedEffect(kind) {
        viewModel.loadBrowse(kind)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NsBackground)
    ) {
        PageHeader(uiState.title, uiState.message ?: if (uiState.isLoading) stringResource(R.string.browse_loading)
            else pluralStringResource(R.plurals.title_count, uiState.items.size, uiState.items.size))
        LazyRow(contentPadding = PaddingValues(horizontal = NsSpacing.pageMargin, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            item { NsActionButton(stringResource(R.string.filter_genre, uiState.genre ?: any), null) { menu = BrowseMenu.GENRE } }
            item { NsActionButton(stringResource(R.string.filter_year, uiState.year?.toString() ?: any), null) { menu = BrowseMenu.YEAR } }
            item { NsActionButton(stringResource(R.string.filter_sort, uiState.sortMode.label), null) { menu = BrowseMenu.SORT } }
            if (uiState.genre != null || uiState.year != null) item { NsActionButton(stringResource(R.string.discover_reset), null) { viewModel.clearFilters() } }
            item { NsActionButton(stringResource(R.string.browse_refresh), null, enabled = !uiState.isLoading) { viewModel.retryBrowse(kind) } }
        }
        if (uiState.isLoading && uiState.items.isEmpty()) {
            PosterGridPlaceholder()
        } else if (uiState.items.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(40.dp), verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (uiState.totalLoaded > 0) stringResource(R.string.browse_no_loaded_titles_match_these) else stringResource(R.string.browse_titles_are_unavailable), color = NsTextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(failure?.message ?: "Try loading this collection again.", color = NsTextTertiary, fontSize = 16.sp)
                Spacer(Modifier.height(16.dp))
                NsActionButton(stringResource(R.string.search_clear_filters), null) { viewModel.clearFilters() }
                NsActionButton(stringResource(R.string.browse_retry_collection), null) { viewModel.retryBrowse(kind) }
                Spacer(Modifier.height(8.dp))
                NsActionButton(stringResource(R.string.home_metadata_settings), null) { onNavigate("settings") }
            }
        } else {
            LazyVerticalGrid(
                    state = gridState,
                columns = GridCells.Adaptive(145.dp),
                contentPadding = PaddingValues(horizontal = 48.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(uiState.items, key = { it.imdbID }) { movie ->
                    NsPosterCard(
                        title = movie.title,
                        posterUrl = if (movie.poster != "N/A") movie.poster ?: "" else "",
                        year = movie.year,
                        rating = if (movie.imdbRating != "N/A") movie.imdbRating ?: "" else "",
                        focusKey = FocusKey.of(kind, movie.imdbID),
                        onClick = { onTitleClick(movie.imdbID, if (kind == "tv") "series" else "movie") },
                        onContextAction = { actions(TitleRef(movie.imdbID, movie.title, movie.year, if (kind == "tv") "series" else "movie", movie.poster?.takeIf { it != "N/A" }.orEmpty())) }
                    )
                }
            }
        }
    }
}

