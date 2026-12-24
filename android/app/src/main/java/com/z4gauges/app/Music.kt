package com.z4gauges.app

import android.content.ComponentName
import android.content.Context
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.service.notification.NotificationListenerService
import android.view.KeyEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Android shows the playing song only to apps with notification access. This service exists for that permission
 * alone: it reads nothing, and the manifest asks Android not to send it any notifications.
 */
class SongAccess : NotificationListenerService() {
    /** Android 10 and 11 do not know the manifest setting, so there the service disconnects itself. The permission stays. */
    override fun onListenerConnected() { if (Build.VERSION.SDK_INT < 31) requestUnbind() }
}

/** Controls whatever plays on this device. The buttons need no permission; the song's name needs [SongAccess]. */
class Music(private val app: Context) {
    private val sessions = app.getSystemService(MediaSessionManager::class.java)
    private val audio = app.getSystemService(AudioManager::class.java)
    private val access = ComponentName(app, SongAccess::class.java)
    private var players = emptyList<MediaController>()
    private var player: MediaController? = null
    private var watching = false

    /** False until the user lets the app see the song. */
    var allowed by mutableStateOf(false)
        private set
    var song by mutableStateOf<String?>(null)
        private set
    var artist by mutableStateOf<String?>(null)
        private set
    var playing by mutableStateOf(false)
        private set

    private val changes = MediaSessionManager.OnActiveSessionsChangedListener { pick(it.orEmpty()) }
    private val news = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = show()
        override fun onPlaybackStateChanged(state: PlaybackState?) = show()
        override fun onSessionDestroyed() = refresh()
    }

    /** Call when the app comes to the front, also after the user has been in Android's settings. */
    fun start() {
        try {
            pick(sessions.getActiveSessions(access))
            if (!watching) { sessions.addOnActiveSessionsChangedListener(changes, access); watching = true }
            allowed = true
        } catch (_: SecurityException) { stop(); allowed = false }
    }

    fun stop() {
        if (watching) { sessions.removeOnActiveSessionsChangedListener(changes); watching = false }
        pick(emptyList())
    }

    private fun refresh() = try { pick(sessions.getActiveSessions(access)) } catch (_: SecurityException) { stop(); allowed = false }

    private fun pick(all: List<MediaController>) {
        players.forEach { it.unregisterCallback(news) }
        players = all
        players.forEach { it.registerCallback(news) }
        player = null
        show()
    }

    /** Follows the player that plays. When none does, stays with the one that played last. */
    private fun choose() {
        fun MediaController.plays() = playbackState?.state == PlaybackState.STATE_PLAYING
        if (player?.plays() != true) player = players.firstOrNull { it.plays() } ?: player ?: players.firstOrNull()
    }

    private fun show() {
        choose()
        val data = player?.metadata
        song = data?.getString(MediaMetadata.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }
        artist = data?.getString(MediaMetadata.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }
        playing = player?.playbackState?.state == PlaybackState.STATE_PLAYING
    }

    fun previous() { player?.transportControls?.skipToPrevious() ?: press(KeyEvent.KEYCODE_MEDIA_PREVIOUS) }
    fun next() { player?.transportControls?.skipToNext() ?: press(KeyEvent.KEYCODE_MEDIA_NEXT) }
    fun playOrPause() {
        val controls = player?.transportControls ?: return press(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        if (playing) controls.pause() else controls.play()
    }

    /** The same as a button on a headset. */
    private fun press(key: Int) {
        for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) audio.dispatchMediaKeyEvent(KeyEvent(action, key))
    }
}
