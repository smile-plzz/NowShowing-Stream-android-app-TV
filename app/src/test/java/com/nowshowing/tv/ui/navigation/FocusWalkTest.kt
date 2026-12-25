package com.nowshowing.tv.ui.navigation

import android.app.Application
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import com.nowshowing.tv.ui.common.NsPosterCard
import com.nowshowing.tv.ui.theme.NowShowingTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** NAV-1 / NAV-2 from docs/qa/TESTING_AND_ACCEPTANCE.md on the real shell: navigation rail beside a shelf. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, qualifiers = "w960dp-h540dp")
class FocusWalkTest {
    @get:Rule val compose = createComposeRule()

    private val titles = (1..6).map { "Title $it" }

    private var opened: String? = null

    private fun setScreen() = compose.setContent {
        NowShowingTheme {
            AppShell(route = "movies", entryId = "1", onNavigate = { opened = it }) {
                LazyRow(Modifier.railInset()) {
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

    @Test fun rightReturnsToTheCardThatHadFocus() {
        setScreen()
        compose.onNodeWithContentDescription("Title 1").requestFocus()
        press(Key.DirectionRight)
        press(Key.DirectionLeft)
        press(Key.DirectionLeft)
        press(Key.DirectionDown)
        press(Key.DirectionRight)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Title 1").assertIsFocused()
    }

    @Test fun leftFromContentLandsOnTheCurrentSectionAndRightReturns() {
        setScreen()
        compose.onNodeWithContentDescription("Title 1").requestFocus()
        press(Key.DirectionLeft)
        compose.waitForIdle()
        compose.onNode(isFocused()).assertIsSelected().assertContentDescriptionEquals("Movies")
        press(Key.DirectionRight)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Title 1").assertIsFocused()
    }

    @Test fun everySectionIsReachableAndOpens() {
        setScreen()
        compose.onNodeWithContentDescription("Title 1").requestFocus()
        press(Key.DirectionLeft)
        repeat(RailSection.entries.size) { press(Key.DirectionDown) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Settings").assertIsFocused()
        press(Key.DirectionCenter)
        compose.runOnIdle { assertEquals("settings", opened) }
    }

    @Test fun contentTakesFocusWhenAScreenOpens() {
        setScreen()
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Title 1").assertIsFocused()
    }

    @Test fun nextScreenGetsFocusWhenThePreviousOneFadesOutLate() {
        val showNext = androidx.compose.runtime.mutableStateOf(false)
        val dropOld = androidx.compose.runtime.mutableStateOf(false)
        compose.setContent {
            NowShowingTheme {
                AppShell("discover", if (showNext.value) "2" else "1", {}) {
                    androidx.compose.foundation.layout.Row(Modifier.railInset()) {
                        if (!dropOld.value) NsPosterCard(title = "Old", posterUrl = "", focusKey = "old", onClick = {})
                        if (showNext.value) NsPosterCard(title = "New", posterUrl = "", focusKey = "new", onClick = {})
                    }
                }
            }
        }
        compose.onNodeWithContentDescription("Old").requestFocus()
        compose.runOnIdle { showNext.value = true }
        compose.mainClock.advanceTimeBy(250)
        compose.runOnIdle { dropOld.value = true }
        compose.mainClock.advanceTimeBy(500)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("New").assertIsFocused()
    }

    @Test fun aReturningScreenFocusesItsItemWithoutTouchingAnotherFirst() {
        val seen = mutableListOf<String>()
        val loaded = androidx.compose.runtime.mutableStateOf(false)
        compose.setContent {
            NowShowingTheme {
                AppShell("movies", "1", {}) {
                    com.nowshowing.tv.ui.common.ReturnFocusScope("wanted") {
                        androidx.compose.foundation.layout.Row(Modifier.railInset()) {
                            listOf("first", "wanted").filter { it == "first" || loaded.value }.forEach { key ->
                                NsPosterCard(title = key, posterUrl = "", focusKey = key, onClick = {},
                                    modifier = Modifier.onFocusChanged { if (it.hasFocus) seen += key })
                            }
                        }
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(400)
        compose.runOnIdle { loaded.value = true }
        compose.mainClock.advanceTimeBy(500)
        compose.waitForIdle()
        assertEquals(listOf("wanted"), seen.distinct())
    }

    @Test fun playersHaveNoRail() {
        assertFalse(showsRail(Screen.Player.route))
        assertFalse(showsRail(Screen.LibraryPlayer.route))
        assertTrue(showsRail(Screen.Details.route))
    }
}
