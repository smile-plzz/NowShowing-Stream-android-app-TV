package com.nowshowing.tv.ui.common

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type

/** Remote intents so screens declare behavior instead of matching key codes. */
enum class TvKey { Menu, LongSelect, Search }

private const val LONG_PRESS_REPEATS = 1

/**
 * Declarative remote key handling. Return true from [onKey] to consume.
 * Long-press Select (BUTTON_A also) fires [TvKey.LongSelect] once per press.
 * Never consumes plain Select, so clicks keep working.
 */
fun Modifier.tvKeys(onKey: (TvKey) -> Boolean): Modifier = onPreviewKeyEvent { e ->
    val code = e.key.nativeKeyCode
    val native = e.nativeKeyEvent
    when (code) {
        AndroidKeyEvent.KEYCODE_MENU ->
            e.type == KeyEventType.KeyUp && onKey(TvKey.Menu)
        AndroidKeyEvent.KEYCODE_SEARCH ->
            e.type == KeyEventType.KeyUp && onKey(TvKey.Search)
        AndroidKeyEvent.KEYCODE_DPAD_CENTER, AndroidKeyEvent.KEYCODE_ENTER, AndroidKeyEvent.KEYCODE_BUTTON_A ->
            e.type == KeyEventType.KeyDown && native.repeatCount == LONG_PRESS_REPEATS && onKey(TvKey.LongSelect)
        else -> false
    }
}
