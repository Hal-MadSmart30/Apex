package com.example.ui

import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock

/**
 * Lightweight offline audio beep helper using Android's native ToneGenerator.
 * Enforces a cooldown interval so crossing near the speed limit never spams audio.
 */
class OverspeedAudioAlert(
    private val cooldownMs: Long = 3_500L,
) {
    private var toneGenerator: ToneGenerator? = null
    private var lastBeepElapsedMs: Long = 0L

    private fun ensureGenerator(): ToneGenerator? {
        if (toneGenerator != null) return toneGenerator
        return try {
            ToneGenerator(AudioManager.STREAM_NOTIFICATION, 48).also {
                toneGenerator = it
            }
        } catch (_: RuntimeException) {
            null
        }
    }

    fun triggerBeepIfAllowed() {
        val now = SystemClock.elapsedRealtime()
        if (lastBeepElapsedMs != 0L && now - lastBeepElapsedMs < cooldownMs) return
        lastBeepElapsedMs = now
        try {
            ensureGenerator()?.startTone(ToneGenerator.TONE_PROP_BEEP, 140)
        } catch (_: RuntimeException) {
            // Audio hardware unavailable or muted; ignore gracefully
        }
    }

    fun resetCooldown() {
        lastBeepElapsedMs = 0L
    }

    fun release() {
        try {
            toneGenerator?.release()
        } catch (_: RuntimeException) {
            // Safe cleanup
        }
        toneGenerator = null
    }
}
