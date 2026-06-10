package com.example.shoutcastplayer.ui.viewmodel

import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import com.example.shoutcastplayer.R
import com.example.shoutcastplayer.data.db.FavoriteStation
import com.example.shoutcastplayer.data.model.StationDto
import com.example.shoutcastplayer.data.prefs.LastPlayedStore
import com.example.shoutcastplayer.data.repository.RadioRepository
import com.example.shoutcastplayer.service.PlayerSessionManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed class PlaybackUiState {
    data object Idle : PlaybackUiState()
    data object Connecting : PlaybackUiState()
    data object Buffering : PlaybackUiState()
    data object Playing : PlaybackUiState()
    data object Paused : PlaybackUiState()
    data object Ended : PlaybackUiState()
    data class Error(@StringRes val messageRes: Int) : PlaybackUiState()
}

@StringRes
fun PlaybackUiState.labelRes(): Int = when (this) {
    PlaybackUiState.Idle -> R.string.playback_idle
    PlaybackUiState.Connecting -> R.string.playback_connecting
    PlaybackUiState.Buffering -> R.string.playback_buffering
    PlaybackUiState.Playing -> R.string.playback_playing
    PlaybackUiState.Paused -> R.string.playback_paused
    PlaybackUiState.Ended -> R.string.playback_ended
    is PlaybackUiState.Error -> messageRes
}

@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val sessionManager: PlayerSessionManager,
    private val repository: RadioRepository,
    private val lastPlayedStore: LastPlayedStore
) : ViewModel() {

    val currentStation: StateFlow<StationDto?> = sessionManager.currentStation
    val isPlaying: StateFlow<Boolean> = sessionManager.isPlaying
    val isReady: StateFlow<Boolean> = sessionManager.isReady
    val metadata: StateFlow<String?> = sessionManager.metadata

    private val _playbackUiState = MutableStateFlow<PlaybackUiState>(PlaybackUiState.Idle)
    val playbackUiState: StateFlow<PlaybackUiState> = _playbackUiState.asStateFlow()

    private val _isRestoringLastPlayed = MutableStateFlow(false)
    val isRestoringLastPlayed: StateFlow<Boolean> = _isRestoringLastPlayed.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                sessionManager.playbackState,
                sessionManager.isPlaying,
                sessionManager.playerError
            ) { state, playing, error ->
                resolveUiState(state, playing, error)
            }.collect { resolved ->
                _playbackUiState.value = resolved
            }
        }
        viewModelScope.launch {
            combine(
                lastPlayedStore.lastPlayedStationUuidFlow,
                sessionManager.isReady
            ) { uuid, ready -> uuid to ready }
                .collect { (uuid, ready) ->
                    if (uuid == null) return@collect
                    if (!ready) return@collect
                    if (_isRestoringLastPlayed.value) return@collect
                    if (sessionManager.currentStation.value?.stationUuid == uuid) return@collect
                    restoreLastPlayed(uuid)
                }
        }
    }

    suspend fun restoreLastPlayedIfReady() {
        if (_isRestoringLastPlayed.value) return
        if (!sessionManager.isReady.value) return
        val uuid = lastPlayedStore.lastPlayedStationUuidFlow.first() ?: return
        if (sessionManager.currentStation.value?.stationUuid == uuid) return
        restoreLastPlayed(uuid)
    }

    private suspend fun restoreLastPlayed(uuid: String) {
        _isRestoringLastPlayed.value = true
        try {
            val result = repository.getStationByUuid(uuid)
            val station = result.getOrNull()
            if (station != null) {
                Log.d("SHOUTCAST", "PlayerViewModel: restoring last played uuid=$uuid name=${station.name}")
                sessionManager.prepareStationPaused(station)
            } else {
                Log.w("SHOUTCAST", "PlayerViewModel: last played uuid=$uuid not resolvable; clearing")
                lastPlayedStore.clear()
            }
        } finally {
            _isRestoringLastPlayed.value = false
        }
    }

    private fun resolveUiState(
        playbackState: Int,
        isPlaying: Boolean,
        error: PlaybackException?
    ): PlaybackUiState {
        if (error != null) return PlaybackUiState.Error(classifyError(error))
        return when (playbackState) {
            Player.STATE_BUFFERING -> PlaybackUiState.Buffering
            Player.STATE_ENDED -> PlaybackUiState.Ended
            Player.STATE_IDLE -> PlaybackUiState.Idle
            Player.STATE_READY -> if (isPlaying) PlaybackUiState.Playing else PlaybackUiState.Paused
            else -> PlaybackUiState.Idle
        }
    }

    private fun classifyError(error: PlaybackException): Int {
        val detail = error.cause?.message ?: error.message ?: ""
        return when {
            error.errorCodeName.startsWith("ERROR_CODE_PARSING_") -> R.string.playback_error_format
            error.errorCodeName == "ERROR_CODE_TIMEOUT" -> R.string.playback_error_timeout
            error.errorCodeName.startsWith("ERROR_CODE_IO_") -> R.string.playback_error_network
            detail.contains("Response code: 30", ignoreCase = false) ||
                detail.contains("CLEARTEXT", ignoreCase = true) -> R.string.playback_error_unreachable
            else -> R.string.playback_error_generic
        }
    }

    fun playStation(station: StationDto) {
        viewModelScope.launch {
            lastPlayedStore.setLastPlayed(station.stationUuid)
        }
        sessionManager.playStation(station)
    }

    fun playFavorite(uuid: String) {
        viewModelScope.launch {
            val favorite = repository.getFavorite(uuid) ?: run {
                Log.w("SHOUTCAST", "PlayerViewModel: playFavorite uuid=$uuid not in db")
                return@launch
            }
            val resolved = repository.getStationByUuid(uuid).getOrNull()
            val station = if (resolved != null) {
                Log.d("SHOUTCAST", "PlayerViewModel: playFavorite uuid=$uuid re-resolved via API name=${resolved.name}")
                resolved
            } else {
                Log.w("SHOUTCAST", "PlayerViewModel: playFavorite uuid=$uuid API failed; falling back to stored url")
                favorite.toStationDto()
            }
            lastPlayedStore.setLastPlayed(station.stationUuid)
            sessionManager.playStation(station)
        }
    }

    fun togglePlayPause() {
        sessionManager.togglePlayPause()
    }

    fun stop() {
        viewModelScope.launch {
            lastPlayedStore.clear()
        }
        sessionManager.stop()
    }
}

private fun FavoriteStation.toStationDto(): StationDto = StationDto(
    stationUuid = stationUuid,
    name = name,
    url = urlRaw.orEmpty(),
    urlResolved = url,
    homepage = homepage.orEmpty(),
    favicon = favicon.orEmpty(),
    tags = tags.orEmpty(),
    country = country.orEmpty(),
    countrycode = null,
    state = state.orEmpty(),
    language = language.orEmpty(),
    votes = 0,
    codec = codec.orEmpty(),
    bitrate = bitrate,
    lastCheckOk = if (lastCheckedOk == true) 1 else 0
)
