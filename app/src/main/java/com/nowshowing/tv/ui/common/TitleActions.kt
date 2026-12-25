package com.nowshowing.tv.ui.common

import android.app.Application
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkRemove
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nowshowing.tv.R
import com.nowshowing.tv.data.db.ContinueItem
import com.nowshowing.tv.data.db.RecentItem
import com.nowshowing.tv.data.db.WatchlistItem
import com.nowshowing.tv.data.repository.MediaRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Enough about a card to act on it without opening the title. */
data class TitleRef(val imdbId: String, val title: String, val year: String, val type: String, val poster: String)

/** Counts changes made outside a screen's own view model, so visible lists know to reload. */
object LibraryChanges {
    private val mutable = MutableStateFlow(0)
    val version = mutable.asStateFlow()
    fun notifyChanged() = mutable.update { it + 1 }
}

/** Opens the action panel for a title. Every poster card uses it for long-press OK and the Menu key. */
val LocalTitleActions = staticCompositionLocalOf<(TitleRef) -> Unit> { {} }

data class TitleActionsState(
    val title: TitleRef,
    val inWatchlist: Boolean,
    val recent: RecentItem?,
    val resumable: ContinueItem?
)

class TitleActionsViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = MediaRepository(application)
    private val _state = MutableStateFlow<TitleActionsState?>(null)
    val state = _state.asStateFlow()

    fun open(title: TitleRef) {
        viewModelScope.launch {
            _state.value = TitleActionsState(
                title = title,
                inWatchlist = repository.isInWatchlist(title.imdbId),
                recent = repository.getRecentlyOpened().firstOrNull { it.imdbID == title.imdbId },
                resumable = repository.getContinueWatching().firstOrNull { it.imdbID == title.imdbId }
            )
        }
    }

    fun close() { _state.value = null }

    fun toggleWatchlist(state: TitleActionsState) = change {
        if (state.inWatchlist) repository.removeFromWatchlist(state.title.imdbId)
        else repository.addToWatchlist(state.title.run { WatchlistItem(imdbId, title, poster, year, type) })
    }

    fun toggleWatched(item: RecentItem) = change { repository.setRecentlyWatched(item.imdbID, !item.watched) }
    fun removeRecent(id: String) = change { repository.removeRecentlyOpened(id) }
    fun removeResumable(id: String) = change { repository.removeFromContinueWatching(id) }

    private fun change(action: suspend () -> Unit) {
        viewModelScope.launch { action(); LibraryChanges.notifyChanged() }
    }
}

@Composable
fun TitleActionsHost(onOpen: (TitleRef) -> Unit, content: @Composable () -> Unit) {
    val viewModel: TitleActionsViewModel = viewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val open = remember(viewModel) { { title: TitleRef -> viewModel.open(title) } }
    CompositionLocalProvider(LocalTitleActions provides open, content = content)
    state?.let { current ->
        SidePanel(
            title = current.title.title,
            subtitle = listOf(current.title.year, stringResource(if (current.title.type == "series") R.string.type_series else R.string.type_movie))
                .filter { it.isNotBlank() }.joinToString(" · "),
            onDismiss = viewModel::close,
            choices = titleChoices(current, viewModel) { onOpen(current.title) }
        )
    }
}

@Composable
private fun titleChoices(state: TitleActionsState, viewModel: TitleActionsViewModel, onOpen: () -> Unit): List<PanelChoice> {
    val open = PanelChoice(stringResource(R.string.action_details), Icons.Rounded.Info, onSelect = onOpen)
    val watchlist = PanelChoice(
        stringResource(if (state.inWatchlist) R.string.action_watchlist_remove else R.string.action_watchlist_add),
        if (state.inWatchlist) Icons.Rounded.BookmarkRemove else Icons.Rounded.BookmarkAdd
    ) { viewModel.toggleWatchlist(state) }
    val watched = state.recent?.let {
        PanelChoice(stringResource(if (it.watched) R.string.action_unwatched else R.string.action_watched), Icons.Rounded.Check) {
            viewModel.toggleWatched(it)
        }
    }
    val history = state.recent?.let {
        PanelChoice(stringResource(R.string.action_remove_recent), Icons.Rounded.Close) { viewModel.removeRecent(it.imdbID) }
    }
    val resume = state.resumable?.let {
        PanelChoice(stringResource(R.string.action_remove_continue), Icons.Rounded.Close) { viewModel.removeResumable(it.imdbID) }
    }
    return listOfNotNull(open, watchlist, watched, history, resume)
}
