package com.nowshowing.tv.ui.home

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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.nowshowing.tv.R
import com.nowshowing.tv.data.db.ContinueItem
import com.nowshowing.tv.data.model.OmdbTitleDetail
import com.nowshowing.tv.ui.common.CardShape
import com.nowshowing.tv.ui.common.FocusKey
import com.nowshowing.tv.ui.common.LibraryChanges
import com.nowshowing.tv.ui.common.LocalTitleActions
import com.nowshowing.tv.ui.common.NsActionButton
import com.nowshowing.tv.ui.common.NsPosterCard
import com.nowshowing.tv.ui.common.SectionHeading
import com.nowshowing.tv.ui.common.ShimmerBox
import com.nowshowing.tv.ui.common.TitleRef
import com.nowshowing.tv.ui.common.TvContentRow
import com.nowshowing.tv.ui.common.focusSurface
import com.nowshowing.tv.ui.common.keepWholeInView
import com.nowshowing.tv.ui.navigation.LocalShellFocus
import com.nowshowing.tv.ui.theme.*

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onNavigate: (String) -> Unit,
    onTitleClick: (String, String) -> Unit,
    onPlayClick: (String, Int, Int, String) -> Unit,
    onResume: (String, Int, Int, String) -> Unit
) {
    val changes by LibraryChanges.version.collectAsStateWithLifecycle()
    LaunchedEffect(changes) { if (changes > 0) viewModel.refreshHistory() }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val recoveryFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    var focusedRecovery by rememberSaveable { mutableStateOf(false) }
    val emptyFailure = !uiState.isLoading && uiState.message != null && uiState.heroTitle == null &&
        uiState.trending.isEmpty() && uiState.popularMovies.isEmpty() && uiState.popularTv.isEmpty() &&
        uiState.genreRows.all { it.items.isEmpty() }
    LaunchedEffect(emptyFailure) {
        if (emptyFailure && !focusedRecovery) {
            listState.scrollToItem((if (uiState.recentlyOpened.isNotEmpty()) 1 else 0) + (if (uiState.continueWatching.isNotEmpty()) 1 else 0))
            withFrameNanos { }
            focusedRecovery = runCatching { recoveryFocus.requestFocus(); true }.getOrDefault(false)
        }
    }
    val historyFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    var restoreHistoryFocus by remember { mutableStateOf(false) }
    LaunchedEffect(restoreHistoryFocus) { if (restoreHistoryFocus) { withFrameNanos { }; historyFocus.requestFocus(); restoreHistoryFocus = false } }
    var manageHistory by rememberSaveable { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshHistory()
        }
        lifecycle.addObserver(observer)
        viewModel.refreshHistory()
        onDispose { lifecycle.removeObserver(observer) }
    }
    // The list keeps its place when the featured title arrives late, which would leave it above the screen.
    val shell = LocalShellFocus.current
    val openedWithHero = remember { uiState.heroTitle != null }
    LaunchedEffect(uiState.heroTitle != null) {
        if (uiState.heroTitle != null && !openedWithHero && shell?.viewerMoved != true) listState.scrollToItem(0)
    }

    if (manageHistory) {
        HistoryManager(
            recent = uiState.recentlyOpened, native = uiState.continueWatching,
            onClose = { manageHistory = false; restoreHistoryFocus = true },
            onRemoveRecent = viewModel::removeRecent, onMarkWatched = viewModel::markWatched,
            onRemoveNative = viewModel::removeContinue
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NsBackground)
    ) {
        run {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 48.dp)
            ) {
                // Hero Banner
                uiState.heroTitle?.let { hero ->
                    item(key = "hero_banner") {
                        HomeHeroBanner(
                            hero = hero,
                            onPlay = {
                                onPlayClick(
                                    hero.imdbID,
                                    1,
                                    1,
                                    if (hero.type == "series") "series" else "movie"
                                )
                            },
                            onMoreInfo = {
                                onTitleClick(
                                    hero.imdbID,
                                    if (hero.type == "series") "series" else "movie"
                                )
                            }
                        )
                    }
                }

                if (uiState.heroTitle == null && uiState.isLoading) {
                    item(key = "hero_loading") {
                        ShimmerBox(Modifier.fillMaxWidth().height(340.dp).padding(horizontal = 48.dp, vertical = 12.dp))
                    }
                }
                // Continue Watching
                if (uiState.continueWatching.isNotEmpty()) {
                    item(key = "continue_watching") {
                        ContinueWatchingRow(
                            items = uiState.continueWatching,
                            onItemClick = { item ->
                                onResume(item.imdbID, item.season, item.episode, item.type)
                            }
                        )
                    }
                }

                if (uiState.recentlyOpened.isNotEmpty()) {
                    item(key = "recently_opened") {
                        RecentlyOpenedRow(uiState.recentlyOpened) {
                            onPlayClick(it.imdbID, it.season, it.episode, it.type)
                        }
                    }
                }
                if (uiState.isLoading || uiState.message != null) item(key = "load_feedback") {
                    Column(Modifier.padding(horizontal = 48.dp, vertical = 8.dp)) {
                        if (uiState.isLoading) Text(stringResource(R.string.home_loading_more_shelves), color = NsTextTertiary, fontSize = 16.sp)
                        uiState.message?.let { Text(it, color = NsTextTertiary, fontSize = 16.sp) }
                        if (!uiState.isLoading) {
                            NsActionButton(stringResource(R.string.home_retry_metadata), null, modifier = Modifier.focusRequester(recoveryFocus)) { viewModel.retryMetadata() }
                            if (uiState.message != null) NsActionButton(stringResource(R.string.home_metadata_settings), null) { onNavigate("settings") }
                        }
                    }
                }
                // Mood Teaser Banner
                item(key = "mood_teaser") {
                    MoodTeaserBanner(onClick = { onNavigate("mood") })
                }

                // Shelves in the user's saved order, minus hidden ones.
                items(HomeShelves.visibleOrder(uiState.shelfOrder, uiState.hiddenShelves), key = { it }) { id ->
                    val genre = uiState.genreRows.firstOrNull { it.seed.id == id }
                    when {
                        id == HomeShelves.TRENDING -> TvContentRow(
                            title = stringResource(R.string.home_featured_picks), isLoading = uiState.isLoading, items = uiState.trending,
                            onItemClick = { m -> onTitleClick(m.imdbID, if (m.type == "series") "series" else "movie") }
                        )
                        genre != null -> TvContentRow(
                            title = genre.seed.label, isLoading = uiState.isLoading, items = genre.items,
                            onItemClick = { m -> onTitleClick(m.imdbID, if (m.type == "series") "series" else "movie") }
                        )
                        id == HomeShelves.POP_MOVIES -> TvContentRow(
                            title = stringResource(R.string.home_curated_movies), isLoading = uiState.isLoading, items = uiState.popularMovies,
                            onItemClick = { m -> onTitleClick(m.imdbID, "movie") }
                        )
                        id == HomeShelves.POP_TV -> TvContentRow(
                            title = stringResource(R.string.home_curated_tv_shows), isLoading = uiState.isLoading, items = uiState.popularTv,
                            onItemClick = { m -> onTitleClick(m.imdbID, "series") }
                        )
                    }
                }
                item(key = "history_heading") {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 48.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.home_find_your_next_watch), color = NsTextTertiary, fontSize = 16.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            NsActionButton(if (uiState.isLoading) stringResource(R.string.home_loading) else stringResource(R.string.browse_refresh), null, enabled = !uiState.isLoading) { viewModel.retryMetadata() }
                            NsActionButton(stringResource(R.string.home_manage_history), null, modifier = Modifier.focusRequester(historyFocus)) { manageHistory = true }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeHeroBanner(
    hero: OmdbTitleDetail,
    onPlay: () -> Unit,
    onMoreInfo: () -> Unit
) {
    Box(
        modifier = Modifier
            .keepWholeInView()
            .fillMaxWidth()
            .height(340.dp)
            .padding(horizontal = 48.dp, vertical = 12.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(NsSurface1)
    ) {
        // Backdrop poster image with Coil size downsampling and crossfade
        if (!hero.poster.isNullOrBlank() && hero.poster != "N/A") {
            val context = LocalContext.current
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(hero.poster)
                    .size(1280, 720)
                    .crossfade(300)
                    .build(),
                contentDescription = hero.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Horizontal gradient shadow overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.95f),
                            Color.Black.copy(alpha = 0.7f),
                            Color.Black.copy(alpha = 0.2f)
                        )
                    )
                )
        )

        // Vertical bottom gradient scrim for 100% text legibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Transparent,
                            NsBackground.copy(alpha = 0.7f),
                            NsBackground
                        )
                    )
                )
        )

        // Text & Action Buttons
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.Center
        ) {
            // Genre and Year tags
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(NsAccent.copy(alpha = 0.2f))
                        .border(1.dp, NsAccent.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = stringResource(R.string.home_featured),
                        color = NsAccent,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = hero.year,
                    color = NsTextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
                if (!hero.imdbRating.isNullOrBlank() && hero.imdbRating != "N/A") {
                    Text(text = "•", color = NsTextTertiary)
                    Text(
                        text = "★ ${hero.imdbRating}",
                        color = NsRatingStar,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (!hero.runtime.isNullOrBlank() && hero.runtime != "N/A") {
                    Text(text = "•", color = NsTextTertiary)
                    Text(text = hero.runtime, color = NsTextTertiary, fontSize = 16.sp)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Title
            Text(
                text = hero.title,
                color = NsTextPrimary,
                fontSize = 32.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Plot
            Text(
                text = hero.plot ?: "",
                color = NsTextTertiary,
                fontSize = 16.sp,
                lineHeight = 18.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(0.6f)
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Action Buttons
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                NsActionButton(stringResource(R.string.play), Icons.Default.PlayArrow, isPrimary = true, focusKey = "home-action:Play", onClick = onPlay)
                NsActionButton(stringResource(R.string.home_more_info), Icons.Default.Info, isPrimary = false, focusKey = "home-action:More Info", onClick = onMoreInfo)
            }
        }
    }
}

@Composable
private fun ContinueWatchingRow(
    items: List<ContinueItem>,
    onItemClick: (ContinueItem) -> Unit
) {
    val actions = LocalTitleActions.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
    ) {
        SectionHeading(stringResource(R.string.home_continue))
        Spacer(modifier = Modifier.height(10.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 48.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(items, key = { it.imdbID }) { item ->
                val epBadge = if (item.type == "series") "S${item.season}:E${item.episode}" else "Resume"
                NsPosterCard(
                    focusKey = FocusKey.of("continue", item.imdbID),
                    title = item.title,
                    posterUrl = item.poster,
                    year = item.year,
                    badge = epBadge,
                    progressFraction = item.progressFraction,
                    onClick = { onItemClick(item) },
                    onContextAction = { actions(TitleRef(item.imdbID, item.title, item.year, item.type, item.poster)) }
                )
            }
        }
    }
}

@Composable
private fun MoodTeaserBanner(onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 48.dp, vertical = 10.dp)
            .focusSurface(isFocused, CardShape, scale = NsMotion.WIDE_FOCUS_SCALE)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 26.dp, vertical = 18.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = "🎭", fontSize = 28.sp)
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(
                    text = stringResource(R.string.home_not_sure_what_to_watch),
                    color = if (isFocused) NsAccent else NsTextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Text(
                    text = stringResource(R.string.home_tell_us_your_mood_and),
                    color = NsTextSecondary,
                    fontSize = 16.sp
                )
            }
        }
    }
}

