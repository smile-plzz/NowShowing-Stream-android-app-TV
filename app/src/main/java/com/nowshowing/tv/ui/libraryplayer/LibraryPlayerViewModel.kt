package com.nowshowing.tv.ui.libraryplayer

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.nowshowing.tv.R
import com.nowshowing.tv.data.repository.MediaRepository
import com.nowshowing.tv.library.LibraryResolver
import com.nowshowing.tv.library.LibraryServerStore
import com.nowshowing.tv.library.PlaybackCandidate
import com.nowshowing.tv.library.PlaybackProblem
import com.nowshowing.tv.library.PlaybackRecovery
import com.nowshowing.tv.library.RecoveryAction
import com.nowshowing.tv.library.TitleRequest
import com.nowshowing.tv.library.runtimeMinutes
import com.nowshowing.tv.playback.EpisodeStep
import com.nowshowing.tv.playback.PlaybackPreferences
import com.nowshowing.tv.playback.nextEpisodeStep
import com.nowshowing.tv.ui.browse.startYear
import com.nowshowing.tv.ui.common.LibraryChanges
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class PlayerPhase { FINDING, LOADING, PLAYING, PAUSED, BUFFERING, RECOVERING, SWITCHING, OFFLINE, FAILED, UP_NEXT, FINISHED }

data class TrackChoice(val label: String, val selected: Boolean, val group: Tracks.Group, val index: Int)

data class LibraryPlayerState(
    val phase: PlayerPhase = PlayerPhase.FINDING,
    val title: String = "",
    val isSeries: Boolean = false,
    val season: Int = 1,
    val episode: Int = 1,
    val candidates: List<PlaybackCandidate> = emptyList(),
    val current: PlaybackCandidate? = null,
    @StringRes val message: Int? = null,
    val messageDetail: String = "",
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val audio: List<TrackChoice> = emptyList(),
    val subtitles: List<TrackChoice> = emptyList(),
    val next: EpisodeStep.Play? = null,
    val countdown: Int? = null
)

/** Plays titles from the viewer's own servers and the public domain, with one reusable player. */
@OptIn(UnstableApi::class)
class LibraryPlayerViewModel(application: Application) : AndroidViewModel(application), Player.Listener {
    private val repository = MediaRepository(application)
    private val resolver = LibraryResolver(application)
    private val servers = LibraryServerStore(application)
    private val preferences = PlaybackPreferences(application)
    private val connectivity = application.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    /** Outlives this screen, so the last position is written even while the player is closing. */
    private val saving = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(LibraryPlayerState())
    val state = _state.asStateFlow()

    // Sized for TVs with little memory: at most 30 seconds or 32 MB ahead.
    val player: ExoPlayer = ExoPlayer.Builder(application)
        .setLoadControl(DefaultLoadControl.Builder().setBufferDurationsMs(15_000, 30_000, 1_500, 3_000)
            .setTargetBufferBytes(32 * 1024 * 1024).build())
        .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
        .setHandleAudioBecomingNoisy(true)
        .build().also { it.addListener(this) }

    private var request: TitleRequest? = null
    private var poster = ""
    private var totalSeasons = 1
    private var recovery: PlaybackRecovery? = null
    private var resumeAt = 0L
    private var startedAt = 0L
    private var started = false
    private var loadJob: Job? = null
    private var watchdog: Job? = null
    private var recoveryJob: Job? = null
    private var stabilityJob: Job? = null
    private var nextJob: Job? = null

    init {
        viewModelScope.launch {
            var ticks = 0
            while (true) {
                delay(500)
                if (started) publishPosition()
                if (player.isPlaying && ++ticks % 20 == 0) savePosition()
            }
        }
    }

    fun open(imdbId: String, season: Int, episode: Int, type: String) {
        if (request?.imdbId == imdbId) return // Same screen after a configuration change.
        play(TitleRequest(imdbId, "", 0, type == "series", season, episode))
    }

    fun retry() { request?.let(::play) }

    private fun play(wanted: TitleRequest) {
        cancelJobs()
        player.stop()
        started = false
        request = wanted
        _state.value = LibraryPlayerState(title = wanted.title, isSeries = wanted.isSeries, season = wanted.season, episode = wanted.episode)
        loadJob = viewModelScope.launch {
            val detail = repository.getDetails(wanted.imdbId)
            if (detail == null) { failed(R.string.library_no_details); return@launch }
            poster = detail.poster?.takeIf { it != "N/A" }.orEmpty()
            totalSeasons = detail.totalSeasons?.toIntOrNull()?.coerceAtLeast(1) ?: wanted.season
            val full = wanted.copy(title = detail.title, year = startYear(detail.year), runtimeMinutes = runtimeMinutes(detail.runtime))
            request = full
            _state.update { it.copy(title = full.title) }
            val saved = repository.getContinueWatching().firstOrNull {
                it.imdbID == full.imdbId && (!full.isSeries || (it.season == full.season && it.episode == full.episode))
            }
            resumeAt = saved?.positionMs ?: 0L
            val found = resolver.resolve(full)
            if (found.candidates.isEmpty()) {
                if (found.unreachable.isEmpty()) failed(R.string.library_not_found)
                else failed(R.string.library_unreachable, found.unreachable.joinToString(", "))
                return@launch
            }
            start(found.candidates)
        }
    }

    private fun start(candidates: List<PlaybackCandidate>) {
        recovery = PlaybackRecovery(candidates, servers.autoSwitch)
        _state.update { it.copy(candidates = candidates) }
        load(PlayerPhase.LOADING)
    }

    private fun load(phase: PlayerPhase) {
        val candidate = recovery?.current ?: return
        started = false
        startedAt = SystemClock.elapsedRealtime()
        _state.update { it.copy(phase = phase, current = candidate, message = null, audio = emptyList(), subtitles = emptyList()) }
        val http = DefaultHttpDataSource.Factory().setDefaultRequestProperties(candidate.headers).setConnectTimeoutMs(8_000)
        val item = MediaItem.Builder().setUri(candidate.url)
            .apply { if (candidate.isHls) setMimeType(MimeTypes.APPLICATION_M3U8) }.build()
        player.setMediaSource(DefaultMediaSourceFactory(http).createMediaSource(item), resumeAt)
        player.playWhenReady = true
        player.prepare()
        watch(STARTUP_TIMEOUT_MS)
    }

    /** The viewer's own choice restarts the search order from there and keeps their place. */
    fun choose(candidate: PlaybackCandidate) {
        val all = _state.value.candidates
        rememberPosition()
        cancelJobs()
        recovery = PlaybackRecovery(listOf(candidate) + (all - candidate), servers.autoSwitch)
        load(PlayerPhase.SWITCHING)
    }

    fun togglePause() {
        when (_state.value.phase) {
            PlayerPhase.FAILED -> retry()
            PlayerPhase.UP_NEXT, PlayerPhase.FINISHED, PlayerPhase.FINDING -> Unit
            else -> if (player.playWhenReady) { player.pause(); savePosition() } else player.play()
        }
    }

    fun seekBy(deltaMs: Long) {
        if (!started || !player.isCurrentMediaItemSeekable) return
        val duration = player.duration.takeIf { it != C.TIME_UNSET } ?: return
        player.seekTo((player.currentPosition + deltaMs).coerceIn(0, duration))
        publishPosition()
    }

    fun selectAudio(choice: TrackChoice) = select(C.TRACK_TYPE_AUDIO, choice)
    fun selectSubtitles(choice: TrackChoice?) = select(C.TRACK_TYPE_TEXT, choice)

    private fun select(type: Int, choice: TrackChoice?) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon().clearOverridesOfType(type)
            .setTrackTypeDisabled(type, choice == null)
            .apply { choice?.let { addOverride(TrackSelectionOverride(it.group.mediaTrackGroup, it.index)) } }.build()
    }

    fun leaveForeground() { if (started) { player.pause(); savePosition() } }

    // ---- Episodes ----

    fun playNext() {
        val next = _state.value.next
        if (next != null) playEpisode(next) else prepareNext(showWhenReady = true, autoplay = false)
    }

    fun cancelCountdown() { nextJob?.cancel(); _state.update { it.copy(countdown = null) } }

    private fun playEpisode(step: EpisodeStep.Play) {
        val current = request ?: return
        savePosition()
        play(current.copy(season = step.season, episode = step.episode))
    }

    private fun prepareNext(showWhenReady: Boolean, autoplay: Boolean) {
        val current = request ?: return
        nextJob?.cancel()
        nextJob = viewModelScope.launch {
            val next = findNext(current)
            if (next == null) {
                if (showWhenReady) { player.pause(); _state.update { it.copy(phase = PlayerPhase.FINISHED) } }
                return@launch
            }
            if (!autoplay) { playEpisode(next); return@launch }
            _state.update { it.copy(phase = PlayerPhase.UP_NEXT, next = next) }
            if (!preferences.autoplay) return@launch
            for (second in COUNTDOWN_SECONDS downTo 1) {
                _state.update { it.copy(countdown = second) }
                delay(1_000)
            }
            playEpisode(next)
        }
    }

    private suspend fun findNext(current: TitleRequest): EpisodeStep.Play? {
        suspend fun numbers(season: Int) =
            repository.getSeason(current.imdbId, season)?.episodes.orEmpty().mapNotNull { it.episode.toIntOrNull() }
        return when (val step = nextEpisodeStep(current.season, current.episode, totalSeasons, numbers(current.season))) {
            is EpisodeStep.Play -> step
            is EpisodeStep.LoadSeason -> numbers(step.season).filter { it > 0 }.minOrNull()?.let { EpisodeStep.Play(step.season, it) }
            else -> null
        }
    }

    // ---- Player events and recovery ----

    override fun onPlaybackStateChanged(playbackState: Int) = update()
    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) = update()

    private fun update() {
        when (player.playbackState) {
            Player.STATE_BUFFERING -> if (started) {
                stabilityJob?.cancel()
                _state.update { it.copy(phase = PlayerPhase.BUFFERING) }
                if (player.playWhenReady) watch(STALL_TIMEOUT_MS)
            }
            Player.STATE_READY -> {
                watchdog?.cancel()
                started = true
                _state.update { it.copy(phase = if (player.playWhenReady) PlayerPhase.PLAYING else PlayerPhase.PAUSED) }
                publishPosition()
                if (stabilityJob?.isActive != true) stabilityJob = viewModelScope.launch {
                    delay(STABLE_AFTER_MS); recovery?.onStable()
                }
            }
            Player.STATE_ENDED -> if (started) finished()
            Player.STATE_IDLE -> Unit
        }
    }

    private fun finished() {
        cancelJobs()
        started = false
        val current = request ?: return
        saving.launch {
            repository.removeFromContinueWatching(current.imdbId)
            if (current.isSeries) repository.setEpisodeWatched(current.imdbId, current.season, current.episode, true)
            LibraryChanges.notifyChanged()
        }
        if (current.isSeries) prepareNext(showWhenReady = true, autoplay = true)
        else _state.update { it.copy(phase = PlayerPhase.FINISHED) }
    }

    override fun onPlayerError(error: PlaybackException) = recover(classify(error))

    private fun classify(error: PlaybackException): PlaybackProblem = when {
        !isOnline() -> PlaybackProblem.OFFLINE
        error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> {
            val status = (error.cause as? HttpDataSource.InvalidResponseCodeException)?.responseCode ?: 0
            if (status in 400..499 && status != 408 && status != 429) PlaybackProblem.REFUSED else PlaybackProblem.UNREACHABLE
        }
        error.errorCode in 3000..6999 -> PlaybackProblem.UNSUPPORTED // Parsing, decoding, audio output and DRM.
        else -> PlaybackProblem.UNREACHABLE
    }

    private fun recover(problem: PlaybackProblem) {
        rememberPosition()
        watchdog?.cancel(); stabilityJob?.cancel(); recoveryJob?.cancel()
        val failing = recovery?.current
        player.stop()
        started = false
        when (val action = recovery?.onFailure(problem) ?: RecoveryAction.GiveUp) {
            is RecoveryAction.Retry -> {
                _state.update { it.copy(phase = PlayerPhase.RECOVERING) }
                recoveryJob = viewModelScope.launch { delay(action.delayMs); load(PlayerPhase.RECOVERING) }
            }
            is RecoveryAction.Switch -> {
                if (problem != PlaybackProblem.UNSUPPORTED) failing?.let { resolver.reportFailure(it.providerId) }
                load(PlayerPhase.SWITCHING)
            }
            RecoveryAction.WaitForNetwork -> {
                _state.update { it.copy(phase = PlayerPhase.OFFLINE) }
                recoveryJob = viewModelScope.launch { awaitOnline(); load(PlayerPhase.LOADING) }
            }
            RecoveryAction.GiveUp -> {
                if (problem != PlaybackProblem.UNSUPPORTED) failing?.let { resolver.reportFailure(it.providerId) }
                failed(when (problem) {
                    PlaybackProblem.UNSUPPORTED -> R.string.library_unsupported
                    PlaybackProblem.REFUSED -> R.string.library_refused
                    else -> R.string.library_stopped
                }, failing?.providerName.orEmpty())
            }
        }
    }

    private fun watch(timeoutMs: Long) {
        watchdog?.cancel()
        watchdog = viewModelScope.launch {
            delay(timeoutMs)
            recover(if (isOnline()) PlaybackProblem.TIMEOUT else PlaybackProblem.OFFLINE)
        }
    }

    private fun failed(@StringRes message: Int, detail: String = "") =
        _state.update { it.copy(phase = PlayerPhase.FAILED, message = message, messageDetail = detail) }

    override fun onTracksChanged(tracks: Tracks) {
        _state.update { it.copy(audio = choices(tracks, C.TRACK_TYPE_AUDIO), subtitles = choices(tracks, C.TRACK_TYPE_TEXT)) }
    }

    private fun choices(tracks: Tracks, type: Int): List<TrackChoice> =
        tracks.groups.filter { it.type == type }.flatMap { group ->
            (0 until group.length).filter { group.isTrackSupported(it) }.map { group to it }
        }.mapIndexed { position, (group, index) ->
            val format = group.getTrackFormat(index)
            val language = format.language?.takeIf { it != C.LANGUAGE_UNDETERMINED }?.let { Locale.forLanguageTag(it).displayLanguage }
            val label = listOfNotNull(format.label, language).distinct().joinToString(" · ")
            TrackChoice(label.ifBlank { "${position + 1}" }, group.isTrackSelected(index), group, index)
        }

    // ---- Position ----

    private fun publishPosition() = _state.update {
        it.copy(positionMs = player.currentPosition, durationMs = player.duration.takeIf { d -> d != C.TIME_UNSET } ?: 0L)
    }

    private fun rememberPosition() {
        if (!started) return // Keep the last good position when a source fails before it starts.
        resumeAt = player.currentPosition
        savePosition()
    }

    private fun savePosition() {
        val current = request ?: return
        if (!started) return
        val position = player.currentPosition
        val duration = player.duration.takeIf { it != C.TIME_UNSET } ?: 0L
        if (position < MIN_SAVED_MS || (duration > 0 && position > duration * FINISHED_FRACTION)) return
        saving.launch {
            repository.updateContinueWatching(
                imdbId = current.imdbId, title = current.title, poster = poster,
                year = current.year.takeIf { it > 0 }?.toString().orEmpty(), type = if (current.isSeries) "series" else "movie",
                season = current.season, episode = current.episode, positionMs = position, durationMs = duration
            )
        }
    }

    // ---- Network ----

    private fun isOnline(): Boolean = connectivity.getNetworkCapabilities(connectivity.activeNetwork)
        ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

    private suspend fun awaitOnline() = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { trySend(Unit) }
        }
        connectivity.registerDefaultNetworkCallback(callback)
        awaitClose { connectivity.unregisterNetworkCallback(callback) }
    }.first()

    private fun cancelJobs() = listOf(loadJob, watchdog, recoveryJob, stabilityJob, nextJob).forEach { it?.cancel() }

    override fun onCleared() {
        savePosition()
        player.removeListener(this)
        player.release()
    }

    private companion object {
        const val STARTUP_TIMEOUT_MS = 25_000L
        const val STALL_TIMEOUT_MS = 20_000L
        const val STABLE_AFTER_MS = 30_000L
        const val MIN_SAVED_MS = 15_000L
        const val FINISHED_FRACTION = 0.95
        const val COUNTDOWN_SECONDS = 10
    }
}
