package com.nowshowing.tv.ui.mood

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nowshowing.tv.R
import com.nowshowing.tv.domain.mood.MoodRecommendationEngine
import com.nowshowing.tv.ui.common.*
import com.nowshowing.tv.ui.theme.*

@Composable
fun MoodScreen(
    viewModel: MoodViewModel,
    onNavigate: (String) -> Unit,
    onTitleClick: (String, String) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showYears by remember { mutableStateOf(false) }
    val gridState = rememberLazyGridState()
    val actions = LocalTitleActions.current
    if (showYears) YearPanel(uiState.selectedYear, { showYears = false }, viewModel::selectYear)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NsBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = NsSpacing.safeMarginVertical)
        ) {
            // Header Row: Title & "Surprise Me" Button
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = NsSpacing.pageMargin),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.mood_how_are_you_feeling),
                        style = NsTypography.Title
                    )
                    Text(
                        text = uiState.statusMessage,
                        color = NsTextTertiary,
                        fontSize = 16.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                NsActionButton(stringResource(R.string.filter_year, uiState.selectedYear?.toString() ?: stringResource(R.string.filter_any)), null) { showYears = true }
                Spacer(Modifier.width(12.dp))
                NsActionButton(stringResource(R.string.mood_surprise_me), Icons.Default.AutoAwesome) { viewModel.surpriseMe() }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Horizontal Mood Palette Carousel
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(horizontal = NsSpacing.pageMargin, vertical = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(MoodRecommendationEngine.MOODS, key = { it.name }) { mood ->
                    NsChip(mood.label, uiState.selectedMood?.name == mood.name, leading = mood.emoji) { viewModel.selectMood(mood) }
                }
            }

            // Results Grid
            if (uiState.isLoading && uiState.recommendations.isEmpty()) {
                PosterGridPlaceholder()
            } else if (uiState.recommendations.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    NsStateMessage(
                        title = if (uiState.selectedMood == null) stringResource(R.string.mood_select_a_mood) else stringResource(R.string.mood_no_matches_in_current_collection),
                        message = if (uiState.selectedMood == null) "Choose how you're feeling to discover matching titles." else uiState.statusMessage,
                        actionLabel = if (uiState.selectedYear != null) "Clear Year Filter" else if (uiState.selectedMood != null) "Try Again" else null,
                        onAction = {
                            if (uiState.selectedYear != null) viewModel.selectYear(null)
                            else viewModel.retry()
                        }
                    )
                }
            } else {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Adaptive(minSize = 145.dp),
                    contentPadding = PaddingValues(start = NsSpacing.pageMargin, end = NsSpacing.pageMargin, top = 12.dp, bottom = 32.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(uiState.recommendations, key = { it.imdbID }) { movie ->
                        NsPosterCard(
                            focusKey = FocusKey.of("mood", movie.imdbID),
                            title = movie.title,
                            posterUrl = movie.poster,
                            year = movie.year,
                            badge = if (movie.rating > 0f) "★ ${movie.rating}" else null,
                            width = 145.dp,
                            height = 218.dp,
                            onClick = { onTitleClick(movie.imdbID, movie.type) },
                            onContextAction = { actions(TitleRef(movie.imdbID, movie.title, movie.year, movie.type, movie.poster)) }
                        )
                    }
                }
            }
        }
    }
}

