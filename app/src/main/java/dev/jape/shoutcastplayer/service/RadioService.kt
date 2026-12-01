package dev.jape.shoutcastplayer.service

import android.content.Intent
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import dev.jape.shoutcastplayer.R
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class RadioService : MediaSessionService() {

    @Inject
    lateinit var audioAttributes: AudioAttributes

    // Owned by this service: created in onCreate, released in onDestroy. It must NOT be a
    // Hilt singleton, otherwise a recreated service would get an already-released player.
    private var player: ExoPlayer? = null

    private var mediaSession: MediaSession? = null
    private var notificationProvider: DefaultMediaNotificationProvider? = null

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        val provider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(RADIO_CHANNEL_ID)
            .setChannelName(R.string.radio_channel_name)
            .build()
        notificationProvider = provider
        setMediaNotificationProvider(provider)

        super.onCreate()

        val exoPlayer = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
        player = exoPlayer
        mediaSession = MediaSession.Builder(this, exoPlayer).build()

        Log.d("SHOUTCAST", "RadioService onCreate: session+provider ready (channel=$RADIO_CHANNEL_ID)")
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val current = mediaSession?.player ?: return
        if (!current.playWhenReady || current.mediaItemCount == 0) {
            Log.d("SHOUTCAST", "RadioService onTaskRemoved: not playing, stopping self")
            stopSelf()
        } else {
            Log.d("SHOUTCAST", "RadioService onTaskRemoved: playing, staying alive")
        }
    }

    override fun onDestroy() {
        Log.d("SHOUTCAST", "RadioService onDestroy")
        stopForeground(STOP_FOREGROUND_REMOVE)
        mediaSession?.run {
            release()
            mediaSession = null
        }
        notificationProvider = null
        player?.release()
        player = null
        super.onDestroy()
    }

    companion object {
        const val RADIO_CHANNEL_ID = "shoutcast_playback"
    }
}
