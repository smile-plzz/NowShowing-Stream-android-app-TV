package com.nowshowing.tv.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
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
import com.nowshowing.tv.ui.common.ReturnFocusState
import com.nowshowing.tv.ui.theme.NsAccent
import com.nowshowing.tv.ui.theme.NsBackground
import com.nowshowing.tv.ui.theme.NsMotion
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

    /** Items the current screen may still want to focus itself. */
    internal var restoring: ReturnFocusState? = null
}

val LocalShellFocus = staticCompositionLocalOf<ShellFocus?> { null }

fun showsRail(route: String?): Boolean =
    route != null && route != Screen.Player.route && route != Screen.LibraryPlayer.route

/** Keeps a screen clear of the rail. Each screen owns its inset, so one that is fading out never shifts sideways. */
fun Modifier.railInset(): Modifier = padding(start = RailMetrics.ContentInset)

/** The frame around every screen: content, with the navigation rail along the left edge. */
@Composable
fun AppShell(
    route: String?, entryId: String?, onNavigate: (String) -> Unit,
    section: RailSection? = RailSection.of(route), content: @Composable () -> Unit
) {
    val rail = remember { FocusRequester() }
    val contentFocus = remember { FocusRequester() }
    val shell = remember { ShellFocus() }
    var contentFocused by remember { mutableStateOf(false) }
    var railFocused by remember { mutableStateOf(false) }
    val hasRail = showsRail(route)
    // Opening a section hands focus on to its content, so the rail closes at once instead of waiting for it.
    val expanded = hasRail && railFocused && shell.viewerMoved
    val openness = animateFloatAsState(if (expanded) 1f else 0f, NsMotion.panel(), label = "rail")
    // The rail fades out with the section it last showed when a player opens.
    var shownSection by remember { mutableStateOf(section) }
    if (hasRail) shownSection = section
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
        repeat(ENTRY_ATTEMPTS) { attempt ->
            delay(ENTRY_INTERVAL_MS)
            if (railFocused && shell.viewerMoved) return@LaunchedEffect
            // An item this screen wants to focus itself goes first. Focusing another one before it scrolls the page twice.
            val restoring = shell.restoring?.let { it.pending != null && (it.claiming || attempt < RESTORE_ATTEMPTS) } == true
            if (!contentFocused && !restoring) runCatching { contentFocus.requestFocus() }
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
            // Content dims behind the open rail, darkest beside it.
            Box(Modifier.fillMaxSize().drawBehind {
                if (openness.value > 0f) drawRect(ScrimBrush, alpha = openness.value)
            })
            AnimatedVisibility(hasRail, enter = fadeIn(NsMotion.enter()), exit = fadeOut(NsMotion.leave())) {
                NavigationRail(
                    current = shownSection,
                    entry = rail,
                    enabled = hasRail,
                    expanded = expanded,
                    openness = { openness.value },
                    onOpen = {
                        if (it.route != route) onNavigate(it.route)
                        else if (!returnToContent()) runCatching { contentFocus.requestFocus() }
                    },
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

private val ScrimBrush = Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.75f), Color.Black.copy(alpha = 0.3f)))

private fun KeyEvent.isDirectionPress() = type == KeyEventType.KeyDown &&
    (key == Key.DirectionUp || key == Key.DirectionDown || key == Key.DirectionLeft || key == Key.DirectionRight)

private const val ENTRY_ATTEMPTS = 40
private const val ENTRY_INTERVAL_MS = 100L

/** After this long the item is not coming, for example because it was removed. */
private const val RESTORE_ATTEMPTS = 12

private val ItemHeight = 48.dp
private val ItemGap = 6.dp
private val RailPadding = 10.dp

/**
 * Icons at rest; labels appear while the rail is open. It opens over the content, so nothing reflows: the
 * layout keeps the closed width, and the surface, highlight and labels are only drawn wider.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun NavigationRail(
    current: RailSection?,
    entry: FocusRequester,
    enabled: Boolean,
    expanded: Boolean,
    openness: () -> Float,
    onOpen: (RailSection) -> Unit,
    modifier: Modifier = Modifier
) {
    // Screens outside every section still need somewhere for the rail to be entered.
    val entrySection = current ?: RailSection.HOME
    var focused by remember { mutableStateOf<RailSection?>(null) }
    val position = remember { Animatable(entrySection.ordinal.toFloat()) }
    // Fades in step with the label colours, so a label is never dark on dark while the rail closes.
    val highlight = animateFloatAsState(if (focused != null) 1f else 0f, NsMotion.quick(), label = "highlight")
    // The highlight glides between items, but appears in place when the rail is entered.
    LaunchedEffect(focused) {
        val target = focused?.ordinal?.toFloat() ?: return@LaunchedEffect
        if (highlight.value > 0.5f) position.animateTo(target, NsMotion.quick()) else position.snapTo(target)
    }

    Column(
        modifier
            .fillMaxHeight()
            .width(RailMetrics.Collapsed)
            .drawBehind {
                val open = openness()
                val width = RailMetrics.Collapsed.toPx() + (RailMetrics.Expanded - RailMetrics.Collapsed).toPx() * open
                drawRect(lerp(NsBackground, NsSurface1, open), size = Size(width, size.height))
                val step = (ItemHeight + ItemGap).toPx()
                val top = (size.height - step * RailSection.entries.size + ItemGap.toPx()) / 2
                fun pill(index: Float, color: Color) = drawRoundRect(
                    color, Offset(RailPadding.toPx(), top + step * index),
                    Size(width - RailPadding.toPx() * 2, ItemHeight.toPx()), CornerRadius(NsShape.smallControlRadius.toPx())
                )
                current?.let { pill(it.ordinal.toFloat(), NsSurface2) }
                // Focus is the one light surface on screen, readable from across the room on any panel.
                if (highlight.value > 0f) pill(position.value, NsTextPrimary.copy(alpha = highlight.value))
            }
            .testTag("primary-navigation")
            .focusProperties { enter = { entry } }
            .focusGroup()
            .padding(horizontal = RailPadding),
        verticalArrangement = Arrangement.spacedBy(ItemGap, Alignment.CenterVertically)
    ) {
        RailSection.entries.forEach { section ->
            RailItem(
                section = section,
                isCurrent = section == current,
                enabled = enabled,
                expanded = expanded,
                openness = openness,
                modifier = if (section == entrySection) Modifier.focusRequester(entry) else Modifier,
                onFocus = { if (it) focused = section else if (focused == section) focused = null },
                onClick = { onOpen(section) }
            )
        }
    }
}

@Composable
private fun RailItem(
    section: RailSection, isCurrent: Boolean, enabled: Boolean, expanded: Boolean, openness: () -> Float,
    modifier: Modifier, onFocus: (Boolean) -> Unit, onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val label = stringResource(section.label)
    val text by animateColorAsState(
        if (focused) NsBackground else if (isCurrent) NsTextPrimary else NsTextSecondary, NsMotion.quick(), label = "text")
    val icon by animateColorAsState(
        if (focused) NsBackground else if (isCurrent) NsAccent else NsTextSecondary, NsMotion.quick(), label = "icon")
    // Kept until the closing animation ends, then dropped so the closed rail costs nothing to draw.
    val showLabel by remember { derivedStateOf { openness() > 0f } }
    // The item is only as wide as the closed rail. If it grew with the open rail, pressing Right would
    // skip the first card, which the rail covers.
    Box(
        modifier
            .fillMaxWidth()
            .height(ItemHeight)
            .onFocusChanged { focused = it.isFocused; onFocus(it.isFocused) }
            .focusProperties { canFocus = enabled }
            .semantics { contentDescription = label; selected = isCurrent }
            .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.CenterStart
    ) {
        Icon(section.icon, null, Modifier.padding(start = 14.dp).size(24.dp), tint = icon)
        if (expanded || showLabel) Text(
            label,
            Modifier.clearAndSetSemantics { }.wrapContentWidth(Alignment.Start, unbounded = true).padding(start = 56.dp)
                .graphicsLayer {
                    // Labels follow the opening edge instead of being uncovered by it.
                    val shown = ((openness() - 0.25f) / 0.75f).coerceIn(0f, 1f)
                    alpha = shown
                    translationX = (shown - 1f) * 14.dp.toPx()
                },
            color = text, style = NsTypography.Micro, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false
        )
    }
}
