package com.nowshowing.tv.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navArgument
import com.nowshowing.tv.ui.browse.BrowseScreen
import com.nowshowing.tv.ui.browse.BrowseViewModel
import com.nowshowing.tv.BuildConfig
import com.nowshowing.tv.ui.common.ReturnFocusScope
import com.nowshowing.tv.ui.common.TitleActionsHost
import com.nowshowing.tv.ui.discover.CollectionScreen
import com.nowshowing.tv.ui.discover.DiscoverScreen
import com.nowshowing.tv.ui.discover.DiscoverViewModel
import com.nowshowing.tv.ui.libraryplayer.LibraryPlayerScreen
import com.nowshowing.tv.ui.libraryplayer.LibraryPlayerViewModel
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
    val entry by navController.currentBackStackEntryAsState()
    TitleActionsHost(onOpen = { navController.navigate(Screen.Details.createRoute(it.imdbId, it.type)) }) {
        AppShell(entry?.destination?.route, entry?.id, navController::navigateTopLevel) { Screens(navController) }
    }
}

@Composable
private fun Screens(navController: NavHostController) {
    val playLibrary: (String, Int, Int, String) -> Unit = { imdbId, season, episode, type ->
        navController.navigate(Screen.LibraryPlayer.createRoute(imdbId, season, episode, type)) { launchSingleTop = true }
    }
    NavHost(
            navController = navController,
            startDestination = Screen.Home.route,
            enterTransition = { fadeIn(tween(160)) },
            exitTransition = { fadeOut(tween(120)) }
        ) {
            // Home Screen
            composable(Screen.Home.route) {
                val homeVm: HomeViewModel = viewModel()
                ReturnFocusScope(initialKey = "home-action:Play") {
                HomeScreen(
                    viewModel = homeVm,
                    onNavigate = { route -> navController.navigateTopLevel(route) },
                    onTitleClick = { imdbId, type ->
                        navController.navigate(Screen.Details.createRoute(imdbId, type))
                    },
                    onPlayClick = { imdbId, season, episode, type ->
                        if (BuildConfig.WEB_SOURCES) navController.navigate(Screen.Player.createRoute(imdbId, season, episode, type))
                        else navController.navigate(Screen.Details.createRoute(imdbId, type))
                    },
                    onResume = playLibrary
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
    
            // Discover: collections, genres and world cinema
            composable(Screen.Discover.route) {
                val discoverVm: DiscoverViewModel = viewModel()
                ReturnFocusScope {
                    DiscoverScreen(discoverVm, onOpen = { navController.navigate(Screen.Collection.createRoute(it)) })
                }
            }

            composable(Screen.Collection.route, arguments = listOf(navArgument("key") { type = NavType.StringType })) { backStackEntry ->
                val collectionVm: DiscoverViewModel = viewModel()
                ReturnFocusScope {
                    CollectionScreen(backStackEntry.arguments?.getString("key").orEmpty(), collectionVm, onTitleClick = { imdbId, type ->
                        navController.navigate(Screen.Details.createRoute(imdbId, type))
                    })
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
                    onPlay = { id, season, ep, t ->
                        if (BuildConfig.WEB_SOURCES) navController.navigate(Screen.Player.createRoute(id, season, ep, t))
                        else playLibrary(id, season, ep, t)
                    },
                    onPlayLibrary = playLibrary,
                    onSelectRecommended = { recId, recType ->
                        navController.navigate(Screen.Details.createRoute(recId, recType))
                    }
                )
                }
            }
    
            composable(
                route = Screen.LibraryPlayer.route,
                arguments = listOf(
                    navArgument("imdbId") { type = NavType.StringType },
                    navArgument("season") { type = NavType.IntType },
                    navArgument("episode") { type = NavType.IntType },
                    navArgument("type") { type = NavType.StringType }
                )
            ) { backStackEntry ->
                val args = requireNotNull(backStackEntry.arguments)
                val libraryVm: LibraryPlayerViewModel = viewModel()
                LibraryPlayerScreen(
                    imdbId = args.getString("imdbId").orEmpty(), season = args.getInt("season"), episode = args.getInt("episode"),
                    type = args.getString("type") ?: "movie", viewModel = libraryVm, onBack = { navController.popBackStack() }
                )
            }

            // Player Screen
            if (BuildConfig.WEB_SOURCES) composable(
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
