package com.nowshowing.tv.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.nowshowing.tv.ui.navigation.AppNavGraph
import com.nowshowing.tv.ui.theme.NowShowingTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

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

