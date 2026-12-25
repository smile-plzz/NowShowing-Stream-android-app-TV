package com.nowshowing.tv.ui.navigation

import android.app.Application
import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Choosing a section in the rail always leads somewhere the viewer expects. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = Application::class)
class SectionNavigationTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var nav: NavHostController

    @Before fun host() {
        compose.setContent {
            nav = rememberNavController()
            NavHost(nav, startDestination = Screen.Home.route) {
                listOf(Screen.Home, Screen.Movies, Screen.Discover, Screen.Collection, Screen.Details)
                    .forEach { screen -> composable(screen.route) { Text(screen.route) } }
            }
        }
        compose.waitForIdle()
    }

    private fun open(screen: Screen) = go { nav.openSection(screen.route) }
    private fun openTitle() = go { nav.navigate(Screen.Details.createRoute("tt1")) }
    private fun go(action: () -> Unit) { compose.runOnIdle(action); compose.waitForIdle() }
    private fun assertAt(screen: Screen, section: RailSection) = compose.runOnIdle {
        assertEquals(screen.route, nav.currentDestination?.route)
        assertEquals(section, nav.currentSection())
    }

    @Test fun aTitleBelongsToTheSectionItWasOpenedFrom() {
        openTitle()
        assertAt(Screen.Details, RailSection.HOME)
        open(Screen.Movies)
        openTitle()
        assertAt(Screen.Details, RailSection.MOVIES)
    }

    @Test fun theCurrentSectionReturnsToItsFirstPage() {
        open(Screen.Movies)
        openTitle()
        open(Screen.Movies)
        assertAt(Screen.Movies, RailSection.MOVIES)
    }

    @Test fun homeAlwaysOpensHome() {
        openTitle()
        open(Screen.Home)
        assertAt(Screen.Home, RailSection.HOME)
        openTitle()
        open(Screen.Movies)
        open(Screen.Home)
        assertAt(Screen.Home, RailSection.HOME)
    }

    @Test fun otherSectionsKeepTheirPlace() {
        open(Screen.Discover)
        go { nav.navigate(Screen.Collection.createRoute("genre-Drama")) }
        open(Screen.Movies)
        open(Screen.Discover)
        assertAt(Screen.Collection, RailSection.DISCOVER)
    }
}
