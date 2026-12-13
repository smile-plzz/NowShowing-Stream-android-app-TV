package com.nowshowing.tv.ui.navigation

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import com.nowshowing.tv.ui.common.NsPosterCard
import com.nowshowing.tv.ui.common.TvTopBar
import com.nowshowing.tv.ui.theme.NowShowingTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** NAV-1 / NAV-2 from docs/qa/TESTING_AND_ACCEPTANCE.md on a screen-shaped layout: top bar over a shelf. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, qualifiers = "w960dp-h540dp")
class FocusWalkTest {
    @get:Rule val compose = createComposeRule()

    private val titles = (1..6).map { "Title $it" }

    private fun setScreen() = compose.setContent {
        NowShowingTheme {
            Column {
                TvTopBar(currentRoute = "movies", onNavigate = {})
                LazyRow {
                    items(titles, key = { it }) { t ->
                        NsPosterCard(title = t, posterUrl = "", focusKey = "shelf:$t", onClick = {})
                    }
                }
            }
        }
    }

    private fun press(key: Key) = compose.onRoot().performKeyInput { pressKey(key) }
    private fun focusedCount() = compose.onAllNodes(isFocused()).fetchSemanticsNodes().size

    @Test fun focusNeverDisappearsDuringWalk() {
        setScreen()
        compose.onNodeWithContentDescription("Title 1").requestFocus()
        listOf(Key.DirectionRight, Key.DirectionRight, Key.DirectionLeft, Key.DirectionUp, Key.DirectionRight,
            Key.DirectionLeft, Key.DirectionDown, Key.DirectionRight).forEach {
            press(it)
            compose.waitForIdle()
            assertEquals("after $it", 1, focusedCount())
        }
    }

    @Test fun upFromContentLandsOnActiveTab() {
        setScreen()
        compose.onNodeWithContentDescription("Title 3").requestFocus()
        press(Key.DirectionUp)
        compose.waitForIdle()
        compose.onNode(isFocused()).assertIsSelected()
    }
}
