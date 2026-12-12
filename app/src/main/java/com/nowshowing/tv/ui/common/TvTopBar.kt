package com.nowshowing.tv.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Single source of truth for top-level destinations. */
val NsTopLevelDestinations = listOf(
    NsNavDestination("home", "Home"),
    NsNavDestination("movies", "Movies"),
    NsNavDestination("tv", "Series"),
    NsNavDestination("mood", "Moods"),
    NsNavDestination("search", "Search"),
    NsNavDestination("watchlist", "Watchlist"),
    NsNavDestination("settings", "Settings")
)

/** Legacy entry point; delegates to [NsNavBar]. Kept so screens keep one call site. */
@Composable
fun TvTopBar(currentRoute: String, onNavigate: (String) -> Unit, modifier: Modifier = Modifier) {
    NsNavBar(NsTopLevelDestinations, currentRoute, onNavigate, modifier)
}
