package com.example.audio

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.util.Log
import com.example.data.model.EqualizerState

class SoundAmplifierController {

    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null

    private var currentSessionId: Int = 0

    fun attachToSession(audioSessionId: Int, initialState: EqualizerState) {
        if (audioSessionId == 0) return
        if (currentSessionId == audioSessionId && equalizer != null) return

        release()
        currentSessionId = audioSessionId

        try {
            // Loudness Enhancer (Amplifier boost beyond 100%)
            loudnessEnhancer = LoudnessEnhancer(audioSessionId).apply {
                setTargetGain(initialState.masterGainMb)
                enabled = initialState.isEnabled
            }
        } catch (e: Exception) {
            Log.w("SoundAmplifier", "LoudnessEnhancer not supported: ${e.message}")
        }

        try {
            // 5-band Graphic Equalizer
            equalizer = Equalizer(0, audioSessionId).apply {
                enabled = initialState.isEnabled
                val numberOfBands = numberOfBands.toInt()
                val minLevel = bandLevelRange[0]
                val maxLevel = bandLevelRange[1]

                for (i in 0 until minOf(numberOfBands, initialState.bandLevelsMb.size)) {
                    val clamped = initialState.bandLevelsMb[i].coerceIn(minLevel.toInt(), maxLevel.toInt()).toShort()
                    setBandLevel(i.toShort(), clamped)
                }
            }
        } catch (e: Exception) {
            Log.w("SoundAmplifier", "Equalizer not supported: ${e.message}")
        }

        try {
            // Bass Boost
            bassBoost = BassBoost(0, audioSessionId).apply {
                if (strengthSupported) {
                    setStrength(initialState.bassBoostStrength.toShort())
                }
                enabled = initialState.isEnabled
            }
        } catch (e: Exception) {
            Log.w("SoundAmplifier", "BassBoost not supported: ${e.message}")
        }

        try {
            // Virtualizer / Spatial Width
            virtualizer = Virtualizer(0, audioSessionId).apply {
                if (strengthSupported) {
                    setStrength(initialState.virtualizerStrength.toShort())
                }
                enabled = initialState.isEnabled
            }
        } catch (e: Exception) {
            Log.w("SoundAmplifier", "Virtualizer not supported: ${e.message}")
        }
    }

    fun applyState(state: EqualizerState) {
        try {
            loudnessEnhancer?.let {
                it.enabled = state.isEnabled
                it.setTargetGain(state.masterGainMb)
            }
            equalizer?.let { eq ->
                eq.enabled = state.isEnabled
                val minLevel = eq.bandLevelRange[0]
                val maxLevel = eq.bandLevelRange[1]
                val bands = eq.numberOfBands.toInt()
                for (i in 0 until minOf(bands, state.bandLevelsMb.size)) {
                    val clamped = state.bandLevelsMb[i].coerceIn(minLevel.toInt(), maxLevel.toInt()).toShort()
                    eq.setBandLevel(i.toShort(), clamped)
                }
            }
            bassBoost?.let {
                it.enabled = state.isEnabled
                if (it.strengthSupported) {
                    it.setStrength(state.bassBoostStrength.toShort())
                }
            }
            virtualizer?.let {
                it.enabled = state.isEnabled
                if (it.strengthSupported) {
                    it.setStrength(state.virtualizerStrength.toShort())
                }
            }
        } catch (e: Exception) {
            Log.e("SoundAmplifier", "Error applying sound fx state: ${e.message}")
        }
    }

    fun release() {
        try {
            loudnessEnhancer?.release()
        } catch (_: Exception) {}
        loudnessEnhancer = null

        try {
            equalizer?.release()
        } catch (_: Exception) {}
        equalizer = null

        try {
            bassBoost?.release()
        } catch (_: Exception) {}
        bassBoost = null

        try {
            virtualizer?.release()
        } catch (_: Exception) {}
        virtualizer = null

        currentSessionId = 0
    }
}
