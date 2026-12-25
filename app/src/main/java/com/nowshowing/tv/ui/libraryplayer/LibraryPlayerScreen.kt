package com.nowshowing.tv.ui.libraryplayer

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import com.nowshowing.tv.R
import com.nowshowing.tv.ui.common.KeepScreenOn
import com.nowshowing.tv.ui.common.NsActionButton
import com.nowshowing.tv.ui.common.PanelChoice
import com.nowshowing.tv.ui.common.SidePanel
import com.nowshowing.tv.ui.theme.NsAccent
import com.nowshowing.tv.ui.theme.NsSurface2
import com.nowshowing.tv.ui.theme.NsTextPrimary
import com.nowshowing.tv.ui.theme.NsTextSecondary
import com.nowshowing.tv.ui.theme.NsTypography
import kotlinx.coroutines.delay

private enum class PlayerPanel { SOURCES, AUDIO, SUBTITLES }

/**
 * Remote control: OK pauses, Left and Right seek and speed up while held, Up or Down opens the controls,
 * Back closes the controls first and then leaves.
 */
@OptIn(UnstableApi::class)
@Composable
fun LibraryPlayerScreen(
    imdbId: String, season: Int, episode: Int, type: String,
    viewModel: LibraryPlayerViewModel, onBack: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var controls by remember { mutableStateOf(false) }
    var activity by remember { mutableIntStateOf(0) }
    var overlay by remember { mutableStateOf(true) }
    var panel by remember { mutableStateOf<PlayerPanel?>(null) }
    val surface = remember { FocusRequester() }
    val firstControl = remember { FocusRequester() }
    val dialogAction = remember { FocusRequester() }
    val blocking = state.phase in setOf(PlayerPhase.FAILED, PlayerPhase.UP_NEXT, PlayerPhase.FINISHED)

    KeepScreenOn()
    LaunchedEffect(Unit) { viewModel.open(imdbId, season, episode, type) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) viewModel.leaveForeground() }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(controls, blocking) {
        withFrameNanos { }
        runCatching { (if (blocking) dialogAction else if (controls) firstControl else surface).requestFocus() }
    }
    // The overlay hides after a quiet spell while playing, and stays while paused or waiting.
    LaunchedEffect(activity, state.phase, panel) {
        overlay = true
        if (state.phase == PlayerPhase.PLAYING && panel == null) { delay(5_000); overlay = false; controls = false }
    }
    BackHandler { if (controls && !blocking) controls = false else onBack() }
    panel?.let { PanelFor(it, state, viewModel) { panel = null } }

    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .onPreviewKeyEvent { activity++; false }
            .onKeyEvent {
                it.nativeKeyEvent.action == KeyEvent.ACTION_DOWN && mediaKey(it.nativeKeyEvent.keyCode, viewModel, state.isSeries)
            }
    ) {
        AndroidView(
            factory = { PlayerView(it).apply { useController = false; isFocusable = false; player = viewModel.player } },
            onRelease = { it.player = null },
            modifier = Modifier.fillMaxSize()
        )
        Box(
            Modifier.fillMaxSize().focusRequester(surface).onKeyEvent { event ->
                val key = event.nativeKeyEvent
                if (key.action != KeyEvent.ACTION_DOWN || blocking) return@onKeyEvent false
                when (key.keyCode) {
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> { if (key.repeatCount == 0) viewModel.togglePause(); true }
                    KeyEvent.KEYCODE_DPAD_LEFT -> { viewModel.seekBy(-seekStep(key.repeatCount)); true }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> { viewModel.seekBy(seekStep(key.repeatCount)); true }
                    KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_MENU -> { controls = true; true }
                    else -> false
                }
            }.focusable()
        )
        if (state.phase in setOf(PlayerPhase.FINDING, PlayerPhase.LOADING, PlayerPhase.BUFFERING, PlayerPhase.RECOVERING,
                PlayerPhase.SWITCHING, PlayerPhase.OFFLINE)) Waiting(state, Modifier.align(Alignment.Center))
        AnimatedVisibility(overlay && !blocking, Modifier.align(Alignment.BottomCenter), enter = fadeIn(), exit = fadeOut()) {
            Overlay(state, controls, firstControl, viewModel) { panel = it }
        }
        if (blocking) Blocking(state, dialogAction, viewModel, onBack)
    }
}

/** Ten seconds per press; holding the key moves in growing steps. */
internal fun seekStep(repeatCount: Int): Long = when {
    repeatCount < 5 -> 10_000L
    repeatCount < 20 -> 30_000L
    else -> 60_000L
}

/** Play, Pause, Rewind and Next work whatever has focus. Returns true when the key was one of them. */
private fun mediaKey(keyCode: Int, viewModel: LibraryPlayerViewModel, isSeries: Boolean): Boolean {
    when (keyCode) {
        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> viewModel.togglePause()
        KeyEvent.KEYCODE_MEDIA_PLAY -> viewModel.player.play()
        KeyEvent.KEYCODE_MEDIA_PAUSE -> viewModel.player.pause()
        KeyEvent.KEYCODE_MEDIA_REWIND -> viewModel.seekBy(-30_000)
        KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> viewModel.seekBy(30_000)
        KeyEvent.KEYCODE_MEDIA_NEXT -> if (isSeries) viewModel.playNext()
        else -> return false
    }
    return true
}

@Composable
private fun Waiting(state: LibraryPlayerState, modifier: Modifier) {
    val source = state.current?.providerName.orEmpty()
    val text = when (state.phase) {
        PlayerPhase.FINDING -> stringResource(R.string.library_finding)
        PlayerPhase.LOADING -> stringResource(R.string.library_opening, source)
        PlayerPhase.RECOVERING -> stringResource(R.string.library_recovering, source)
        PlayerPhase.SWITCHING -> stringResource(R.string.library_switching, state.current?.label.orEmpty())
        PlayerPhase.OFFLINE -> stringResource(R.string.library_offline)
        else -> ""
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        CircularProgressIndicator(color = NsAccent)
        if (text.isNotEmpty()) Text(text, style = NsTypography.Caption, color = NsTextPrimary)
    }
}

@Composable
private fun Overlay(
    state: LibraryPlayerState, controls: Boolean, firstControl: FocusRequester,
    viewModel: LibraryPlayerViewModel, onPanel: (PlayerPanel) -> Unit
) {
    Column(
        Modifier.fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.9f))))
            .padding(start = 56.dp, end = 56.dp, top = 64.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(state.title, style = NsTypography.Headline, color = NsTextPrimary, maxLines = 1)
                if (state.isSeries) Text(stringResource(R.string.library_episode, state.season, state.episode),
                    style = NsTypography.Micro, color = NsTextSecondary)
            }
            Text(state.current?.label.orEmpty(), style = NsTypography.Micro, color = NsTextSecondary)
        }
        LinearProgressIndicator(
            progress = { if (state.durationMs > 0) (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f) else 0f },
            modifier = Modifier.fillMaxWidth().height(6.dp), color = NsAccent, trackColor = NsSurface2, drawStopIndicator = {}
        )
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Text(clock(state.positionMs), style = NsTypography.Micro, color = NsTextSecondary)
            Text(clock(state.durationMs), style = NsTypography.Micro, color = NsTextSecondary)
        }
        if (controls) Row(Modifier.focusGroup(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val paused = state.phase == PlayerPhase.PAUSED
            NsActionButton(stringResource(if (paused) R.string.play else R.string.library_pause),
                if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, modifier = Modifier.focusRequester(firstControl),
                onClick = viewModel::togglePause)
            if (state.isSeries) NsActionButton(stringResource(R.string.library_next), Icons.Rounded.SkipNext, onClick = viewModel::playNext)
            if (state.audio.size > 1) NsActionButton(stringResource(R.string.library_audio), Icons.Rounded.Audiotrack) { onPanel(PlayerPanel.AUDIO) }
            if (state.subtitles.isNotEmpty()) NsActionButton(stringResource(R.string.library_subtitles), Icons.Rounded.Subtitles) { onPanel(PlayerPanel.SUBTITLES) }
            if (state.candidates.size > 1) NsActionButton(stringResource(R.string.library_source), Icons.Rounded.Dns) { onPanel(PlayerPanel.SOURCES) }
        }
    }
}

@Composable
private fun PanelFor(panel: PlayerPanel, state: LibraryPlayerState, viewModel: LibraryPlayerViewModel, onDismiss: () -> Unit) {
    when (panel) {
        PlayerPanel.SOURCES -> SidePanel(stringResource(R.string.library_source), onDismiss, state.candidates.map {
            PanelChoice(it.label, selected = it == state.current) { viewModel.choose(it) }
        })
        PlayerPanel.AUDIO -> SidePanel(stringResource(R.string.library_audio), onDismiss, state.audio.map {
            PanelChoice(it.label, selected = it.selected) { viewModel.selectAudio(it) }
        })
        PlayerPanel.SUBTITLES -> SidePanel(stringResource(R.string.library_subtitles), onDismiss,
            listOf(PanelChoice(stringResource(R.string.library_subtitles_off), selected = state.subtitles.none { it.selected }) {
                viewModel.selectSubtitles(null)
            }) + state.subtitles.map { PanelChoice(it.label, selected = it.selected) { viewModel.selectSubtitles(it) } })
    }
}

@Composable
private fun Blocking(state: LibraryPlayerState, action: FocusRequester, viewModel: LibraryPlayerViewModel, onBack: () -> Unit) {
    val upNext = state.phase == PlayerPhase.UP_NEXT
    val failed = state.phase == PlayerPhase.FAILED
    Column(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.8f)).padding(56.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
    ) {
        val title = when {
            upNext -> stringResource(R.string.library_up_next, state.next?.season ?: 1, state.next?.episode ?: 1)
            failed -> stringResource(R.string.library_failed_title)
            else -> stringResource(R.string.library_finished)
        }
        Text(title, style = NsTypography.Title, color = NsTextPrimary, textAlign = TextAlign.Center)
        val body = when {
            upNext -> state.countdown?.let { stringResource(R.string.library_countdown, it) }
            failed -> state.message?.let { stringResource(it, state.messageDetail) }
            else -> null
        }
        body?.let { Text(it, Modifier.widthIn(max = 560.dp), style = NsTypography.Body, color = NsTextSecondary, textAlign = TextAlign.Center) }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val first = Modifier.focusRequester(action)
            when {
                upNext -> {
                    NsActionButton(stringResource(R.string.library_play_now), Icons.Rounded.PlayArrow, true, first, onClick = viewModel::playNext)
                    if (state.countdown != null) NsActionButton(stringResource(R.string.library_wait), null, onClick = viewModel::cancelCountdown)
                    NsActionButton(stringResource(R.string.library_back), null, onClick = onBack)
                }
                failed -> {
                    NsActionButton(stringResource(R.string.library_retry), null, true, first, onClick = viewModel::retry)
                    NsActionButton(stringResource(R.string.library_back), null, onClick = onBack)
                }
                else -> NsActionButton(stringResource(R.string.library_back), null, true, first, onClick = onBack)
            }
        }
    }
}

internal fun clock(ms: Long): String {
    val seconds = ms.coerceAtLeast(0) / 1000
    val (h, m, s) = Triple(seconds / 3600, seconds / 60 % 60, seconds % 60)
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
