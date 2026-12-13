package com.nowshowing.tv.ui

import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.navigation.compose.currentBackStackEntryAsState
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.nowshowing.tv.ui.browse.BrowseScreen
import com.nowshowing.tv.ui.browse.BrowseViewModel
import com.nowshowing.tv.ui.details.DetailsScreen
import com.nowshowing.tv.ui.details.DetailsViewModel
import com.nowshowing.tv.ui.home.HomeScreen
import com.nowshowing.tv.ui.home.HomeViewModel
import com.nowshowing.tv.ui.library.WatchlistScreen
import com.nowshowing.tv.ui.library.WatchlistViewModel
import com.nowshowing.tv.ui.mood.MoodScreen
import com.nowshowing.tv.ui.mood.MoodViewModel
import com.nowshowing.tv.ui.navigation.AppNavGraph
import com.nowshowing.tv.ui.player.PlayerScreen
import com.nowshowing.tv.ui.player.PlayerViewModel
import com.nowshowing.tv.ui.search.SearchScreen
import com.nowshowing.tv.ui.search.SearchViewModel
import com.nowshowing.tv.ui.settings.SettingsScreen
import com.nowshowing.tv.ui.settings.SettingsViewModel
import com.nowshowing.tv.ui.theme.NowShowingTheme
import com.nowshowing.tv.ui.common.ReturnFocusScope

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Keep TV screen awake during viewing
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        setContent {
            NowShowingTheme {
                val navController = rememberNavController()

                val entry by navController.currentBackStackEntryAsState()
                androidx.compose.runtime.LaunchedEffect(entry?.destination?.route) {
                    com.nowshowing.tv.diagnostics.BrowsingRecorder.setScreen(entry?.destination?.route)
                }
                AppNavGraph(navController)
            }
        }
    }

    override fun onPause() {
        com.nowshowing.tv.diagnostics.BrowsingRecorder.stop("app backgrounded")
        super.onPause()
        // Release screen stay-awake flag when backgrounded/standby to conserve power and allow TV sleep
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onResume() {
        super.onResume()
        // Restore screen keep-on flag when in foreground
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent?): Boolean {
        return when (keyCode) {
            android.view.KeyEvent.KEYCODE_MEDIA_STOP -> {
                super.onKeyDown(keyCode, event)
            }
            else -> super.onKeyDown(keyCode, event)
        }
    }
}

