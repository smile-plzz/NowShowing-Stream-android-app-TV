package com.nowshowing.tv.ui.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.nowshowing.tv.ui.browse.BrowseScreen
import com.nowshowing.tv.ui.browse.BrowseViewModel
import com.nowshowing.tv.ui.common.ReturnFocusScope
import com.nowshowing.tv.ui.details.DetailsScreen
import com.nowshowing.tv.ui.details.DetailsViewModel
import com.nowshowing.tv.ui.home.HomeScreen
import com.nowshowing.tv.ui.home.HomeViewModel
import com.nowshowing.tv.ui.library.WatchlistScreen
import com.nowshowing.tv.ui.library.WatchlistViewModel
import com.nowshowing.tv.ui.mood.MoodScreen
import com.nowshowing.tv.ui.mood.MoodViewModel
import com.nowshowing.tv.ui.player.PlayerScreen
import com.nowshowing.tv.ui.player.PlayerViewModel
import com.nowshowing.tv.ui.search.SearchScreen
import com.nowshowing.tv.ui.search.SearchViewModel
import com.nowshowing.tv.ui.settings.SettingsScreen
import com.nowshowing.tv.ui.settings.SettingsViewModel

/**
 * Top-level tab switch. Saves and restores each tab's back-stack entry (scroll, focus, ViewModel)
 * so switching tabs never discards state. Back from any tab returns to Home.
 */
fun NavController.navigateTopLevel(route: String) {
    navigate(route) {
        popUpTo(Screen.Home.route) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
fun AppNavGraph(navController: NavHostController) {
    NavHost(
            navController = navController,
            startDestination = Screen.Home.route
        ) {
            // Home Screen
            composable(Screen.Home.route) {
                val homeVm: HomeViewModel = viewModel()
                ReturnFocusScope {
                HomeScreen(
                    viewModel = homeVm,
                    onNavigate = { route -> navController.navigateTopLevel(route) },
                    onTitleClick = { imdbId, type ->
                        navController.navigate(Screen.Details.createRoute(imdbId, type))
                    },
                    onPlayClick = { imdbId, season, episode, type ->
                        navController.navigate(Screen.Player.createRoute(imdbId, season, episode, type))
                    }
                )
                }
            }
    
            // Movies Browse
            composable(Screen.Movies.route) {
                val browseVm: BrowseViewModel = viewModel()
                ReturnFocusScope {
                BrowseScreen(
                    kind = "movies",
                    viewModel = browseVm,
                    onNavigate = { route -> navController.navigateTopLevel(route) },
                    onTitleClick = { imdbId, type ->
                        navController.navigate(Screen.Details.createRoute(imdbId, type))
                    }
                )
                }
            }
    
            // TV Browse
            composable(Screen.TV.route) {
                val browseVm: BrowseViewModel = viewModel()
                ReturnFocusScope {
                BrowseScreen(
                    kind = "tv",
                    viewModel = browseVm,
                    onNavigate = { route -> navController.navigateTopLevel(route) },
                    onTitleClick = { imdbId, type ->
                        navController.navigate(Screen.Details.createRoute(imdbId, type))
                    }
                )
                }
            }
    
            // Mood Screen
            composable(Screen.Mood.route) {
                val moodVm: MoodViewModel = viewModel()
                ReturnFocusScope {
                MoodScreen(
                    viewModel = moodVm,
                    onNavigate = { route -> navController.navigateTopLevel(route) },
                    onTitleClick = { imdbId, type ->
                        navController.navigate(Screen.Details.createRoute(imdbId, type))
                    }
                )
                }
            }
    
            // Search Screen
            composable(Screen.Search.route) {
                val searchVm: SearchViewModel = viewModel()
                ReturnFocusScope {
                SearchScreen(
                    viewModel = searchVm,
                    onNavigate = { route -> navController.navigateTopLevel(route) },
                    onTitleClick = { imdbId, type ->
                        navController.navigate(Screen.Details.createRoute(imdbId, type))
                    }
                )
                }
            }
    
            // Watchlist Screen
            composable(Screen.Watchlist.route) {
                val watchlistVm: WatchlistViewModel = viewModel()
                ReturnFocusScope {
                WatchlistScreen(
                    viewModel = watchlistVm,
                    onNavigate = { route -> navController.navigateTopLevel(route) },
                    onTitleClick = { imdbId, type ->
                        navController.navigate(Screen.Details.createRoute(imdbId, type))
                    }
                )
                }
            }
    
            // Privacy & Content Blocking Settings Screen
            composable(Screen.Settings.route) {
                val settingsVm: SettingsViewModel = viewModel()
                SettingsScreen(
                    viewModel = settingsVm,
                    onNavigate = { route -> navController.navigateTopLevel(route) }
                )
            }
    
            // Title Details Screen
            composable(
                route = Screen.Details.route,
                arguments = listOf(
                    navArgument("imdbId") { type = NavType.StringType },
                    navArgument("type") { type = NavType.StringType; defaultValue = "movie" }
                )
            ) { backStackEntry ->
                val imdbId = backStackEntry.arguments?.getString("imdbId") ?: ""
                val type = backStackEntry.arguments?.getString("type") ?: "movie"
                val detailsVm: DetailsViewModel = viewModel()
    
                ReturnFocusScope(initialKey = "details-action:play") {
                DetailsScreen(
                    imdbId = imdbId,
                    type = type,
                    viewModel = detailsVm,
                    onNavigate = { route -> navController.navigateTopLevel(route) },
                    onPlay = { id, season, ep, t ->
                        navController.navigate(Screen.Player.createRoute(id, season, ep, t))
                    },
                    onSelectRecommended = { recId, recType ->
                        navController.navigate(Screen.Details.createRoute(recId, recType))
                    }
                )
                }
            }
    
            // Player Screen
            composable(
                route = Screen.Player.route,
                arguments = listOf(
                    navArgument("imdbId") { type = NavType.StringType },
                    navArgument("season") { type = NavType.IntType; defaultValue = 1 },
                    navArgument("episode") { type = NavType.IntType; defaultValue = 1 },
                    navArgument("type") { type = NavType.StringType; defaultValue = "movie" }
                )
            ) { backStackEntry ->
                val imdbId = backStackEntry.arguments?.getString("imdbId") ?: ""
                val season = backStackEntry.arguments?.getInt("season") ?: 1
                val episode = backStackEntry.arguments?.getInt("episode") ?: 1
                val type = backStackEntry.arguments?.getString("type") ?: "movie"
                val playerVm: PlayerViewModel = viewModel()
    
                PlayerScreen(
                    imdbId = imdbId,
                    season = season,
                    episode = episode,
                    type = type,
                    viewModel = playerVm,
                    onBack = {
                        val previous = navController.previousBackStackEntry
                        val hasTitleBehind = previous?.destination?.route == Screen.Details.route &&
                            previous?.arguments?.getString("imdbId") == imdbId
                        navController.popBackStack()
                        if (type != "diagnostic" && !hasTitleBehind) {
                            navController.navigate(Screen.Details.createRoute(imdbId, type)) { launchSingleTop = true }
                        }
                    }
                )
            }
        }
}
