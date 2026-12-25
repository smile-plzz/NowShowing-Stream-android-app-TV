package com.nowshowing.tv.ui.details

import android.app.Application
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nowshowing.tv.R
import com.nowshowing.tv.library.LibraryResolver
import com.nowshowing.tv.library.PlaybackCandidate
import com.nowshowing.tv.library.TitleRequest
import com.nowshowing.tv.ui.common.NsActionButton
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Finds out whether the viewer's own servers or the public domain have a title, before offering to play it. */
class LibraryAvailabilityViewModel(application: Application) : AndroidViewModel(application) {
    private val resolver = LibraryResolver(application)
    private val _best = MutableStateFlow<PlaybackCandidate?>(null)
    val best = _best.asStateFlow()
    private var job: Job? = null

    fun check(request: TitleRequest) {
        job?.cancel()
        _best.value = null
        if (!resolver.mayHave(request)) return
        job = viewModelScope.launch {
            delay(300) // Moving along a row of episodes should not query the server for each one.
            _best.value = resolver.resolve(request).candidates.firstOrNull()
        }
    }
}

/** Shown only when the title can really be played, and named after where it plays from. */
@Composable
internal fun LibraryPlayButton(request: TitleRequest, onPlay: () -> Unit) {
    val viewModel: LibraryAvailabilityViewModel = viewModel()
    val best by viewModel.best.collectAsStateWithLifecycle()
    LaunchedEffect(request) { viewModel.check(request) }
    best?.let {
        NsActionButton(stringResource(R.string.library_play_from, it.providerName), Icons.Rounded.VideoLibrary, focusKey = "details-action:library", onClick = onPlay)
    }
}
