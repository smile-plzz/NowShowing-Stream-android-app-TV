package com.nowshowing.tv.ui.home

import com.nowshowing.tv.ui.common.LocalTitleActions
import com.nowshowing.tv.ui.common.NsActionButton
import com.nowshowing.tv.ui.common.TitleRef
import com.nowshowing.tv.ui.common.NsPosterCard
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.nowshowing.tv.data.db.ContinueItem
import com.nowshowing.tv.data.db.RecentItem
import com.nowshowing.tv.ui.common.FocusKey
import com.nowshowing.tv.ui.theme.*

@Composable
internal fun RecentlyOpenedRow(items: List<RecentItem>, onOpen: (RecentItem) -> Unit) {
    val rowState = rememberLazyListState()
    val actions = LocalTitleActions.current
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Text(androidx.compose.ui.res.stringResource(com.nowshowing.tv.R.string.history_recently_opened), color = TextPrimary, fontSize = 20.sp,
            modifier = Modifier.padding(horizontal = 48.dp))
        Text(androidx.compose.ui.res.stringResource(com.nowshowing.tv.R.string.history_return_to_your_last_episode), color = TextMuted, fontSize = 16.sp,
            modifier = Modifier.padding(horizontal = 48.dp, vertical = 6.dp))
        LazyRow(state = rowState, contentPadding = PaddingValues(horizontal = 48.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            items(items, key = { it.imdbID }) { item ->
                NsPosterCard(title = item.title, posterUrl = item.poster, year = item.year,
                    badge = item.badge, focusKey = FocusKey.of("recent", item.imdbID),
                    onClick = { onOpen(item) },
                    onContextAction = { actions(TitleRef(item.imdbID, item.title, item.year, item.type, item.poster)) })
            }
        }
    }
}

@Composable
internal fun HistoryManager(
    recent: List<RecentItem>,
    native: List<ContinueItem>,
    onClose: () -> Unit,
    onRemoveRecent: (String) -> Unit,
    onMarkWatched: (RecentItem) -> Unit,
    onRemoveNative: (String) -> Unit
) {
    val closeFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { closeFocus.requestFocus() }
    Dialog(onDismissRequest = onClose) {
        Column(Modifier.width(620.dp).heightIn(max = 520.dp)
            .background(SurfaceDark, RoundedCornerShape(20.dp)).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(androidx.compose.ui.res.stringResource(com.nowshowing.tv.R.string.history_your_viewing_history), color = TextPrimary, fontSize = 22.sp)
            Text(androidx.compose.ui.res.stringResource(com.nowshowing.tv.R.string.history_opened_titles_are_saved_on),
                color = TextMuted, fontSize = 16.sp)
            NsActionButton("Done", null, modifier = Modifier.focusRequester(closeFocus), onClick = onClose)
            LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (recent.isEmpty() && native.isEmpty()) {
                    item { Text(androidx.compose.ui.res.stringResource(com.nowshowing.tv.R.string.history_nothing_here_yet_open_a), color = TextMuted) }
                }
                items(recent, key = { "recent:${it.imdbID}" }) { item ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(item.title, color = TextPrimary, fontSize = 16.sp)
                        Text(item.badge, color = TextMuted, fontSize = 16.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NsActionButton(if (item.watched) "Mark unwatched" else "Mark watched", null) { onMarkWatched(item) }
                            NsActionButton("Remove", null) { onRemoveRecent(item.imdbID) }
                        }
                    }
                }
                items(native, key = { "native:${it.imdbID}" }) { item ->
                    Column {
                        Text(item.title + " · Direct stream", color = TextPrimary)
                        NsActionButton("Remove from Continue Watching", null) { onRemoveNative(item.imdbID) }
                    }
                }
            }
        }
    }
}
