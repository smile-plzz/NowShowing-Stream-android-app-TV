package com.nowshowing.tv.ui.common

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.nowshowing.tv.ui.navigation.LocalShellFocus

internal class ReturnFocusState(val selected: MutableState<String>) {
    var pending: String? = selected.value.takeIf { it.isNotEmpty() }

    /** The pending item is on screen and about to take focus. */
    var claiming = false
}
internal val LocalReturnFocus = staticCompositionLocalOf<ReturnFocusState?> { null }

/** Saved per Navigation entry; each return restores only one selected card. */
@Composable
fun ReturnFocusScope(initialKey: String = "", content: @Composable () -> Unit) {
    val selected = rememberSaveable { mutableStateOf(initialKey) }
    val state = remember { ReturnFocusState(selected) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, state) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) state.pending = selected.value.takeIf { it.isNotEmpty() }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val shell = LocalShellFocus.current
    DisposableEffect(shell, state) {
        shell?.restoring = state
        onDispose { if (shell?.restoring === state) shell.restoring = null }
    }
    CompositionLocalProvider(LocalReturnFocus provides state, content = content)
}

@Composable
internal fun rememberReturnFocusRequester(key: String): Pair<FocusRequester, () -> Unit> {
    val state = LocalReturnFocus.current
    val requester = remember { FocusRequester() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val shell = LocalShellFocus.current
    LaunchedEffect(key, state) {
        if (state != null) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                // The viewer moved on while this was loading; do not pull them back.
                if (shell?.viewerMoved == true) state.pending = null
                if (state.pending == key) {
                    state.claiming = true
                    try {
                        withFrameNanos { }
                        if (runCatching { requester.requestFocus(); true }.getOrDefault(false)) state.pending = null
                    } finally { state.claiming = false }
                }
            }
        }
    }
    return requester to { state?.selected?.value = key }
}

/** Attaches the requester, and lets the navigation rail hand focus back to this element. */
@Composable
internal fun Modifier.returnFocus(requester: FocusRequester): Modifier {
    val shell = LocalShellFocus.current
    return focusRequester(requester).onPreviewKeyEvent { shell?.lastFocused = requester; false }
}
