package com.nowshowing.tv.ui.common

import android.view.KeyEvent
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.input.key.KeyEvent as ComposeKeyEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.input.key.Key
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class FocusKeyAndKeysTest {
    @get:Rule val compose = createComposeRule()

    @Test fun focusKeyRoundTrips() {
        val k = FocusKey.of("watchlist", "tt0137523")
        assertEquals("watchlist:tt0137523", k)
        assertEquals("watchlist", FocusKey.shelfOf(k))
        assertEquals("tt0137523", FocusKey.idOf(k))
    }

    @Test fun menuKeyUpFiresMenuIntent() {
        val seen = mutableListOf<TvKey>()
        compose.setContent {
            Box(Modifier.size(40.dp).testTag("box").tvKeys { seen += it; true }.focusable())
        }
        compose.onNodeWithTag("box").requestFocus()
        compose.onNodeWithTag("box").assertIsFocused()
        compose.onNodeWithTag("box").performKeyInput { keyDown(Key.Menu); keyUp(Key.Menu) }
        assertEquals(listOf(TvKey.Menu), seen)
    }

    @Test fun plainSelectIsNotConsumed() {
        val seen = mutableListOf<TvKey>()
        compose.setContent {
            Box(Modifier.size(40.dp).testTag("box").tvKeys { seen += it; true }.focusable())
        }
        compose.onNodeWithTag("box").requestFocus()
        compose.onNodeWithTag("box").performKeyInput { pressKey(Key.DirectionCenter) }
        assertEquals(emptyList<TvKey>(), seen)
    }

    @Test fun quickSelectPressFiresNoContextIntent() {
        val seen = mutableListOf<TvKey>()
        var clicks = 0
        compose.setContent {
            Box(Modifier.size(40.dp).testTag("box")
                .tvKeys { seen += it; true }
                .focusable())
        }
        compose.onNodeWithTag("box").requestFocus()
        compose.onNodeWithTag("box").performKeyInput {
            keyDown(Key.DirectionCenter)
            keyUp(Key.DirectionCenter)
        }
        assertEquals(emptyList<TvKey>(), seen)
    }
}
