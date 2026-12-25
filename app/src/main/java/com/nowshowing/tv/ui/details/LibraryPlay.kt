package com.nowshowing.tv.ui.details

import android.app.Application
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nowshowing.tv.BuildConfig
import com.nowshowing.tv.R
import com.nowshowing.tv.ui.theme.NsTextSecondary
import com.nowshowing.tv.ui.theme.NsTypography
import com.nowshowing.tv.library.LibraryResolver
import com.nowshowing.tv.library.PlaybackCandidate
import com.nowshowing.tv.library.TitleRequest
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

    /** True once a search has ended without finding the title. */
    private val _missing = MutableStateFlow(false)
    val missing = _missing.asStateFlow()

    fun check(request: TitleRequest) {
        job?.cancel()
        _best.value = null
        _missing.value = !resolver.mayHave(request)
        if (_missing.value) return
        job = viewModelScope.launch {
            delay(300) // Moving along a row of episodes should not query the server for each one.
            _best.value = resolver.resolve(request).candidates.firstOrNull()
            _missing.value = _best.value == null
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
        DetailActionButton(
            label = stringResource(R.string.library_play_from, it.providerName),
            icon = Icons.Rounded.VideoLibrary, isPrimary = !BuildConfig.WEB_SOURCES, onClick = onPlay
        )
    }
}

/** Without web sources the library is the only way to play, so say why there is no play button. */
@Composable
internal fun LibraryMissingHint() {
    val viewModel: LibraryAvailabilityViewModel = viewModel()
    val missing by viewModel.missing.collectAsStateWithLifecycle()
    if (!BuildConfig.WEB_SOURCES && missing) {
        Text(stringResource(R.string.library_not_available), Modifier.padding(top = 8.dp),
            style = NsTypography.Micro, color = NsTextSecondary)
    }
}
