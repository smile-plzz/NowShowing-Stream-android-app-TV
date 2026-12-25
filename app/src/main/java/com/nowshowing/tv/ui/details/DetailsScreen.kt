package com.nowshowing.tv.ui.details

import com.nowshowing.tv.ui.browse.startYear
import com.nowshowing.tv.BuildConfig
import com.nowshowing.tv.library.TitleRequest
import com.nowshowing.tv.library.runtimeMinutes
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import com.nowshowing.tv.ui.common.NsActionButton
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Source
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import com.nowshowing.tv.ui.common.rememberReturnFocusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.nowshowing.tv.domain.source.SourceRegistry
import com.nowshowing.tv.ui.common.TvContentRow
import com.nowshowing.tv.ui.theme.*

@Composable
fun DetailsScreen(
    imdbId: String,
    type: String,
    viewModel: DetailsViewModel,
    onPlay: (String, Int, Int, String) -> Unit,
    onPlayLibrary: (String, Int, Int, String) -> Unit,
    onSelectRecommended: (String, String) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val detailsScroll = rememberLazyListState()
    var showSourceSelector by remember { mutableStateOf(false) }

    LaunchedEffect(imdbId, type) {
        viewModel.loadDetails(imdbId, type)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
    ) {
        if (uiState.isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = AccentCyan)
            }
        } else {
            val detail = uiState.detail
            if (detail == null) {
                val (recoveryFocus, _) = rememberReturnFocusRequester("details-action:play")
                val focusState = com.nowshowing.tv.ui.common.LocalReturnFocus.current
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(com.nowshowing.tv.data.repository.MetadataHealth.failure.value?.message ?: "Could not load title details.", color = TextMuted, fontSize = 16.sp)
                        NsActionButton("Retry details", null, modifier = Modifier.focusRequester(recoveryFocus)) {
                            focusState?.pending = "details-action:play"
                            com.nowshowing.tv.data.repository.MetadataHealth.retry()
                            viewModel.loadDetails(imdbId, type)
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = detailsScroll,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 48.dp)
                ) {
                    if (com.nowshowing.tv.data.repository.MetadataHealth.usedStaleCache) {
                        item(key = "stale_notice") { Text(androidx.compose.ui.res.stringResource(com.nowshowing.tv.R.string.details_some_metadata_this_session_uses),
                            color = TextMuted, fontSize = 16.sp, modifier = Modifier.padding(horizontal = 48.dp, vertical = 8.dp)) }
                    }
                    // Hero Backdrop & Main Metadata Row
                    item(key = "header_info") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(380.dp)
                        ) {
                            // Backdrop Image with Coil size downsampling and crossfade
                            if (!detail.poster.isNullOrBlank() && detail.poster != "N/A") {
                                val context = LocalContext.current
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(detail.poster)
                                        .size(1280, 720)
                                        .crossfade(300)
                                        .build(),
                                    contentDescription = detail.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            // Dark Vertical Gradient
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Black.copy(alpha = 0.6f),
                                                Color.Black.copy(alpha = 0.95f),
                                                BgDark
                                            )
                                        )
                                    )
                            )

                            // Left-Edge Horizontal Gradient Scrim for 100% typography & poster contrast
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(
                                                Color(0xFF0D0E12),
                                                Color(0xFF0D0E12).copy(alpha = 0.65f),
                                                Color.Transparent
                                            ),
                                            startX = 0f,
                                            endX = 850f
                                        )
                                    )
                            )

                            // Poster + Details layout
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 48.dp, vertical = 20.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                // Poster Card
                                Box(
                                    modifier = Modifier
                                        .width(180.dp)
                                        .height(270.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(SurfaceDark)
                                        .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                                ) {
                                    if (!detail.poster.isNullOrBlank() && detail.poster != "N/A") {
                                        val context = LocalContext.current
                                        AsyncImage(
                                            model = ImageRequest.Builder(context)
                                                .data(detail.poster)
                                                .size(300, 450)
                                                .crossfade(true)
                                                .build(),
                                            contentDescription = detail.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(28.dp))

                                // Text details & action buttons
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.Bottom
                                ) {
                                    // Title
                                    Text(
                                        text = detail.title,
                                        color = TextPrimary,
                                        fontSize = 32.sp,
                                        fontWeight = FontWeight.Black,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    Spacer(modifier = Modifier.height(8.dp))

                                    // Tags row: Year, Genre, Rating, Runtime, Rated
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        TagBadge(text = detail.year)
                                        if (!detail.genre.isNullOrBlank() && detail.genre != "N/A") {
                                            detail.genre.split(",").take(3).forEach { g ->
                                                TagBadge(text = g.trim())
                                            }
                                        }
                                        if (!detail.imdbRating.isNullOrBlank() && detail.imdbRating != "N/A") {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(SurfaceVariant)
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Star,
                                                    contentDescription = null,
                                                    tint = AccentGold,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text(
                                                    text = detail.imdbRating,
                                                    color = AccentGold,
                                                    fontSize = 16.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                        if (!detail.runtime.isNullOrBlank() && detail.runtime != "N/A") {
                                            TagBadge(text = detail.runtime)
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    // Plot
                                    Text(
                                        text = detail.plot ?: "",
                                        color = TextMuted,
                                        fontSize = 16.sp,
                                        lineHeight = 18.sp,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    if (!detail.director.isNullOrBlank() && detail.director != "N/A") {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(text = "Director: ", color = TextMuted, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                            Text(text = detail.director, color = TextSecondary, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    if (!detail.actors.isNullOrBlank() && detail.actors != "N/A") {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(text = "Starring: ", color = TextMuted, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                            Text(text = detail.actors, color = TextSecondary, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(14.dp))

                                    // Primary Action Buttons Row
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                        modifier = Modifier.horizontalScroll(rememberScrollState())
                                    ) {
                                        // Play / Resume Button
                                        if (BuildConfig.WEB_SOURCES) DetailActionButton(
                                            label = playLabel(uiState.type, uiState.selectedSeason, uiState.selectedEpisode),
                                            icon = Icons.Default.PlayArrow,
                                            isPrimary = true,
                                            onClick = {
                                                onPlay(
                                                    detail.imdbID,
                                                    uiState.selectedSeason,
                                                    uiState.selectedEpisode,
                                                    uiState.type
                                                )
                                            }
                                        )

                                        LibraryPlayButton(
                                            TitleRequest(
                                                detail.imdbID, detail.title, startYear(detail.year), uiState.type == "series",
                                                uiState.selectedSeason, uiState.selectedEpisode, runtimeMinutes(detail.runtime)
                                            )
                                        ) { onPlayLibrary(detail.imdbID, uiState.selectedSeason, uiState.selectedEpisode, uiState.type) }

                                        // Watchlist Toggle
                                        DetailActionButton(
                                            label = if (uiState.isInWatchlist) "In Watchlist" else "Watchlist",
                                            icon = if (uiState.isInWatchlist) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                            isPrimary = false,
                                            onClick = { viewModel.toggleWatchlist() }
                                        )

                                        // Watched Toggle
                                        DetailActionButton(
                                            label = if (uiState.isWatched) "Watched" else "Mark Watched",
                                            icon = Icons.Default.Check,
                                            isPrimary = false,
                                            isWatched = uiState.isWatched,
                                            onClick = { viewModel.toggleTitleWatched() }
                                        )

                                        // Source Selector Trigger
                                        if (BuildConfig.WEB_SOURCES) DetailActionButton(
                                            label = "Source: ${uiState.selectedSource.name}",
                                            icon = Icons.Default.Source,
                                            isPrimary = false,
                                            onClick = { showSourceSelector = !showSourceSelector }
                                        )
                                    }
                                    LibraryMissingHint()
                                }
                            }
                        }
                    }

                    // Source Switcher Row (if toggled)
                    if (showSourceSelector) {
                        item(key = "source_selector") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 48.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = "Select Streaming Provider",
                                    color = TextPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(SourceRegistry.UNSUPPORTED_WEB_SOURCES) { src ->
                                        SourceChip(
                                            source = src,
                                            isSelected = uiState.selectedSource.name == src.name,
                                            onClick = {
                                                viewModel.setSource(src)
                                                showSourceSelector = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // TV Series Seasons & Episodes Selector
                    if (uiState.type == "series" && uiState.totalSeasons > 0) {
                        item(key = "seasons_row") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 48.dp, vertical = 14.dp)
                            ) {
                                Text(
                                    text = "Seasons",
                                    color = TextPrimary,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(uiState.totalSeasons) { index ->
                                        val seasonNum = index + 1
                                        SeasonPill(
                                            season = seasonNum,
                                            isSelected = uiState.selectedSeason == seasonNum,
                                            onClick = { viewModel.selectSeason(seasonNum) }
                                        )
                                    }
                                }
                            }
                        }

                        if (uiState.episodesLoading || uiState.episodeError != null) {
                            item(key = "episodes_status") {
                                Column(Modifier.fillMaxWidth().padding(horizontal = 48.dp, vertical = 8.dp)) {
                                    Text(if (uiState.episodesLoading) "Loading season ${uiState.selectedSeason} episodes..."
                                        else uiState.episodeError.orEmpty(), color = TextMuted, fontSize = 16.sp)
                                    if (!uiState.episodesLoading) {
                                        NsActionButton("Retry episodes", null) {
                                            viewModel.retryEpisodes()
                                        }
                                    }
                                }
                            }
                        }

                        // Episodes Row
                        if (uiState.episodes.isNotEmpty()) {
                            item(key = "episodes_row") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 48.dp, vertical = 8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Season ${uiState.selectedSeason} Episodes",
                                            color = NsTextPrimary,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (uiState.selectedEpisode > 0) {
                                            DetailActionButton(
                                                label = "Mark up to E${uiState.selectedEpisode} Watched",
                                                icon = Icons.Default.DoneAll,
                                                isPrimary = false,
                                                onClick = {
                                                    viewModel.markPreviousEpisodesWatched(uiState.selectedSeason, uiState.selectedEpisode)
                                                }
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        items(items = uiState.episodes, key = { ep -> ep.imdbID.ifBlank { "${uiState.selectedSeason}_${ep.episode}" } }) { ep ->
                                            val epNum = ep.episode.toIntOrNull() ?: 1
                                            val isEpWatched = uiState.watchedEpisodes.contains(Pair(uiState.selectedSeason, epNum))
                                            EpisodeCard(
                                                episode = ep,
                                                isSelected = uiState.selectedEpisode == epNum,
                                                isWatched = isEpWatched,
                                                onClick = {
                                                    viewModel.selectEpisode(epNum)
                                                    onPlay(
                                                        detail.imdbID,
                                                        uiState.selectedSeason,
                                                        epNum,
                                                        "series"
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Metadata details: Director, Cast, Country
                    item(key = "cast_details") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 48.dp, vertical = 12.dp)
                        ) {
                            if (!detail.director.isNullOrBlank() && detail.director != "N/A") {
                                Text(
                                    text = "Director: ${detail.director}",
                                    color = TextMuted,
                                    fontSize = 16.sp
                                )
                            }
                            if (!detail.actors.isNullOrBlank() && detail.actors != "N/A") {
                                Text(
                                    text = "Cast: ${detail.actors}",
                                    color = TextMuted,
                                    fontSize = 16.sp
                                )
                            }
                            if (!detail.country.isNullOrBlank() && detail.country != "N/A") {
                                Text(
                                    text = "Country: ${detail.country}",
                                    color = TextMuted,
                                    fontSize = 16.sp
                                )
                            }
                        }
                    }

                    // Recommended Titles
                    if (uiState.recommendations.isNotEmpty()) {
                        item(key = "recommendations") {
                            TvContentRow(
                                title = "More Like This",
                                items = uiState.recommendations,
                                onItemClick = { m ->
                                    onSelectRecommended(
                                        m.imdbID,
                                        if (m.type == "series") "series" else "movie"
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
