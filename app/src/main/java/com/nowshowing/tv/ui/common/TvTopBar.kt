package com.nowshowing.tv.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nowshowing.tv.ui.theme.*

private data class TvDestination(val route: String, val label: String, val icon: ImageVector)
private val destinations = listOf(
    TvDestination("home", "Home", Icons.Default.Home),
    TvDestination("movies", "Movies", Icons.Default.Movie),
    TvDestination("tv", "Series", Icons.Default.Tv),
    TvDestination("mood", "Moods", Icons.Default.Mood),
    TvDestination("search", "Search", Icons.Default.Search),
    TvDestination("watchlist", "Watchlist", Icons.Default.Bookmark),
    TvDestination("settings", "Settings", Icons.Default.Settings)
)

@Composable
fun TvTopBar(currentRoute: String, onNavigate: (String) -> Unit, modifier: Modifier = Modifier) {
    val navigationState = rememberLazyListState()
    LaunchedEffect(currentRoute) {
        val selected = destinations.indexOfFirst { it.route == currentRoute }
        if (selected >= 0) navigationState.scrollToItem(selected)
    }
    Row(modifier
        .fillMaxWidth()
        .height(84.dp)
        .background(
            androidx.compose.ui.graphics.Brush.verticalGradient(
                colors = listOf(
                    NsBackground,
                    NsBackground.copy(alpha = 0.96f),
                    NsBackground.copy(alpha = 0.90f)
                )
            )
        )
        .padding(horizontal = 32.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.padding(end = 28.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(4.dp))
                        .background(NsAccent)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("NOWSHOWING", color = NsTextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
            }
            Text("YOUR EVENING, SORTED", color = NsAccent, fontSize = 10.sp, letterSpacing = 1.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 16.dp))
        }
        LazyRow(Modifier.weight(1f).testTag("primary-navigation"), state = navigationState, horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)) {
            items(destinations, key = { it.route }) { destination ->
                TvSectionTab(destination.label, currentRoute == destination.route, icon = destination.icon) {
                    if (currentRoute != destination.route) onNavigate(destination.route)
                }
            }
        }
    }
}
