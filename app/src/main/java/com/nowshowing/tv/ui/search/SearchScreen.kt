package com.nowshowing.tv.ui.search

import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nowshowing.tv.R
import com.nowshowing.tv.ui.common.*
import com.nowshowing.tv.ui.theme.*

@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onNavigate: (String) -> Unit,
    onTitleClick: (String, String) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val gridState = rememberLazyGridState()
    val actions = LocalTitleActions.current
    var yearPanel by remember { mutableStateOf(false) }
    var voiceError by remember { mutableStateOf<String?>(null) }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                voiceError = null
                viewModel.setQuery(spoken)
                viewModel.executeSearch(spoken, reset = true)
            }
        }
    }

    val launchVoiceSearch: () -> Unit = {
        voiceError = null
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak a movie or TV show title…")
            }
            voiceLauncher.launch(intent)
        } catch (e: Exception) {
            voiceError = "Voice search is unavailable on this device."
        }
    }
    if (yearPanel) YearPanel(uiState.year, { yearPanel = false }, viewModel::setYearFilter)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NsBackground)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = NsSpacing.pageMargin, end = NsSpacing.pageMargin, top = 20.dp)
        ) {
            // Left Column: Search input, Type filters, Keyboard, Recent searches
            Column(
                modifier = Modifier
                    .width(360.dp)
                    .fillMaxHeight()
                    .testTag("search-controls")
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    androidx.compose.material3.OutlinedTextField(
                        value = uiState.query, onValueChange = viewModel::setQuery,
                        label = { Text(stringResource(R.string.search_movie_or_series_title)) },
                        placeholder = { Text(stringResource(R.string.search_type_or_speak_title)) },
                        singleLine = true, modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { viewModel.executeSearch(reset = true) })
                    )
                    KeyButton(stringResource(R.string.search_voice_search), launchVoiceSearch, Modifier.width(56.dp).height(56.dp), icon = Icons.Default.Mic)
                }
                if (voiceError != null) {
                    Text(
                        text = voiceError.orEmpty(),
                        color = NsTextSecondary,
                        fontSize = 16.sp,
                        modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                // Type Filter Pills
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    NsChip(stringResource(R.string.search_all), uiState.selectedType == "all") { viewModel.setTypeFilter("all") }
                    NsChip(stringResource(R.string.nav_movies), uiState.selectedType == "movie") { viewModel.setTypeFilter("movie") }
                    NsChip(stringResource(R.string.search_tv_series), uiState.selectedType == "series") { viewModel.setTypeFilter("series") }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NsChip(uiState.year?.toString() ?: "Any year", uiState.year != null) { yearPanel = true }
                    NsChip(stringResource(R.string.search_clear_filters), false) { viewModel.clearFilters() }
                }
                Spacer(Modifier.height(8.dp))
                // On-Screen D-Pad Alphanumeric Keyboard
                TvOnScreenKeyboard(
                    onChar = { viewModel.onCharInput(it) },
                    onSpace = { viewModel.onCharInput(' ') },
                    onBackspace = { viewModel.onBackspace() },
                    onClear = { viewModel.onClear() },
                    onSearch = { viewModel.executeSearch(reset = true) }
                )

                // Recent searches
                if (uiState.recentSearches.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.search_recent_searches),
                        color = NsTextTertiary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(uiState.recentSearches) { q ->
                            NsChip(q) { viewModel.executeSearch(q, reset = true) }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(32.dp))

            // Right Column: Search Results Grid
            Box(
                modifier = Modifier
                    .fillMaxSize()
            ) {
                if (uiState.isLoading && uiState.results.isEmpty()) {
                    PosterGridPlaceholder(PaddingValues(bottom = 32.dp))
                } else if (!uiState.errorMessage.isNullOrBlank() && uiState.results.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        NsStateMessage(
                            title = stringResource(R.string.search_search_service_unavailable),
                            message = uiState.errorMessage.orEmpty(),
                            actionLabel = stringResource(R.string.search_retry_search_2),
                            onAction = { viewModel.retrySearch() },
                            isError = true
                        )
                    }
                } else if (uiState.results.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        val isQueryActive = uiState.resultQuery.isNotBlank() || uiState.query.isNotBlank()
                        val activeQ = uiState.resultQuery.ifBlank { uiState.query }
                        NsStateMessage(
                            title = if (isQueryActive) "No results found for \"$activeQ\"" else "Search Movies & TV Series",
                            message = if (isQueryActive) stringResource(R.string.search_no_titles_matched_your_query) else stringResource(R.string.search_type_a_title_using_the),
                            icon = Icons.Default.Search
                        )
                    }
                } else {
                    Column(Modifier.fillMaxSize()) {
                        uiState.errorMessage?.let {
                            Text(it, color = NsTextSecondary, fontSize = 16.sp, modifier = Modifier.padding(bottom = 8.dp))
                            NsActionButton(stringResource(R.string.search_retry_search), null, enabled = !uiState.isLoading) { viewModel.retrySearch() }
                        }
                        Text(
                            text = "${uiState.results.size} of ${uiState.totalResults} results · ${uiState.resultQuery}",
                            style = NsTypography.Caption,
                            color = NsTextSecondary,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Adaptive(minSize = 145.dp),
                            contentPadding = PaddingValues(bottom = 32.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(uiState.results, key = { it.imdbID }) { movie ->
                                NsPosterCard(
                                    focusKey = FocusKey.of("search", movie.imdbID),
                                    title = movie.title,
                                    posterUrl = if (movie.poster != "N/A") movie.poster else "",
                                    year = movie.year,
                                    badge = if (movie.type == "series") "Series" else null,
                                    width = 145.dp,
                                    height = 218.dp,
                                    onClick = { onTitleClick(movie.imdbID, movie.type) },
                                    onContextAction = { actions(TitleRef(movie.imdbID, movie.title, movie.year, movie.type, movie.poster.takeIf { it != "N/A" }.orEmpty())) }
                                )
                            }
                            if (uiState.results.size < uiState.totalResults) item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                                NsActionButton(if (uiState.isLoading) stringResource(R.string.home_loading) else stringResource(R.string.search_load_more), null, enabled = !uiState.isLoading) { viewModel.executeSearch(reset = false) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvOnScreenKeyboard(
    onChar: (Char) -> Unit,
    onSpace: () -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onSearch: () -> Unit
) {
    val rows = listOf(
        listOf('A', 'B', 'C', 'D', 'E', 'F'),
        listOf('G', 'H', 'I', 'J', 'K', 'L'),
        listOf('M', 'N', 'O', 'P', 'Q', 'R'),
        listOf('S', 'T', 'U', 'V', 'W', 'X'),
        listOf('Y', 'Z', '1', '2', '3', '4'),
        listOf('5', '6', '7', '8', '9', '0')
    )

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        rows.forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                row.forEach { char ->
                    KeyButton(text = char.toString(), onClick = { onChar(char) }, modifier = Modifier.weight(1f))
                }
            }
        }

        // Action Keys Row: Space, Backspace, Clear, Search
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp)
        ) {
            KeyButton(stringResource(R.string.search_space), onClick = onSpace, modifier = Modifier.weight(1.5f))
            KeyButton(stringResource(R.string.search_backspace), icon = Icons.AutoMirrored.Filled.Backspace, onClick = onBackspace, modifier = Modifier.weight(1f))
            KeyButton(stringResource(R.string.search_clear), icon = Icons.Default.Clear, onClick = onClear, modifier = Modifier.weight(1f))
            KeyButton(stringResource(R.string.nav_search), icon = Icons.Default.Search, onClick = onSearch, modifier = Modifier.weight(1.5f), isAccent = true)
        }
    }
}

/** One key. Holds a letter or, for actions, an icon. */
@Composable
private fun KeyButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null, isAccent: Boolean = false
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Box(
        modifier
            .height(38.dp)
            .focusSurface(focused, RoundedCornerShape(8.dp), fill = if (isAccent) NsAccent else NsSurface1,
                focusedFill = if (isAccent) NsAccent else NsSurface2, ring = if (isAccent) NsTextPrimary else NsAccent)
            .clickable(interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (icon == null) Text(text, style = NsTypography.Micro, color = NsTextPrimary, fontWeight = FontWeight.Bold)
        else Icon(icon, text, Modifier.size(20.dp), tint = NsTextPrimary)
    }
}
