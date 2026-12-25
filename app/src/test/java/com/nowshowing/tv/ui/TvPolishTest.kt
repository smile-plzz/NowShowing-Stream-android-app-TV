package com.nowshowing.tv.ui

import com.nowshowing.tv.ui.common.NsActionButton
import android.app.Application
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.nowshowing.tv.data.repository.MetadataHealth
import com.nowshowing.tv.ui.settings.SettingsScreen
import com.nowshowing.tv.ui.settings.SettingsViewModel
import com.nowshowing.tv.ui.theme.NowShowingTheme
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class, qualifiers = "w960dp-h540dp")
class TvPolishTest {
    @get:Rule val compose = createComposeRule()
    private val store = ViewModelStore()
    @Before fun setup() { MetadataHealth.retry() }
    @After fun teardown() { store.clear(); MetadataHealth.retry() }

    @Test fun busyActionIsDisabled() {
        compose.setContent { NowShowingTheme { NsActionButton("Updating…", null, enabled = false) {} } }
        compose.onNodeWithText("Updating…").assertIsNotEnabled()
    }

    @OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
    @Test fun aButtonThatTurnsBusyWhenPressedKeepsFocusAndIgnoresFurtherPresses() {
        var presses = 0
        compose.setContent {
            val busy = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
            androidx.compose.foundation.layout.Row {
                NsActionButton("Check", null, enabled = !busy.value) { presses++; busy.value = true }
                NsActionButton("Other", null) {}
            }
        }
        val button = compose.onNodeWithText("Check")
        button.requestFocus()
        repeat(2) { button.performKeyInput { pressKey(androidx.compose.ui.input.key.Key.DirectionCenter) } }
        button.assertIsFocused().assertIsNotEnabled()
        assertEquals(1, presses)
    }

    @Test fun searchAcceptsSystemKeyboardInputAndDpadClear() {
        val factory = ViewModelProvider.AndroidViewModelFactory.getInstance(RuntimeEnvironment.getApplication())
        val vm = ViewModelProvider(store, factory)[com.nowshowing.tv.ui.search.SearchViewModel::class.java]
        compose.setContent { NowShowingTheme { com.nowshowing.tv.ui.search.SearchScreen(vm, {}, { _, _ -> }) } }
        compose.onNodeWithText("Movie or series title").performTextInput("Arrival")
        compose.runOnIdle { assertEquals("Arrival", vm.uiState.value.query) }
        compose.onNodeWithContentDescription("Clear").performScrollTo().performClick()
        compose.runOnIdle { assertEquals("", vm.uiState.value.query) }
        compose.onNodeWithTag("search-controls").assertExists()
    }

    private fun settings() {
        val factory = ViewModelProvider.AndroidViewModelFactory.getInstance(RuntimeEnvironment.getApplication())
        val vm = ViewModelProvider(store, factory)[SettingsViewModel::class.java]
        compose.setContent { NowShowingTheme { SettingsScreen(vm) {} } }
    }

    @Test fun settingsSeparatesEverydayControlsFromPrivacy() {
        settings()
        compose.onNodeWithText("Autoplay next episode").assertExists()
        compose.onNodeWithText("Privacy & Metadata").performClick()
        compose.onNodeWithText("Tracker blocking").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Autoplay next episode").assertDoesNotExist()
        compose.onNodeWithText("Privacy & Metadata").assertIsSelected()
    }

    @OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
    @Test fun goingUpFromAPageLandsOnItsOwnTab() {
        settings()
        compose.onNodeWithText("Library & Data").performClick()
        val export = compose.onNodeWithText("Export Backup")
        export.requestFocus()
        export.performKeyInput { pressKey(androidx.compose.ui.input.key.Key.DirectionUp) }
        compose.onNodeWithText("Library & Data").assertIsFocused()
    }
    @Test fun blankKeyCannotAccidentallyReplaceSavedCredential() {
        settings()
        compose.onNodeWithText("Privacy & Metadata").performClick()
        compose.onNodeWithTag("settings-column").performScrollToNode(hasText("Save personal keys"))
        compose.onNodeWithText("Save personal keys").assertIsNotEnabled()
        compose.onNodeWithText("Enter OMDb keys").performScrollTo().performTextInput("abcdef12")
        compose.onNodeWithText("Save personal keys").performScrollTo().assertIsEnabled()
    }
}

