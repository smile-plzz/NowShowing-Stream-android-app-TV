package com.nowshowing.tv.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nowshowing.tv.ui.common.KeepScreenOn
import com.nowshowing.tv.ui.theme.NsAccent

/** Plays a title in a provider's web player. The viewer's own servers play in LibraryPlayerScreen. */
@Composable
fun PlayerScreen(
    imdbId: String,
    season: Int,
    episode: Int,
    type: String,
    viewModel: PlayerViewModel,
    onBack: () -> Unit
) {
    KeepScreenOn()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    BackHandler(onBack = onBack)
    LaunchedEffect(imdbId, season, episode, type) { viewModel.initialize(imdbId, season, episode, type) }

    if (state.isLoading) Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = NsAccent)
    } else WebEmbedScreen(state, viewModel, onBack)
}
