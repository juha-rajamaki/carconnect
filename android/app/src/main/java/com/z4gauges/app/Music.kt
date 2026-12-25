package com.z4gauges.app

import android.content.Context
import android.media.AudioManager
import android.view.KeyEvent

/**
 * Controls whatever plays on this device, the same way as the buttons on a headset. This needs no permission.
 * The song's name would need notification access, and Google Play Protect blocks installing an app file that asks for it.
 */
class Music(app: Context) {
    private val audio = app.getSystemService(AudioManager::class.java)

    fun previous() = press(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
    fun next() = press(KeyEvent.KEYCODE_MEDIA_NEXT)
    fun playOrPause() = press(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)

    private fun press(key: Int) {
        for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) audio.dispatchMediaKeyEvent(KeyEvent(action, key))
    }
}
