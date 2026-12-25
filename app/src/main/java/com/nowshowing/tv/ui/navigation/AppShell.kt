package com.nowshowing.tv.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nowshowing.tv.R
import com.nowshowing.tv.ui.theme.NsAccent
import com.nowshowing.tv.ui.theme.NsBackground
import com.nowshowing.tv.ui.theme.NsShape
import com.nowshowing.tv.ui.theme.NsSurface1
import com.nowshowing.tv.ui.theme.NsSurface2
import com.nowshowing.tv.ui.theme.NsTextPrimary
import com.nowshowing.tv.ui.theme.NsTextSecondary
import com.nowshowing.tv.ui.theme.NsTypography
import kotlinx.coroutines.delay

/** Top-level destinations in rail order. */
enum class RailSection(val route: String, @StringRes val label: Int, val icon: ImageVector) {
    SEARCH(Screen.Search.route, R.string.nav_search, Icons.Rounded.Search),
    HOME(Screen.Home.route, R.string.nav_home, Icons.Rounded.Home),
    DISCOVER(Screen.Discover.route, R.string.nav_discover, Icons.Rounded.Explore),
    MOVIES(Screen.Movies.route, R.string.nav_movies, Icons.Rounded.Movie),
    SERIES(Screen.TV.route, R.string.nav_series, Icons.Rounded.Tv),
    MOODS(Screen.Mood.route, R.string.nav_moods, Icons.Rounded.Mood),
    WATCHLIST(Screen.Watchlist.route, R.string.nav_watchlist, Icons.Rounded.Bookmarks),
    SETTINGS(Screen.Settings.route, R.string.nav_settings, Icons.Rounded.Settings);

    companion object {
        /** Null for screens that belong to no section, such as title details. */
        fun of(route: String?): RailSection? =
            if (route == Screen.Collection.route) DISCOVER else entries.firstOrNull { it.route == route }
    }
}

object RailMetrics {
    val Collapsed = 72.dp
    val Expanded = 232.dp

    /** Screens keep their own 48 dp margin, so content starts clear of the rail. */
    val ContentInset = 56.dp
}

/** Lets a screen know the viewer has moved on, so late-loading content does not pull focus away from them. */
@Stable
class ShellFocus {
    /** The viewer has pressed a direction key on this screen, so focus is theirs to move. */
    var viewerMoved by mutableStateOf(false)
        internal set

    /** What had focus at the last key press in the content, when that element can be returned to. */
    internal var lastFocused: FocusRequester? = null
}

val LocalShellFocus = staticCompositionLocalOf<ShellFocus?> { null }

fun showsRail(route: String?): Boolean =
    route != null && route != Screen.Player.route && route != Screen.LibraryPlayer.route

/** The frame around every screen: content, with the navigation rail along the left edge. */
@Composable
fun AppShell(route: String?, entryId: String?, onNavigate: (String) -> Unit, content: @Composable () -> Unit) {
    val rail = remember { FocusRequester() }
    val contentFocus = remember { FocusRequester() }
    val shell = remember { ShellFocus() }
    var contentFocused by remember { mutableStateOf(false) }
    var railFocused by remember { mutableStateOf(false) }
    val hasRail = showsRail(route)
    val returnToContent = {
        shell.lastFocused?.let { runCatching { it.requestFocus() } }
        contentFocused
    }

    // A new screen starts with focus in its content. Content can take a moment to load, so keep offering
    // it until something accepts or the viewer takes over; the rail is the fallback, never "nowhere".
    LaunchedEffect(entryId) {
        shell.viewerMoved = false
        shell.lastFocused = null
        if (!hasRail) return@LaunchedEffect
        // Runs for the whole period even if something has focus: at first that can be the previous screen,
        // which is still fading out and takes its focus with it.
        repeat(ENTRY_ATTEMPTS) {
            delay(ENTRY_INTERVAL_MS)
            if (railFocused && shell.viewerMoved) return@LaunchedEffect
            if (!contentFocused) runCatching { contentFocus.requestFocus() }
        }
        if (!contentFocused && !railFocused) runCatching { rail.requestFocus() }
    }

    // Android gives focus to the first element, which is the rail, on the first key after pointer use.
    // Unless the viewer moved there, pass it on to the content.
    LaunchedEffect(railFocused) {
        if (railFocused && !shell.viewerMoved) runCatching { contentFocus.requestFocus() }
    }

    CompositionLocalProvider(LocalShellFocus provides shell) {
        Box(Modifier.fillMaxSize().background(NsBackground)) {
            Box(
                Modifier.fillMaxSize()
                    .padding(start = if (hasRail) RailMetrics.ContentInset else 0.dp)
                    .onFocusChanged { contentFocused = it.hasFocus }
                    // Runs before the focused element's own handler, which records itself; see returnFocus().
                    .onPreviewKeyEvent {
                        shell.lastFocused = null
                        if (it.isDirectionPress()) shell.viewerMoved = true
                        false
                    }
                    .focusRequester(contentFocus)
                    .focusGroup()
            ) { content() }
            if (hasRail) {
                NavigationRail(
                    current = RailSection.of(route),
                    entry = rail,
                    onOpen = onNavigate,
                    onReturn = { returnToContent() },
                    modifier = Modifier
                        .onFocusChanged { railFocused = it.hasFocus }
                        .onPreviewKeyEvent {
                            if (it.isDirectionPress()) shell.viewerMoved = true
                            it.type == KeyEventType.KeyDown && it.key == Key.DirectionRight && returnToContent()
                        }
                )
            }
        }
    }
}

private fun KeyEvent.isDirectionPress() = type == KeyEventType.KeyDown &&
    (key == Key.DirectionUp || key == Key.DirectionDown || key == Key.DirectionLeft || key == Key.DirectionRight)

private const val ENTRY_ATTEMPTS = 40
private const val ENTRY_INTERVAL_MS = 100L

/** Icons at rest; labels appear while the rail has focus. It opens over the content, so nothing reflows. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun NavigationRail(
    current: RailSection?,
    onOpen: (String) -> Unit,
    onReturn: () -> Boolean,
    modifier: Modifier = Modifier,
    entry: FocusRequester = remember { FocusRequester() }
) {
    var expanded by remember { mutableStateOf(false) }
    val width by animateDpAsState(if (expanded) RailMetrics.Expanded else RailMetrics.Collapsed, tween(160), label = "rail")
    val focusManager = LocalFocusManager.current
    // Screens outside every section still need somewhere for the rail to be entered.
    val entrySection = current ?: RailSection.HOME

    Column(
        modifier
            .fillMaxHeight()
            .width(width)
            .background(if (expanded) NsSurface1 else NsBackground)
            .testTag("primary-navigation")
            .onFocusChanged { expanded = it.hasFocus }
            .focusProperties { enter = { entry } }
            .focusGroup()
            .padding(horizontal = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
    ) {
        RailSection.entries.forEach { section ->
            RailItem(
                section = section,
                isCurrent = section == current,
                expanded = expanded,
                modifier = if (section == entrySection) Modifier.focusRequester(entry) else Modifier,
                onClick = {
                    when {
                        section != current -> onOpen(section.route)
                        !onReturn() -> focusManager.moveFocus(FocusDirection.Right)
                    }
                }
            )
        }
    }
}

@Composable
private fun RailItem(section: RailSection, isCurrent: Boolean, expanded: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val label = stringResource(section.label)
    val tint = when {
        focused -> NsBackground
        isCurrent -> NsTextPrimary
        else -> NsTextSecondary
    }
    Box(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(NsShape.smallControlRadius))
            // Focus is the one light surface on screen, readable from across the room on any panel.
            .background(if (focused) NsTextPrimary else if (isCurrent) NsSurface2 else Color.Transparent)
    ) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Icon(section.icon, null, Modifier.size(24.dp), tint = if (isCurrent && !focused) NsAccent else tint)
            if (expanded) Text(label, Modifier.clearAndSetSemantics { }, color = tint, style = NsTypography.Micro,
                fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
        }
        // The focus target stays as narrow as the closed rail. If it grew with the open rail, pressing Right
        // would skip the first card, which the rail covers.
        Box(
            modifier
                .size(RailMetrics.Collapsed - 20.dp, 48.dp)
                .semantics { contentDescription = label; selected = isCurrent }
                .clickable(interactionSource = interaction, indication = null, role = Role.Tab, onClick = onClick)
        )
    }
}
