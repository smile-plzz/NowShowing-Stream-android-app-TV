package com.nowshowing.tv.ui.home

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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.nowshowing.tv.R
import com.nowshowing.tv.data.db.ContinueItem
import com.nowshowing.tv.data.db.RecentItem
import com.nowshowing.tv.ui.common.FocusKey
import com.nowshowing.tv.ui.common.LocalTitleActions
import com.nowshowing.tv.ui.common.NsActionButton
import com.nowshowing.tv.ui.common.NsPosterCard
import com.nowshowing.tv.ui.common.SectionHeading
import com.nowshowing.tv.ui.common.TitleRef
import com.nowshowing.tv.ui.theme.*

@Composable
internal fun RecentlyOpenedRow(items: List<RecentItem>, onOpen: (RecentItem) -> Unit) {
    val rowState = rememberLazyListState()
    val actions = LocalTitleActions.current
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        SectionHeading(stringResource(R.string.history_recently_opened))
        Text(stringResource(R.string.history_return_to_your_last_episode), color = NsTextTertiary, fontSize = 16.sp,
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
            .background(NsSurface1, RoundedCornerShape(20.dp)).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.history_your_viewing_history), color = NsTextPrimary, fontSize = 22.sp)
            Text(stringResource(R.string.history_opened_titles_are_saved_on),
                color = NsTextTertiary, fontSize = 16.sp)
            NsActionButton(stringResource(R.string.settings_done), null, modifier = Modifier.focusRequester(closeFocus), onClick = onClose)
            LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (recent.isEmpty() && native.isEmpty()) {
                    item { Text(stringResource(R.string.history_nothing_here_yet_open_a), color = NsTextTertiary) }
                }
                items(recent, key = { "recent:${it.imdbID}" }) { item ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(item.title, color = NsTextPrimary, fontSize = 16.sp)
                        Text(item.badge, color = NsTextTertiary, fontSize = 16.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NsActionButton(if (item.watched) stringResource(R.string.history_mark_unwatched) else stringResource(R.string.history_mark_watched), null) { onMarkWatched(item) }
                            NsActionButton(stringResource(R.string.servers_remove), null) { onRemoveRecent(item.imdbID) }
                        }
                    }
                }
                items(native, key = { "native:${it.imdbID}" }) { item ->
                    Column {
                        Text(item.title + " · Direct stream", color = NsTextPrimary)
                        NsActionButton(stringResource(R.string.history_remove_from_continue_watching), null) { onRemoveNative(item.imdbID) }
                    }
                }
            }
        }
    }
}
