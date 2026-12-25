package com.nowshowing.tv.ui.common

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type

/** Remote intents so screens declare behavior instead of matching key codes. */
enum class TvKey { Menu, LongSelect, Search }

private const val LONG_PRESS_REPEATS = 1

/**
 * Declarative remote key handling. Return true from [onKey] to consume.
 * Long-press Select (BUTTON_A also) fires [TvKey.LongSelect] once per press, and the matching
 * key-up is consumed so the press never also activates a click.
 * Plain Select is otherwise never consumed, so clicks keep working.
 */
fun Modifier.tvKeys(onKey: (TvKey) -> Boolean): Modifier = composed {
    var longFired by remember { mutableStateOf(false) }
    val handler = rememberUpdatedState(onKey)
    Modifier.onPreviewKeyEvent { e ->
        val code = e.key.nativeKeyCode
        val isSelect = code == AndroidKeyEvent.KEYCODE_DPAD_CENTER ||
            code == AndroidKeyEvent.KEYCODE_ENTER || code == AndroidKeyEvent.KEYCODE_BUTTON_A
        when {
            code == AndroidKeyEvent.KEYCODE_MENU ->
                e.type == KeyEventType.KeyUp && handler.value(TvKey.Menu)
            code == AndroidKeyEvent.KEYCODE_SEARCH ->
                e.type == KeyEventType.KeyUp && handler.value(TvKey.Search)
            isSelect && e.type == KeyEventType.KeyDown -> {
                if (!longFired && e.nativeKeyEvent.repeatCount == LONG_PRESS_REPEATS && handler.value(TvKey.LongSelect)) {
                    longFired = true
                }
                longFired // swallow repeats after a long press fired
            }
            isSelect && e.type == KeyEventType.KeyUp && longFired -> { longFired = false; true }
            else -> false
        }
    }
}
