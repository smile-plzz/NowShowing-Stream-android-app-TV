package com.nowshowing.tv.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nowshowing.tv.R

/** Single source of truth for top-level destinations (labels from strings.xml). */
@Composable
fun rememberTopLevelDestinations(): List<NsNavDestination> {
    val home = stringResource(R.string.nav_home)
    val movies = stringResource(R.string.nav_movies)
    val series = stringResource(R.string.nav_series)
    val moods = stringResource(R.string.nav_moods)
    val search = stringResource(R.string.nav_search)
    val watchlist = stringResource(R.string.nav_watchlist)
    val settings = stringResource(R.string.nav_settings)
    return remember(home, movies, series, moods, search, watchlist, settings) {
        listOf(
            NsNavDestination("home", home), NsNavDestination("movies", movies),
            NsNavDestination("tv", series), NsNavDestination("mood", moods),
            NsNavDestination("search", search), NsNavDestination("watchlist", watchlist),
            NsNavDestination("settings", settings)
        )
    }
}

/** Legacy entry point; delegates to [NsNavBar]. Kept so screens keep one call site. */
@Composable
fun TvTopBar(currentRoute: String, onNavigate: (String) -> Unit, modifier: Modifier = Modifier) {
    NsNavBar(rememberTopLevelDestinations(), currentRoute, onNavigate, modifier)
}
