package dev.jape.shoutcastplayer.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.jape.shoutcastplayer.data.db.FavoriteStation
import dev.jape.shoutcastplayer.data.model.StationDto
import dev.jape.shoutcastplayer.data.repository.RadioRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class FavoritesViewModel @Inject constructor(
    private val repository: RadioRepository
) : ViewModel() {

    val favorites: StateFlow<List<FavoriteStation>> = repository.getAllFavorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun toggleFavorite(station: StationDto) {
        viewModelScope.launch {
            if (repository.isFavorite(station.stationUuid)) {
                repository.removeFavorite(station.stationUuid)
            } else {
                repository.addFavorite(station)
            }
        }
    }
}
