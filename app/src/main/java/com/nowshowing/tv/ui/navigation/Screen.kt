package com.nowshowing.tv.ui.navigation

sealed class Screen(val route: String) {
    object Home : Screen("home")
    object Movies : Screen("movies")
    object TV : Screen("tv")
    object Mood : Screen("mood")
    object Search : Screen("search")
    object Watchlist : Screen("watchlist")
    object Settings : Screen("settings")

    object Discover : Screen("discover")

    object Collection : Screen("collection/{key}") {
        fun createRoute(key: String) = "collection/${android.net.Uri.encode(key)}"
    }

    /** Titles from the viewer's own servers and the public domain. */
    object LibraryPlayer : Screen("library/{imdbId}/{season}/{episode}/{type}") {
        fun createRoute(imdbId: String, season: Int, episode: Int, type: String) = "library/$imdbId/$season/$episode/$type"
    }

    object Details : Screen("details/{imdbId}/{type}") {
        fun createRoute(imdbId: String, type: String = "movie") = "details/$imdbId/$type"
    }

    object Player : Screen("player/{imdbId}/{season}/{episode}/{type}") {
        fun createRoute(imdbId: String, season: Int = 1, episode: Int = 1, type: String = "movie") =
            "player/$imdbId/$season/$episode/$type"
    }
}
