package com.nowshowing.tv.ui.player

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nowshowing.tv.data.db.RecentItem
import com.nowshowing.tv.data.model.OmdbEpisode
import com.nowshowing.tv.data.repository.MediaRepository
import com.nowshowing.tv.domain.source.SourceRegistry
import com.nowshowing.tv.domain.source.VideoSource
import com.nowshowing.tv.playback.EpisodeStep
import com.nowshowing.tv.playback.nextEpisodeStep
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PlayerUiState(
    val advancingEpisode: Boolean = false,
    val episodeMessage: String? = null,
    val imdbId: String = "",
    val title: String = "",
    val poster: String = "",
    val year: String = "",
    val type: String = "movie",
    val season: Int = 1,
    val episode: Int = 1,
    val currentSource: VideoSource = SourceRegistry.SOURCES.first(),
    val webEmbedUrl: String? = null,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val showSeriesComplete: Boolean = false,
    val episodeTitle: String = "",
    val episodeList: List<OmdbEpisode> = emptyList(),
    val episodeListSeason: Int = 1,
    val totalSeasons: Int = 1,
    val episodesLoading: Boolean = false
)

class PlayerViewModel(application: Application, private val repository: MediaRepository) : AndroidViewModel(application) {
    constructor(application: Application) : this(application, MediaRepository(application))

    private var nextJob: Job? = null
    private var session = 0L
    private var historyJob: Job? = null
    private var initializeJob: Job? = null
    private var episodesJob: Job? = null

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    fun initialize(imdbId: String, season: Int, episode: Int, type: String) {
        initializeJob?.cancel()
        episodesJob?.cancel()
        nextJob?.cancel()
        session++
        if (type !in listOf("movie", "series") || !imdbId.matches(Regex("tt[0-9]+"))) {
            _uiState.value = PlayerUiState(isLoading = false,
                errorMessage = "This playback route is no longer available. Return to a movie or series.")
            return
        }
        _uiState.value = PlayerUiState(imdbId = imdbId, season = season, episode = episode, type = type)
        initializeJob = viewModelScope.launch {
            val detail = repository.getDetails(imdbId)
            val lastOpened = repository.getRecentlyOpened().firstOrNull { it.imdbID == imdbId }
            val titleName = detail?.title ?: lastOpened?.title ?: "NowShowing"
            val posterUrl = detail?.poster ?: lastOpened?.poster ?: ""
            val yearVal = detail?.year ?: lastOpened?.year ?: ""

            val preferredSource = SourceRegistry.getSourceForTitle(getApplication(), imdbId)

            _uiState.value = _uiState.value.copy(
                title = titleName,
                poster = posterUrl,
                year = yearVal,
                totalSeasons = detail?.totalSeasons?.toIntOrNull()?.coerceAtLeast(1) ?: season,
                currentSource = preferredSource
            )

            load(preferredSource)
            if (type == "series") loadEpisodes(season)
        }
    }

    private fun load(source: VideoSource) {
        session++
        nextJob?.cancel()
        val s = _uiState.value
        val url = SourceRegistry.buildVideoUrl(source, s.imdbId, s.season, s.episode, s.type == "series")
        _uiState.value = s.copy(
            currentSource = source, webEmbedUrl = url, isLoading = false,
            errorMessage = null,
            episodeMessage = null, advancingEpisode = false, showSeriesComplete = false
        )
        recordOpened(source)
    }

    private fun recordOpened(source: VideoSource) {
        val s = _uiState.value
        SourceRegistry.setSourceForTitle(getApplication(), s.imdbId, source)
        val previous = historyJob
        historyJob = viewModelScope.launch {
            previous?.join()
            repository.recordRecentlyOpened(RecentItem(
                imdbID = s.imdbId, title = s.title, poster = s.poster, year = s.year,
                type = s.type, season = s.season, episode = s.episode, sourceId = source.id
            ))
        }
    }

    fun selectSource(source: VideoSource) {
        if (source !in SourceRegistry.SOURCES || !_uiState.value.imdbId.matches(Regex("tt[0-9]+"))) return
        SourceRegistry.setPreferredSource(getApplication(), source.name)
        SourceRegistry.setSourceForTitle(getApplication(), _uiState.value.imdbId, source)
        load(source)
    }

    fun playNextSource() {
        val next = SourceRegistry.getNextSource(_uiState.value.currentSource)
        selectSource(next)
    }

    fun loadEpisodes(season: Int) {
        episodesJob?.cancel()
        _uiState.value = _uiState.value.copy(episodeListSeason = season, episodesLoading = true, episodeList = emptyList())
        val id = _uiState.value.imdbId
        episodesJob = viewModelScope.launch {
            val metadata = repository.getSeason(id, season)
            val episodes = metadata?.episodes.orEmpty()
            val s = _uiState.value
            if (s.imdbId != id || s.episodeListSeason != season || s.type != "series") return@launch
            _uiState.value = s.copy(
                episodeList = episodes, episodesLoading = false,
                totalSeasons = metadata?.totalSeasons?.toIntOrNull()?.coerceAtLeast(s.season) ?: s.totalSeasons,
                episodeTitle = if (s.season == season) episodes.firstOrNull { it.episode.toIntOrNull() == s.episode }?.title.orEmpty() else s.episodeTitle
            )
        }
    }

    fun playEpisode(season: Int, episode: Int) {
        if (_uiState.value.type != "series") return
        if (season < 1 || episode < 1) return
        val s = _uiState.value
        val title = if (s.episodeListSeason == season) s.episodeList.firstOrNull { it.episode.toIntOrNull() == episode }?.title.orEmpty() else ""
        _uiState.value = s.copy(season = season, episode = episode, episodeTitle = title)
        load(s.currentSource)
        if (s.episodeListSeason != season) loadEpisodes(season)
    }

    fun playNextEpisode() {
        if (nextJob?.isActive == true || _uiState.value.type != "series") return
        val snapshot = _uiState.value
        val expectedSession = session
        _uiState.value = snapshot.copy(advancingEpisode = true, episodeMessage = null)
        nextJob = viewModelScope.launch {
            val current = if (snapshot.episodeListSeason == snapshot.season && snapshot.episodeList.isNotEmpty())
                snapshot.episodeList else repository.getSeason(snapshot.imdbId, snapshot.season)?.episodes.orEmpty()
            var step = nextEpisodeStep(snapshot.season, snapshot.episode, snapshot.totalSeasons,
                current.mapNotNull { it.episode.toIntOrNull() })
            if (step is EpisodeStep.LoadSeason) {
                val season = step.season
                val next = repository.getSeason(snapshot.imdbId, season)?.episodes.orEmpty()
                    .mapNotNull { it.episode.toIntOrNull() }.filter { it > 0 }.minOrNull()
                step = if (next != null) EpisodeStep.Play(season, next) else EpisodeStep.Unavailable
            }
            if (session != expectedSession) return@launch
            _uiState.value = _uiState.value.copy(advancingEpisode = false)
            when (step) {
                is EpisodeStep.Play -> playEpisode(step.season, step.episode)
                EpisodeStep.Complete -> _uiState.value = _uiState.value.copy(showSeriesComplete = true)
                else -> _uiState.value = _uiState.value.copy(episodeMessage =
                    "Next episode metadata is unavailable. Retry the episode list or choose an episode manually.")
            }
        }
    }
}
