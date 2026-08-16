package dev.jape.shoutcastplayer.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.jape.shoutcastplayer.data.db.BlacklistedStation
import dev.jape.shoutcastplayer.data.model.StationDto
import dev.jape.shoutcastplayer.data.repository.RadioRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class BlacklistViewModel @Inject constructor(
    private val repository: RadioRepository
) : ViewModel() {

    val blacklisted: StateFlow<List<BlacklistedStation>> = repository.observeAllBlacklisted()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _snackbarMessages = MutableSharedFlow<SnackbarMessage>(extraBufferCapacity = 4)
    val snackbarMessages: SharedFlow<SnackbarMessage> = _snackbarMessages.asSharedFlow()

    fun retry(uuid: String) {
        viewModelScope.launch {
            val result = repository.getStationByUuid(uuid)
            val station = result.getOrNull()
            if (station != null) {
                repository.removeFromBlacklist(uuid)
                _snackbarMessages.tryEmit(SnackbarMessage(textRes = dev.jape.shoutcastplayer.R.string.blacklist_snackbar_removed))
            } else {
                _snackbarMessages.tryEmit(SnackbarMessage(textRes = dev.jape.shoutcastplayer.R.string.blacklist_snackbar_retry_failed))
            }
        }
    }

    fun remove(uuid: String) {
        viewModelScope.launch {
            repository.removeFromBlacklist(uuid)
            _snackbarMessages.tryEmit(SnackbarMessage(textRes = dev.jape.shoutcastplayer.R.string.blacklist_snackbar_removed))
        }
    }

    fun addToBlacklist(station: StationDto) {
        viewModelScope.launch {
            repository.addToBlacklist(station, errorCode = null)
            _snackbarMessages.tryEmit(
                SnackbarMessage(
                    textRes = dev.jape.shoutcastplayer.R.string.blacklist_snackbar_added,
                    actionLabelRes = dev.jape.shoutcastplayer.R.string.blacklist_snackbar_undo,
                    onAction = { viewModelScope.launch { repository.removeFromBlacklist(station.stationUuid) } }
                )
            )
        }
    }
}
