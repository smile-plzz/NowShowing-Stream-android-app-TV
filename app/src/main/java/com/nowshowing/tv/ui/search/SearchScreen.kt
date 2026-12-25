package com.nowshowing.tv.ui.search

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import com.nowshowing.tv.ui.theme.FocusGlow
import com.nowshowing.tv.ui.theme.CardBorder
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Mic
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    var yearDialog by remember { mutableStateOf(false) }
    var yearText by remember { mutableStateOf("") }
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
    if (yearDialog) androidx.compose.material3.AlertDialog(
        onDismissRequest = { yearDialog = false },
        title = { Text(androidx.compose.ui.res.stringResource(com.nowshowing.tv.R.string.mood_release_year)) },
        text = { Column {
            Text(androidx.compose.ui.res.stringResource(com.nowshowing.tv.R.string.search_omdb_title_search_optional_year))
            androidx.compose.material3.OutlinedTextField(yearText, { yearText = it.filter(Char::isDigit).take(4) }, label = { Text(androidx.compose.ui.res.stringResource(com.nowshowing.tv.R.string.search_year)) })
        } },
        confirmButton = { NsActionButton("Apply year", null,
            enabled = yearText.toIntOrNull()?.let { it in 1888..2100 } == true) { viewModel.setYearFilter(yearText.toInt()); yearDialog = false } },
        dismissButton = { NsActionButton("Cancel", null) { yearDialog = false } }
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 48.dp, vertical = 8.dp)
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
                        label = { Text(androidx.compose.ui.res.stringResource(com.nowshowing.tv.R.string.search_movie_or_series_title)) },
                        placeholder = { Text(androidx.compose.ui.res.stringResource(com.nowshowing.tv.R.string.search_type_or_speak_title)) },
                        singleLine = true, modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { viewModel.executeSearch(reset = true) })
                    )
                    VoiceSearchButton(onClick = launchVoiceSearch)
                }
                if (voiceError != null) {
                    Text(
                        text = voiceError.orEmpty(),
                        color = com.nowshowing.tv.ui.theme.AccentGold,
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
                    FilterChip(label = "All", isSelected = uiState.selectedType == "all", onClick = { viewModel.setTypeFilter("all") })
                    FilterChip(label = "Movies", isSelected = uiState.selectedType == "movie", onClick = { viewModel.setTypeFilter("movie") })
                    FilterChip(label = "TV Series", isSelected = uiState.selectedType == "series", onClick = { viewModel.setTypeFilter("series") })
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(uiState.year?.toString() ?: "Any year", uiState.year != null) { yearText = uiState.year?.toString().orEmpty(); yearDialog = true }
                    FilterChip("Clear filters", false) { viewModel.clearFilters() }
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
                        text = "Recent Searches",
                        color = TextMuted,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(uiState.recentSearches) { q ->
                            RecentSearchChip(query = q, onClick = { viewModel.executeSearch(q, reset = true) })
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
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = NsAccent)
                    }
                } else if (!uiState.errorMessage.isNullOrBlank() && uiState.results.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        NsStateMessage(
                            title = "Search Service Unavailable",
                            message = uiState.errorMessage.orEmpty(),
                            actionLabel = "Retry Search",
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
                            message = if (isQueryActive) "No titles matched your query. Check spelling or try searching with a release year." else "Type a title using the on-screen keyboard or press the microphone for voice search.",
                            icon = Icons.Default.Search
                        )
                    }
                } else {
                    Column(Modifier.fillMaxSize()) {
                        uiState.errorMessage?.let {
                            Text(it, color = NsTextSecondary, fontSize = 16.sp, modifier = Modifier.padding(bottom = 8.dp))
                            NsActionButton("Retry search", null, enabled = !uiState.isLoading) { viewModel.retrySearch() }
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
                                NsActionButton(if (uiState.isLoading) "Loading…" else "Load more", null, enabled = !uiState.isLoading) { viewModel.executeSearch(reset = false) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (isFocused) NsSurface2 else if (isSelected) NsSurface2.copy(alpha = 0.8f) else NsSurface1)
            .border(
                width = if (isFocused) 2.dp else 1.dp,
                color = if (isFocused) NsAccent else if (isSelected) NsAccent.copy(alpha = 0.6f) else NsSeparator,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = if (isFocused || isSelected) NsTextPrimary else NsTextSecondary,
            fontSize = 16.sp,
            fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Medium
        )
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
            ActionKeyButton(text = "SPACE", onClick = onSpace, modifier = Modifier.weight(1.5f))
            ActionIconButton(icon = Icons.AutoMirrored.Filled.Backspace, contentDesc = "Backspace", onClick = onBackspace, modifier = Modifier.weight(1f))
            ActionIconButton(icon = Icons.Default.Clear, contentDesc = "Clear", onClick = onClear, modifier = Modifier.weight(1f))
            ActionIconButton(icon = Icons.Default.Search, contentDesc = "Search", onClick = onSearch, modifier = Modifier.weight(1.5f), isAccent = true)
        }
    }
}

@Composable
private fun KeyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isFocused) 1.08f else 1.0f,
        animationSpec = androidx.compose.animation.core.tween(120, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "key_scale"
    )

    Box(
        modifier = modifier
            .scale(scale)
            .height(38.dp)
            .shadow(
                elevation = if (isFocused) 8.dp else 0.dp,
                shape = RoundedCornerShape(8.dp),
                spotColor = NsFocusShadow
            )
            .clip(RoundedCornerShape(8.dp))
            .background(if (isFocused) NsSurface2 else NsSurface1)
            .border(
                width = if (isFocused) 2.dp else 1.dp,
                color = if (isFocused) NsAccent else NsSeparator,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (isFocused) NsAccent else NsTextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ActionKeyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isFocused) 1.06f else 1.0f,
        animationSpec = androidx.compose.animation.core.tween(120, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "action_key_scale"
    )

    Box(
        modifier = modifier
            .scale(scale)
            .height(38.dp)
            .shadow(
                elevation = if (isFocused) 8.dp else 0.dp,
                shape = RoundedCornerShape(8.dp),
                spotColor = NsFocusShadow
            )
            .clip(RoundedCornerShape(8.dp))
            .background(if (isFocused) NsSurface2 else NsSurface1)
            .border(
                width = if (isFocused) 2.dp else 1.dp,
                color = if (isFocused) NsAccent else NsSeparator,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (isFocused) NsAccent else NsTextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun ActionIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDesc: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isAccent: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val bg = when {
        isAccent -> if (isFocused) NsAccent.copy(alpha = 0.9f) else NsAccent
        isFocused -> NsSurface2
        else -> NsSurface1
    }

    val iconTint = when {
        isAccent -> NsTextPrimary
        isFocused -> NsAccent
        else -> NsTextSecondary
    }

    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isFocused) 1.06f else 1.0f,
        animationSpec = androidx.compose.animation.core.tween(120, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "action_icon_scale"
    )

    Box(
        modifier = modifier
            .scale(scale)
            .height(38.dp)
            .shadow(
                elevation = if (isFocused) 8.dp else 0.dp,
                shape = RoundedCornerShape(8.dp),
                spotColor = NsFocusShadow
            )
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(
                width = if (isFocused) 2.dp else 1.dp,
                color = if (isFocused) NsAccent else NsSeparator,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDesc,
            tint = iconTint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun RecentSearchChip(
    query: String,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (isFocused) NsSurface2 else NsSurface1)
            .border(
                width = if (isFocused) 2.dp else 1.dp,
                color = if (isFocused) NsAccent else NsSeparator,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = query,
            color = if (isFocused) NsTextPrimary else NsTextSecondary,
            fontSize = 16.sp
        )
    }
}

@Composable
private fun VoiceSearchButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(56.dp)
            .clip(RoundedCornerShape(NsShape.smallControlRadius))
            .background(if (isFocused) NsSurface2 else NsSurface1)
            .border(
                width = if (isFocused) 2.dp else 1.dp,
                color = if (isFocused) NsAccent else NsSeparator,
                shape = RoundedCornerShape(NsShape.smallControlRadius)
            )
            .focusable(interactionSource = interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        Icon(
            imageVector = Icons.Default.Mic,
            contentDescription = "Voice search",
            tint = if (isFocused) NsAccent else NsTextPrimary,
            modifier = Modifier.size(24.dp)
        )
    }
}