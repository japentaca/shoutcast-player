package dev.jape.shoutcastplayer.ui.viewmodel

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import dev.jape.shoutcastplayer.R
import dev.jape.shoutcastplayer.data.db.FavoriteStation
import dev.jape.shoutcastplayer.data.model.StationDto
import dev.jape.shoutcastplayer.data.prefs.LastPlayedStore
import dev.jape.shoutcastplayer.data.repository.RadioRepository
import dev.jape.shoutcastplayer.service.PlayerSessionManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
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

data class SnackbarMessage(
    @StringRes val textRes: Int,
    val args: List<String> = emptyList(),
    @StringRes val actionLabelRes: Int? = null,
    val onAction: (() -> Unit)? = null
)

@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val sessionManager: PlayerSessionManager,
    private val repository: RadioRepository,
    private val lastPlayedStore: LastPlayedStore,
    @ApplicationContext private val appContext: Context
) : ViewModel() {

    val currentStation: StateFlow<StationDto?> = sessionManager.currentStation
    val isPlaying: StateFlow<Boolean> = sessionManager.isPlaying
    val isReady: StateFlow<Boolean> = sessionManager.isReady
    val metadata: StateFlow<String?> = sessionManager.metadata

    private val _playbackUiState = MutableStateFlow<PlaybackUiState>(PlaybackUiState.Idle)
    val playbackUiState: StateFlow<PlaybackUiState> = _playbackUiState.asStateFlow()

    private val _isRestoringLastPlayed = MutableStateFlow(false)
    val isRestoringLastPlayed: StateFlow<Boolean> = _isRestoringLastPlayed.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<SnackbarMessage>(extraBufferCapacity = 4)
    val snackbarMessages: SharedFlow<SnackbarMessage> = _snackbarMessages.asSharedFlow()

    private val _isCurrentBlacklisted = MutableStateFlow(false)
    val isCurrentBlacklisted: StateFlow<Boolean> = _isCurrentBlacklisted.asStateFlow()

    val blacklistedUuids: StateFlow<Set<String>> = repository.observeBlacklistedUuids()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    private var lastPlaybackError: PlaybackException? = null
    private var pendingAutoBlacklist: Job? = null
    private var lastPlayedForError: StationDto? = null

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
            sessionManager.playerError.collect { error ->
                if (error == null) return@collect
                if (error === lastPlaybackError) return@collect
                lastPlaybackError = error
                handlePlaybackError(error)
            }
        }
        viewModelScope.launch {
            combine(
                currentStation,
                repository.observeBlacklistedUuids()
            ) { station, blacklisted -> station != null && station.stationUuid in blacklisted }
                .collect { _isCurrentBlacklisted.value = it }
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
            if (repository.isBlacklisted(uuid)) {
                Log.w("SHOUTCAST", "PlayerViewModel: last played uuid=$uuid is blacklisted, clearing")
                lastPlayedStore.clear()
                return
            }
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

    private enum class ErrorCategory { NETWORK, HARD }

    private fun categorizeError(error: PlaybackException): ErrorCategory {
        val code = error.errorCodeName
        val detail = error.cause?.message ?: error.message ?: ""
        return when {
            code == "ERROR_CODE_TIMEOUT" -> ErrorCategory.NETWORK
            code.startsWith("ERROR_CODE_IO_") -> ErrorCategory.NETWORK
            code.startsWith("ERROR_CODE_NETWORK_") -> ErrorCategory.NETWORK
            code == "ERROR_CODE_CONNECTIVITY" -> ErrorCategory.NETWORK
            error.cause is java.net.UnknownHostException -> ErrorCategory.NETWORK
            error.cause is java.net.ConnectException -> ErrorCategory.NETWORK
            error.cause is java.net.SocketTimeoutException -> ErrorCategory.NETWORK
            detail.contains("Unable to connect", ignoreCase = true) -> ErrorCategory.NETWORK
            detail.contains("Failed to connect", ignoreCase = true) -> ErrorCategory.NETWORK
            else -> ErrorCategory.HARD
        }
    }

    private fun handlePlaybackError(error: PlaybackException) {
        val station = sessionManager.currentStation.value ?: return
        val category = categorizeError(error)
        if (category == ErrorCategory.NETWORK) {
            Log.d("SHOUTCAST", "PlayerViewModel: network error on station=${station.name}, not blacklisting")
            return
        }
        if (!isOnline()) {
            Log.d("SHOUTCAST", "PlayerViewModel: hard error but offline, not blacklisting station=${station.name}")
            return
        }
        lastPlayedForError = station
        pendingAutoBlacklist?.cancel()
        pendingAutoBlacklist = viewModelScope.launch {
            delay(AUTO_BLACKLIST_DEBOUNCE_MS)
            autoBlacklist(station, error.errorCodeName)
        }
    }

    private suspend fun autoBlacklist(station: StationDto, errorCode: String) {
        val wasBlacklisted = repository.isBlacklisted(station.stationUuid)
        repository.addToBlacklist(station, errorCode)
        lastPlayedStore.clear()
        Log.d("SHOUTCAST", "PlayerViewModel: auto-blacklisted station=${station.name} wasAlreadyBlacklisted=$wasBlacklisted")
        _snackbarMessages.tryEmit(
            SnackbarMessage(
                textRes = R.string.blacklist_snackbar_added,
                actionLabelRes = R.string.blacklist_snackbar_undo,
                onAction = { viewModelScope.launch { repository.removeFromBlacklist(station.stationUuid) } }
            )
        )
    }

    fun playStation(station: StationDto) {
        viewModelScope.launch {
            if (repository.isBlacklisted(station.stationUuid)) {
                Log.w("SHOUTCAST", "PlayerViewModel: playStation blocked, station=${station.name} is blacklisted")
                _snackbarMessages.tryEmit(SnackbarMessage(textRes = R.string.blacklist_snackbar_blocked_playback))
                return@launch
            }
            lastPlayedForError = station
            lastPlayedStore.setLastPlayed(station.stationUuid)
        }
        sessionManager.playStation(station)
    }

    fun playFavorite(uuid: String) {
        viewModelScope.launch {
            if (repository.isBlacklisted(uuid)) {
                Log.w("SHOUTCAST", "PlayerViewModel: playFavorite blocked, uuid=$uuid is blacklisted")
                _snackbarMessages.tryEmit(SnackbarMessage(textRes = R.string.blacklist_snackbar_blocked_playback))
                return@launch
            }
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
            lastPlayedForError = station
            lastPlayedStore.setLastPlayed(station.stationUuid)
            sessionManager.playStation(station)
        }
    }

    fun addToBlacklist(station: StationDto) {
        viewModelScope.launch {
            repository.addToBlacklist(station, errorCode = null)
            Log.d("SHOUTCAST", "PlayerViewModel: manually blacklisted station=${station.name}")
            _snackbarMessages.tryEmit(
                SnackbarMessage(
                    textRes = R.string.blacklist_snackbar_added,
                    actionLabelRes = R.string.blacklist_snackbar_undo,
                    onAction = { viewModelScope.launch { repository.removeFromBlacklist(station.stationUuid) } }
                )
            )
        }
    }

    fun removeFromBlacklist(uuid: String) {
        viewModelScope.launch {
            repository.removeFromBlacklist(uuid)
            Log.d("SHOUTCAST", "PlayerViewModel: manually unblacklisted uuid=$uuid")
            _snackbarMessages.tryEmit(SnackbarMessage(textRes = R.string.blacklist_snackbar_removed))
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

    private fun isOnline(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private companion object {
        const val AUTO_BLACKLIST_DEBOUNCE_MS = 1500L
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
