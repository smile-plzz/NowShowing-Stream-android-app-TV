package com.nowshowing.tv.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nowshowing.tv.ui.theme.NsMotion
import com.nowshowing.tv.ui.theme.NsSpacing
import com.nowshowing.tv.ui.theme.NsSurface1
import com.nowshowing.tv.ui.theme.NsTextPrimary
import com.nowshowing.tv.ui.theme.NsTextSecondary
import com.nowshowing.tv.ui.theme.NsTypography

data class PanelChoice(
    val label: String,
    val icon: ImageVector? = null,
    val selected: Boolean = false,
    val onSelect: () -> Unit
)

/**
 * A panel on the right edge, in its own window so focus returns to the same item when it closes.
 * Opens on the selected choice, or the first one.
 */
@Composable
fun SidePanel(title: String, onDismiss: () -> Unit, choices: List<PanelChoice>, subtitle: String? = null) {
    val shown = remember { MutableTransitionState(false).apply { targetState = true } }
    var chosen by remember { mutableStateOf<PanelChoice?>(null) }
    val close = { shown.targetState = false }
    // The window goes once the panel has slid away, and then the choice acts on the screen behind it.
    LaunchedEffect(shown.currentState, shown.isIdle) {
        if (shown.isIdle && !shown.currentState) { onDismiss(); chosen?.onSelect?.invoke() }
    }
    Dialog(close, DialogProperties(usePlatformDefaultWidth = false)) {
        // The long press that opened the panel is still held. Ignore keys until a new press begins,
        // or its release would activate the first choice.
        var armed by remember { mutableStateOf(false) }
        val start = choices.indexOfFirst { it.selected }.coerceAtLeast(0)
        val list = rememberLazyListState((start - 2).coerceAtLeast(0))
        val entry = remember { FocusRequester() }
        LaunchedEffect(Unit) { withFrameNanos { }; runCatching { entry.requestFocus() } }
        Box(
            Modifier.fillMaxSize().onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) armed = true
                !armed || !shown.targetState
            },
            contentAlignment = Alignment.CenterEnd
        ) {
            AnimatedVisibility(
                shown,
                enter = slideInHorizontally(NsMotion.panel()) { it } + fadeIn(NsMotion.panel()),
                exit = slideOutHorizontally(NsMotion.leave()) { it } + fadeOut(NsMotion.leave())
            ) { Column(
                Modifier.fillMaxHeight().width(400.dp).background(NsSurface1)
                    .padding(horizontal = 28.dp, vertical = NsSpacing.safeMarginVertical)
            ) {
                Text(title, style = NsTypography.Headline, color = NsTextPrimary, maxLines = 2)
                subtitle?.takeIf { it.isNotBlank() }?.let { Text(it, style = NsTypography.Micro, color = NsTextSecondary, maxLines = 3) }
                LazyColumn(
                    Modifier.padding(top = 14.dp), state = list, contentPadding = PaddingValues(vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(choices) { index, choice ->
                        NsActionButton(
                            label = choice.label, icon = choice.icon, isAccent = choice.selected,
                            modifier = Modifier.fillMaxWidth().then(if (index == start) Modifier.focusRequester(entry) else Modifier),
                            onClick = { chosen = choice; close() }
                        )
                    }
                }
            } }
        }
    }
}
