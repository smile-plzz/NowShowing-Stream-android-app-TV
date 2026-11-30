package com.nowshowing.tv.ui.browse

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
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowshowing.tv.ui.common.TvFocusableCard
import com.nowshowing.tv.ui.common.TvTopBar
import com.nowshowing.tv.ui.theme.NsAccent
import com.nowshowing.tv.ui.theme.NsBackground
import com.nowshowing.tv.ui.theme.NsFocusBorder
import com.nowshowing.tv.ui.theme.NsSurface1
import com.nowshowing.tv.ui.theme.NsTextTertiary
import com.nowshowing.tv.ui.theme.NsTextPrimary

@Composable
fun BrowseScreen(
    kind: String,
    viewModel: BrowseViewModel,
    onNavigate: (String) -> Unit,
    onTitleClick: (String, String) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val gridState = rememberLazyGridState()
    var filterMenu by remember { mutableStateOf<String?>(null) }
    if (filterMenu != null) androidx.compose.material3.AlertDialog(
        onDismissRequest = { filterMenu = null },
        title = { Text(if (filterMenu == "genre") "Genre · loaded titles only" else "Start year · loaded titles only") },
        text = { androidx.compose.foundation.lazy.LazyColumn(Modifier.height(260.dp)) {
            item { com.nowshowing.tv.ui.player.TvPlayerActionButton("All", null) {
                if (filterMenu == "genre") viewModel.setGenre(null) else viewModel.setYear(null)
                filterMenu = null
            } }
            if (filterMenu == "genre") {
                items(uiState.genres.size) { i -> com.nowshowing.tv.ui.player.TvPlayerActionButton(uiState.genres[i], null) { viewModel.setGenre(uiState.genres[i]); filterMenu = null } }
            } else {
                items(uiState.years.size) { i -> com.nowshowing.tv.ui.player.TvPlayerActionButton(uiState.years[i].toString(), null) { viewModel.setYear(uiState.years[i]); filterMenu = null } }
            }
        } },
        confirmButton = { com.nowshowing.tv.ui.player.TvPlayerActionButton("Done", null) { filterMenu = null } }
    )
    val failure by com.nowshowing.tv.data.repository.MetadataHealth.failure.collectAsStateWithLifecycle()

    LaunchedEffect(kind) {
        viewModel.loadBrowse(kind)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NsBackground)
    ) {
        TvTopBar(currentRoute = if (kind == "tv") "tv" else "movies", onNavigate = onNavigate)

        // Header and Sort Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 48.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = uiState.title,
                color = NsTextPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )

            // Sort Pills
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SortMode.values().forEach { mode ->
                    SortPill(
                        label = mode.label,
                        isSelected = uiState.sortMode == mode,
                        onClick = { viewModel.setSortMode(mode) }
                    )
                }
            }
        }

        androidx.compose.foundation.lazy.LazyRow(contentPadding = PaddingValues(horizontal = 48.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            item { com.nowshowing.tv.ui.player.TvPlayerActionButton("Genre: ${uiState.genre ?: "All"}", null) { filterMenu = "genre" } }
            item { com.nowshowing.tv.ui.player.TvPlayerActionButton("Year: ${uiState.year ?: "All"}", null) { filterMenu = "year" } }
            item { com.nowshowing.tv.ui.player.TvPlayerActionButton("Clear filters", null) { viewModel.clearFilters() } }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 48.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(if (uiState.isLoading) "Loading collection…" else (uiState.message ?: "${uiState.items.size}/${uiState.totalLoaded} loaded titles · curated collection; unknown values last."), color = NsTextTertiary, fontSize = 14.sp, modifier = Modifier.weight(1f))
            com.nowshowing.tv.ui.player.TvPlayerActionButton("Refresh collection", null, enabled = !uiState.isLoading) { viewModel.retryBrowse(kind) }
        }
        if (uiState.isLoading && uiState.items.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = NsAccent)
            }
        } else if (uiState.items.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(40.dp), verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (uiState.totalLoaded > 0) "No loaded titles match these filters" else "Titles are unavailable", color = NsTextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(failure?.message ?: "Try loading this collection again.", color = NsTextTertiary, fontSize = 16.sp)
                Spacer(Modifier.height(16.dp))
                com.nowshowing.tv.ui.player.TvPlayerActionButton("Clear filters", null) { viewModel.clearFilters() }
                com.nowshowing.tv.ui.player.TvPlayerActionButton("Retry collection", null) { viewModel.retryBrowse(kind) }
                Spacer(Modifier.height(8.dp))
                com.nowshowing.tv.ui.player.TvPlayerActionButton("Metadata settings", null) { onNavigate("settings") }
            }
        } else {
            LazyVerticalGrid(
                    state = gridState,
                columns = GridCells.Adaptive(minSize = 145.dp),
                contentPadding = PaddingValues(horizontal = 48.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(uiState.items, key = { it.imdbID }) { movie ->
                    TvFocusableCard(
                        title = movie.title,
                        posterUrl = if (movie.poster != "N/A") movie.poster ?: "" else "",
                        year = movie.year,
                        rating = if (movie.imdbRating != "N/A") movie.imdbRating ?: "" else "",
                        onClick = { onTitleClick(movie.imdbID, if (kind == "tv") "series" else "movie") }
                    )
                }
            }
        }
    }
}

@Composable
private fun SortPill(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isFocused) 1.06f else 1.0f,
        animationSpec = androidx.compose.animation.core.tween(150, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "sort_pill_scale"
    )

    val bg = when {
        isFocused -> NsFocusBorder
        isSelected -> NsSurface1
        else -> Color.Transparent
    }

    val contentColor = when {
        isFocused -> Color.Black
        isSelected -> NsAccent
        else -> NsTextTertiary
    }

    Box(
        modifier = Modifier
            .scale(scale)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(
                width = if (isFocused) 2.dp else if (isSelected) 1.dp else 0.dp,
                color = if (isFocused) Color.White else if (isSelected) NsAccent.copy(alpha = 0.5f) else Color.Transparent,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            color = contentColor,
            fontSize = 12.sp,
            fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Medium
        )
    }
}
