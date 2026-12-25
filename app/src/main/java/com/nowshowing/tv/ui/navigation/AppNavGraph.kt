package com.nowshowing.tv.ui.navigation

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navArgument
import com.nowshowing.tv.ui.browse.BrowseScreen
import com.nowshowing.tv.ui.browse.BrowseViewModel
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
import com.nowshowing.tv.ui.theme.NsMotion

/** The section the viewer is in, including on pages opened from it. At most one section sits above Home. */
internal fun NavController.currentSection(): RailSection =
    RailSection.entries.firstOrNull { it != RailSection.HOME && runCatching { getBackStackEntry(it.route) }.isSuccess }
        ?: RailSection.HOME

/**
 * Opens a section from the rail. The section the viewer is already in returns to its first page, and so does
 * Home from anywhere. Other sections come back as they were left. Back from any section returns to Home.
 */
internal fun NavController.openSection(route: String) {
    if (currentSection().route == route) {
        popBackStack(route, inclusive = false)
        return
    }
    navigate(route) {
        popUpTo(Screen.Home.route) { saveState = true }
        launchSingleTop = true
        restoreState = route != Screen.Home.route
    }
}

@Composable
fun AppNavGraph(navController: NavHostController) {
    val entry by navController.currentBackStackEntryAsState()
    val section = remember(entry) { if (entry == null) RailSection.HOME else navController.currentSection() }
    TitleActionsHost(onOpen = { navController.navigate(Screen.Details.createRoute(it.imdbId, it.type)) }) {
        AppShell(entry?.destination?.route, entry?.id, navController::openSection, section) { Screens(navController) }
    }
}

private typealias Page = @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit

/** A screen beside the rail. Sections crossfade in place. */
private fun NavGraphBuilder.section(route: String, content: Page) =
    composable(route) { Box(Modifier.railInset()) { content(it) } }

/** A page opened from another one: it comes forward, and Back sends it away again. */
private fun NavGraphBuilder.page(route: String, arguments: List<NamedNavArgument>, content: Page) = composable(
    route, arguments,
    enterTransition = { fadeIn(NsMotion.enter()) + scaleIn(NsMotion.enter(), NsMotion.FORWARD_SCALE) },
    popExitTransition = { fadeOut(NsMotion.leave()) + scaleOut(NsMotion.leave(), NsMotion.FORWARD_SCALE) }
) { Box(Modifier.railInset()) { content(it) } }

/** A player fills the screen and appears once the page behind it has faded to black. */
private fun NavGraphBuilder.player(route: String, arguments: List<NamedNavArgument>, content: Page) = composable(
    route, arguments,
    enterTransition = { fadeIn(NsMotion.enter(delayMs = NsMotion.QUICK_MS)) },
    popExitTransition = { fadeOut(NsMotion.leave()) },
    content = content
)

private fun NavBackStackEntry.isPlayer() = !showsRail(destination.route)

@Composable
private fun Screens(navController: NavHostController) {
    val playLibrary: (String, Int, Int, String) -> Unit = { imdbId, season, episode, type ->
        navController.navigate(Screen.LibraryPlayer.createRoute(imdbId, season, episode, type)) { launchSingleTop = true }
    }
    NavHost(
            navController = navController,
            startDestination = Screen.Home.route,
            enterTransition = { fadeIn(NsMotion.enter()) },
            exitTransition = { fadeOut(NsMotion.leave()) },
            popEnterTransition = { fadeIn(NsMotion.enter(delayMs = if (initialState.isPlayer()) NsMotion.QUICK_MS else 0)) },
            popExitTransition = { fadeOut(NsMotion.leave()) }
        ) {
            // Home Screen
            section(Screen.Home.route) {
                val homeVm: HomeViewModel = viewModel()
                ReturnFocusScope(initialKey = "home-action:Play") {
                HomeScreen(
                    viewModel = homeVm,
                    onNavigate = { route -> navController.openSection(route) },
                    onTitleClick = { imdbId, type ->
                        navController.navigate(Screen.Details.createRoute(imdbId, type))
                    },
                    onPlayClick = { imdbId, season, episode, type ->
                        navController.navigate(Screen.Player.createRoute(imdbId, season, episode, type))
                    },
                    onResume = playLibrary
                )
                }
            }
    
            // Movies Browse
            section(Screen.Movies.route) {
                val browseVm: BrowseViewModel = viewModel()
                ReturnFocusScope {
                BrowseScreen(
                    kind = "movies",
                    viewModel = browseVm,
                    onNavigate = { route -> navController.openSection(route) },
                    onTitleClick = { imdbId, type ->
                        navController.navigate(Screen.Details.createRoute(imdbId, type))
                    }
                )
                }
            }
    
            // TV Browse
            section(Screen.TV.route) {
                val browseVm: BrowseViewModel = viewModel()
                ReturnFocusScope {
                BrowseScreen(
                    kind = "tv",
                    viewModel = browseVm,
                    onNavigate = { route -> navController.openSection(route) },
                    onTitleClick = { imdbId, type ->
                        navController.navigate(Screen.Details.createRoute(imdbId, type))
                    }
                )
                }
            }
    
            // Discover: collections, genres and world cinema
            section(Screen.Discover.route) {
                val discoverVm: DiscoverViewModel = viewModel()
                ReturnFocusScope {
                    DiscoverScreen(discoverVm, onOpen = { navController.navigate(Screen.Collection.createRoute(it)) })
                }
            }

            page(Screen.Collection.route, arguments = listOf(navArgument("key") { type = NavType.StringType })) { backStackEntry ->
                val collectionVm: DiscoverViewModel = viewModel()
                ReturnFocusScope {
                    CollectionScreen(backStackEntry.arguments?.getString("key").orEmpty(), collectionVm, onTitleClick = { imdbId, type ->
                        navController.navigate(Screen.Details.createRoute(imdbId, type))
                    })
                }
            }

            // Mood Screen
            section(Screen.Mood.route) {
                val moodVm: MoodViewModel = viewModel()
                ReturnFocusScope {
                MoodScreen(
                    viewModel = moodVm,
                    onNavigate = { route -> navController.openSection(route) },
                    onTitleClick = { imdbId, type ->
                        navController.navigate(Screen.Details.createRoute(imdbId, type))
                    }
                )
                }
            }
    
            // Search Screen
            section(Screen.Search.route) {
                val searchVm: SearchViewModel = viewModel()
                ReturnFocusScope {
                SearchScreen(
                    viewModel = searchVm,
                    onNavigate = { route -> navController.openSection(route) },
                    onTitleClick = { imdbId, type ->
                        navController.navigate(Screen.Details.createRoute(imdbId, type))
                    }
                )
                }
            }
    
            // Watchlist Screen
            section(Screen.Watchlist.route) {
                val watchlistVm: WatchlistViewModel = viewModel()
                ReturnFocusScope {
                WatchlistScreen(
                    viewModel = watchlistVm,
                    onNavigate = { route -> navController.openSection(route) },
                    onTitleClick = { imdbId, type ->
                        navController.navigate(Screen.Details.createRoute(imdbId, type))
                    }
                )
                }
            }
    
            // Privacy & Content Blocking Settings Screen
            section(Screen.Settings.route) {
                val settingsVm: SettingsViewModel = viewModel()
                SettingsScreen(
                    viewModel = settingsVm,
                    onNavigate = { route -> navController.openSection(route) }
                )
            }
    
            // Title Details Screen
            page(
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
                        navController.navigate(Screen.Player.createRoute(id, season, ep, t))
                    },
                    onPlayLibrary = playLibrary,
                    onSelectRecommended = { recId, recType ->
                        navController.navigate(Screen.Details.createRoute(recId, recType))
                    }
                )
                }
            }
    
            player(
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
            player(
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
