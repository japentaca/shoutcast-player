package com.example.shoutcastplayer.service

import android.content.ComponentName
import android.content.Context
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.shoutcastplayer.data.model.StationDto
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@OptIn(UnstableApi::class)
@Singleton
class PlayerSessionManager @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _playbackState = MutableStateFlow(Player.STATE_IDLE)
    val playbackState: StateFlow<Int> = _playbackState.asStateFlow()

    private val _playerError = MutableStateFlow<PlaybackException?>(null)
    val playerError: StateFlow<PlaybackException?> = _playerError.asStateFlow()

    private val _currentStation = MutableStateFlow<StationDto?>(null)
    val currentStation: StateFlow<StationDto?> = _currentStation.asStateFlow()

    private val _metadata = MutableStateFlow<String?>(null)
    val metadata: StateFlow<String?> = _metadata.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var pendingStation: StationDto? = null

    fun connect() {
        if (controllerFuture != null) return
        val token = SessionToken(context, ComponentName(context, RadioService::class.java))
        controllerFuture = MediaController.Builder(context, token).buildAsync()
        controllerFuture?.addListener({
            try {
                controller = controllerFuture?.get()
            } catch (e: Exception) {
                Log.e("SHOUTCAST", "PlayerSessionManager: failed to build MediaController", e)
                return@addListener
            }
            controller?.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _isPlaying.value = isPlaying
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    _playbackState.value = playbackState
                }

                override fun onPlayerError(error: PlaybackException) {
                    _playerError.value = error
                    Log.e(
                        "SHOUTCAST",
                        "PlayerSessionManager error code=${error.errorCodeName} station=${_currentStation.value?.name}",
                        error
                    )
                }

                override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                    val title = mediaMetadata.title?.toString()
                    val artist = mediaMetadata.artist?.toString()
                    _metadata.value = if (!artist.isNullOrBlank() && !title.isNullOrBlank()) {
                        "$artist - $title"
                    } else {
                        title ?: artist
                    }
                }
            })
            _isReady.value = true
            pendingStation?.let { queued ->
                Log.d("SHOUTCAST", "PlayerSessionManager: ready, playing queued station=${queued.name}")
                pendingStation = null
                startPlayback(queued)
            }
        }, MoreExecutors.directExecutor())
    }

    fun release() {
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        controller = null
        _isReady.value = false
        pendingStation = null
    }

    fun playStation(station: StationDto) {
        _currentStation.value = station
        _playerError.value = null
        val c = controller
        if (c == null) {
            Log.d("SHOUTCAST", "PlayerSessionManager: controller not ready, queueing station=${station.name}")
            pendingStation = station
            return
        }
        startPlayback(station)
    }

    fun prepareStationPaused(station: StationDto) {
        _currentStation.value = station
        _playerError.value = null
        val c = controller
        if (c == null) {
            Log.d("SHOUTCAST", "PlayerSessionManager: controller not ready, queueing prepare-only station=${station.name}")
            pendingStation = null
            return
        }
        val streamUrl = station.urlResolved.ifBlank { station.url }
        c.setMediaItem(androidx.media3.common.MediaItem.fromUri(streamUrl))
        c.prepare()
        c.playWhenReady = false
    }

    fun togglePlayPause() {
        val c = controller ?: return
        if (c.isPlaying) c.pause() else c.play()
    }

    fun stop() {
        controller?.stop()
        controller?.clearMediaItems()
        _currentStation.value = null
        _playerError.value = null
        pendingStation = null
    }

    private fun startPlayback(station: StationDto) {
        val c = controller ?: return
        val streamUrl = station.urlResolved.ifBlank { station.url }
        c.setMediaItem(androidx.media3.common.MediaItem.fromUri(streamUrl))
        c.prepare()
        c.play()
    }
}
