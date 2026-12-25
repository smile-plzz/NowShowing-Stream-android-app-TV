package com.nowshowing.tv.ui.discover

import com.nowshowing.tv.ui.common.returnFocus
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nowshowing.tv.R
import com.nowshowing.tv.data.catalog.BrowseCollection
import com.nowshowing.tv.data.catalog.BrowseCollections
import com.nowshowing.tv.data.catalog.TitleFilter
import com.nowshowing.tv.data.catalog.TitleSort
import com.nowshowing.tv.ui.common.FocusKey
import com.nowshowing.tv.ui.common.LocalTitleActions
import com.nowshowing.tv.ui.common.NsActionButton
import com.nowshowing.tv.ui.common.NsPosterCard
import com.nowshowing.tv.ui.common.NsStateMessage
import com.nowshowing.tv.ui.common.PanelChoice
import com.nowshowing.tv.ui.common.SidePanel
import com.nowshowing.tv.ui.common.TitleRef
import com.nowshowing.tv.ui.common.rememberReturnFocusRequester
import com.nowshowing.tv.ui.theme.NsAccent
import com.nowshowing.tv.ui.theme.NsSeparator
import com.nowshowing.tv.ui.theme.NsShape
import com.nowshowing.tv.ui.theme.NsSpacing
import com.nowshowing.tv.ui.theme.NsSurface1
import com.nowshowing.tv.ui.theme.NsSurface2
import com.nowshowing.tv.ui.theme.NsTextPrimary
import com.nowshowing.tv.ui.theme.NsTextSecondary
import com.nowshowing.tv.ui.theme.NsTypography

private val Margin = 48.dp

/** Every way into the catalogue: authored collections, genres, and parts of the world. */
@Composable
fun DiscoverScreen(viewModel: DiscoverViewModel, onOpen: (String) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (state.failed) {
        Unavailable(viewModel::load)
        return
    }
    if (state.index == null) return
    val featured = remember { BrowseCollections.featured(viewModel.currentYear) }
    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        state = rememberLazyGridState(),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = Margin, vertical = NsSpacing.safeMarginVertical),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        section(R.string.discover_collections, featured, onOpen)
        section(R.string.discover_genres, state.genres, onOpen)
        section(R.string.discover_worlds, BrowseCollections.worlds, onOpen)
    }
}

private fun LazyGridScope.section(title: Int, tiles: List<BrowseCollection>, onOpen: (String) -> Unit) {
    item(key = "heading-$title", span = { GridItemSpan(maxLineSpan) }) {
        Text(stringResource(title), style = NsTypography.Headline, color = NsTextPrimary, modifier = Modifier.padding(top = 10.dp))
    }
    items(tiles, key = { it.key }) { tile -> CollectionTile(tile) { onOpen(tile.key) } }
}

@Composable
private fun CollectionTile(collection: BrowseCollection, onClick: () -> Unit) {
    val (focus, rememberTile) = rememberReturnFocusRequester(FocusKey.of("discover", collection.key))
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (focused) 1.04f else 1f, tween(150), label = "tile")
    val shape = RoundedCornerShape(NsShape.cardRadius)
    Column(
        Modifier.fillMaxWidth().scale(scale).height(84.dp).clip(shape)
            .background(if (focused) NsSurface2 else NsSurface1)
            .border(if (focused) 3.dp else 1.dp, if (focused) NsAccent else NsSeparator, shape)
            .returnFocus(focus)
            .clickable(interactionSource = interaction, indication = null) { rememberTile(); onClick() }
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(collection.title, style = NsTypography.Caption, color = NsTextPrimary, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(collection.subtitle, style = NsTypography.Micro, color = NsTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private enum class FilterMenu { TYPE, GENRE, YEAR, LANGUAGE, COUNTRY, SORT }

/** One collection as a grid. Filters run on the bundled index, so they are instant and work without OMDb. */
@Composable
fun CollectionScreen(collectionKey: String, viewModel: DiscoverViewModel, onTitleClick: (String, String) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(collectionKey, state.index) { viewModel.open(collectionKey) }
    if (state.failed) {
        Unavailable(viewModel::load)
        return
    }
    val collection = state.collection ?: return
    var menu by remember { mutableStateOf<FilterMenu?>(null) }
    val actions = LocalTitleActions.current
    menu?.let { FilterPanel(it, state, viewModel) { menu = null } }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = Margin, end = Margin, top = NsSpacing.safeMarginVertical),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom
        ) {
            Text(collection.title, style = NsTypography.Title, color = NsTextPrimary)
            Text(stringResource(R.string.discover_count, state.titles.size), style = NsTypography.Micro, color = NsTextSecondary)
        }
        FilterRow(state.filter, state.filter != collection.filter, { menu = it }, viewModel::resetFilters)
        if (state.titles.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                NsStateMessage(
                    title = stringResource(R.string.discover_empty_title),
                    message = stringResource(R.string.discover_empty_body),
                    actionLabel = stringResource(R.string.discover_reset),
                    onAction = viewModel::resetFilters
                )
            }
            return@Column
        }
        // A new filter starts at the top; the same results keep their place after Back.
        val grid = rememberLazyGridState()
        var shown by remember { mutableStateOf(state.filter) }
        LaunchedEffect(state.filter) { if (shown != state.filter) { shown = state.filter; grid.scrollToItem(0) } }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(145.dp), state = grid, modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = Margin, end = Margin, top = 12.dp, bottom = 40.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(state.titles, key = { it.imdbId }) { title ->
                LaunchedEffect(title.imdbId) { viewModel.loadDetail(title.imdbId) }
                val detail = viewModel.details[title.imdbId]
                val poster = detail?.poster?.takeIf { it != "N/A" }.orEmpty()
                NsPosterCard(
                    title = title.title, posterUrl = poster, year = title.year.toString(),
                    rating = detail?.imdbRating?.takeIf { it != "N/A" }.orEmpty(),
                    badge = if (title.isSeries && state.filter.isSeries == null) stringResource(R.string.type_series) else null,
                    width = 145.dp, height = 218.dp,
                    focusKey = FocusKey.of("collection", title.imdbId),
                    onClick = { onTitleClick(title.imdbId, title.type) },
                    onContextAction = { actions(TitleRef(title.imdbId, title.title, title.year.toString(), title.type, poster)) }
                )
            }
        }
    }
}

@Composable
private fun FilterRow(filter: TitleFilter, changed: Boolean, onOpen: (FilterMenu) -> Unit, onReset: () -> Unit) {
    val any = stringResource(R.string.filter_any)
    val labels = listOf(
        FilterMenu.TYPE to stringResource(R.string.filter_type, typeLabel(filter.isSeries)),
        FilterMenu.GENRE to stringResource(R.string.filter_genre, filter.genre ?: any),
        FilterMenu.YEAR to stringResource(R.string.filter_year, filter.years?.label ?: any),
        FilterMenu.LANGUAGE to stringResource(R.string.filter_language, filter.languages.summary(any)),
        FilterMenu.COUNTRY to stringResource(R.string.filter_country, filter.countries.summary(any)),
        FilterMenu.SORT to stringResource(R.string.filter_sort, filter.sort.label)
    )
    LazyRow(
        contentPadding = PaddingValues(horizontal = Margin, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(labels.size, key = { labels[it].first.name }) { NsActionButton(labels[it].second, null) { onOpen(labels[it].first) } }
        if (changed) item(key = "reset") { NsActionButton(stringResource(R.string.discover_reset), null, onClick = onReset) }
    }
}

private fun Set<String>.summary(any: String) = when (size) {
    0 -> any
    1 -> first()
    else -> "${first()} +${size - 1}"
}

@Composable
private fun typeLabel(isSeries: Boolean?): String = stringResource(
    when (isSeries) { null -> R.string.filter_any; true -> R.string.nav_series; false -> R.string.nav_movies }
)

@Composable
private fun FilterPanel(menu: FilterMenu, state: DiscoverUiState, viewModel: DiscoverViewModel, onDismiss: () -> Unit) {
    val index = state.index ?: return
    val filter = state.filter
    val any = stringResource(R.string.filter_any)
    fun choice(label: String, next: TitleFilter) = PanelChoice(label, selected = next == filter) { viewModel.apply(next) }
    val (title, choices) = when (menu) {
        FilterMenu.TYPE -> R.string.filter_title_type to listOf(null, false, true).map { choice(typeLabel(it), filter.copy(isSeries = it)) }
        FilterMenu.GENRE -> R.string.filter_title_genre to
            listOf(choice(any, filter.copy(genre = null))) + index.genres.map { choice(it, filter.copy(genre = it)) }
        FilterMenu.YEAR -> R.string.filter_title_year to
            listOf(choice(any, filter.copy(years = null))) +
            BrowseCollections.yearRanges(viewModel.currentYear).map { choice(it.label, filter.copy(years = it)) }
        FilterMenu.LANGUAGE -> R.string.filter_title_language to
            listOf(choice(any, filter.copy(languages = emptySet()))) + index.languages.map { choice(it, filter.copy(languages = setOf(it))) }
        FilterMenu.COUNTRY -> R.string.filter_title_country to
            listOf(choice(any, filter.copy(countries = emptySet()))) + index.countries.map { choice(it, filter.copy(countries = setOf(it))) }
        FilterMenu.SORT -> R.string.filter_title_sort to TitleSort.entries.map { choice(it.label, filter.copy(sort = it)) }
    }
    SidePanel(stringResource(title), onDismiss, choices)
}

@Composable
private fun Unavailable(onRetry: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        NsStateMessage(
            title = stringResource(R.string.discover_failed_title), message = stringResource(R.string.discover_failed_body),
            actionLabel = stringResource(R.string.discover_retry), onAction = onRetry, isError = true
        )
    }
}
