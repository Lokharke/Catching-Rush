package com.catchingrush

import android.media.AudioManager
import android.media.ToneGenerator

class SoundManager {

    private var toneGen: ToneGenerator? = try {
        ToneGenerator(AudioManager.STREAM_MUSIC, 85)
    } catch (_: RuntimeException) {
        null
    }

    // ONLY keep the catch sound
    fun playCatch() { toneGen?.startTone(ToneGenerator.TONE_PROP_ACK, 90) }

    // The rest are now empty, so they won't play any sound
    fun playWrong()    { }
    fun playMiss()     { }
    fun playLevelUp()  { }
    fun playGameOver() { }
    fun playFall()     { }
    fun playDodge()    { }

    fun release() {
        toneGen?.release()
        toneGen = null
    }
}