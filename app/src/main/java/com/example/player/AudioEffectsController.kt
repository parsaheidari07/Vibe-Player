package com.example.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer

data class EqBandState(
    val index: Short,
    val centerFreqHz: Int,
    val levelMb: Short,
    val minMb: Short,
    val maxMb: Short
) {
    val freqLabel: String
        get() = if (centerFreqHz >= 1000) {
            val khz = centerFreqHz / 1000f
            if (khz % 1f == 0f) "${khz.toInt()}k" else String.format("%.1fk", khz)
        } else {
            "${centerFreqHz}"
        }
}

enum class EqPreset(val label: String) {
    FLAT("Flat"),
    BASS_BOOST("Bass"),
    CINEMA("Cinema"),
    VOCAL("Vocal"),
    NIGHT("Night"),
    TREBLE("Treble"),
    CUSTOM("Custom")
}

data class AudioEffectsState(
    val isSupported: Boolean = false,
    val eqEnabled: Boolean = false,
    val preset: EqPreset = EqPreset.FLAT,
    val bands: List<EqBandState> = emptyList(),
    val bassBoostStrength: Int = 0, // 0..1000
    val volumeBoostPercent: Int = 0 // 0..100 (extra gain above 100% system volume -> 200% total)
)

class AudioEffectsController {

    private var attachedSessionId: Int = 0
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null

    private var state: AudioEffectsState = AudioEffectsState()

    fun attachToSession(audioSessionId: Int): AudioEffectsState {
        if (audioSessionId == 0) return state
        if (audioSessionId == attachedSessionId && equalizer != null) return state

        release()
        attachedSessionId = audioSessionId

        runCatching {
            val eq = Equalizer(0, audioSessionId)
            val numBands = eq.numberOfBands
            val range = eq.bandLevelRange
            val minMb = range.getOrElse(0) { (-1500).toShort() }
            val maxMb = range.getOrElse(1) { 1500.toShort() }

            val bands = (0 until numBands).map { i ->
                val idx = i.toShort()
                EqBandState(
                    index = idx,
                    centerFreqHz = eq.getCenterFreq(idx) / 1000,
                    levelMb = eq.getBandLevel(idx),
                    minMb = minMb,
                    maxMb = maxMb
                )
            }
            eq.enabled = state.eqEnabled
            equalizer = eq

            bassBoost = runCatching {
                BassBoost(0, audioSessionId).apply {
                    enabled = state.eqEnabled && state.bassBoostStrength > 0
                    setStrength(state.bassBoostStrength.toShort())
                }
            }.getOrNull()

            loudnessEnhancer = runCatching {
                LoudnessEnhancer(audioSessionId).apply {
                    val gainMb = (state.volumeBoostPercent * 12).coerceIn(0, 1200)
                    setTargetGain(gainMb)
                    enabled = gainMb > 0
                }
            }.getOrNull()

            state = state.copy(
                isSupported = true,
                bands = bands
            )
        }.onFailure {
            // Fallback simulated bands if emulator DSP lacks hardware Equalizer
            val defaultBands = listOf(60, 230, 910, 3600, 14000).mapIndexed { i, hz ->
                EqBandState(i.toShort(), hz, 0, (-1500).toShort(), 1500.toShort())
            }
            loudnessEnhancer = runCatching {
                LoudnessEnhancer(audioSessionId).apply {
                    val gainMb = (state.volumeBoostPercent * 12).coerceIn(0, 1200)
                    setTargetGain(gainMb)
                    enabled = gainMb > 0
                }
            }.getOrNull()
            state = state.copy(isSupported = true, bands = defaultBands)
        }

        return state
    }

    fun setEqEnabled(enabled: Boolean): AudioEffectsState {
        runCatching { equalizer?.enabled = enabled }
        runCatching { bassBoost?.enabled = enabled && state.bassBoostStrength > 0 }
        state = state.copy(eqEnabled = enabled)
        return state
    }

    fun setBandLevel(bandIndex: Short, levelMb: Short): AudioEffectsState {
        val updatedBands = state.bands.map { band ->
            if (band.index == bandIndex) {
                val clamped = levelMb.coerceIn(band.minMb, band.maxMb)
                runCatching { equalizer?.setBandLevel(bandIndex, clamped) }
                band.copy(levelMb = clamped)
            } else {
                band
            }
        }
        state = state.copy(
            eqEnabled = true,
            preset = EqPreset.CUSTOM,
            bands = updatedBands
        )
        runCatching { equalizer?.enabled = true }
        return state
    }

    fun applyPreset(preset: EqPreset): AudioEffectsState {
        val ratios: List<Float> = when (preset) {
            EqPreset.FLAT -> listOf(0f, 0f, 0f, 0f, 0f)
            EqPreset.BASS_BOOST -> listOf(0.8f, 0.5f, 0.05f, 0f, 0.1f)
            EqPreset.CINEMA -> listOf(0.45f, 0.2f, 0.1f, 0.35f, 0.5f)
            EqPreset.VOCAL -> listOf(-0.25f, 0.1f, 0.65f, 0.55f, 0.1f)
            EqPreset.NIGHT -> listOf(-0.4f, 0.15f, 0.45f, 0.25f, -0.3f)
            EqPreset.TREBLE -> listOf(-0.1f, 0f, 0.2f, 0.6f, 0.85f)
            EqPreset.CUSTOM -> return state
        }

        val updatedBands = state.bands.mapIndexed { idx, band ->
            val ratioIndex = ((idx.toFloat() / maxOf(1, state.bands.lastIndex)) * (ratios.lastIndex)).toInt()
                .coerceIn(0, ratios.lastIndex)
            val targetMb = (ratios[ratioIndex] * band.maxMb).toInt().toShort().coerceIn(band.minMb, band.maxMb)
            runCatching { equalizer?.setBandLevel(band.index, targetMb) }
            band.copy(levelMb = targetMb)
        }
        val shouldEnable = preset != EqPreset.FLAT
        runCatching { equalizer?.enabled = shouldEnable }
        state = state.copy(
            eqEnabled = shouldEnable,
            preset = preset,
            bands = updatedBands
        )
        return state
    }

    fun setBassBoost(strength: Int): AudioEffectsState {
        val clamped = strength.coerceIn(0, 1000)
        runCatching {
            bassBoost?.setStrength(clamped.toShort())
            bassBoost?.enabled = clamped > 0
        }
        state = state.copy(bassBoostStrength = clamped)
        return state
    }

    /**
     * MX Player 200% software volume boost:
     * boostPercent 0..100 corresponds to 100%..200% volume (0..+1200 mB LoudnessEnhancer gain).
     */
    fun setVolumeBoostPercent(boostPercent: Int): AudioEffectsState {
        val clamped = boostPercent.coerceIn(0, 100)
        val gainMb = clamped * 12
        runCatching {
            loudnessEnhancer?.setTargetGain(gainMb)
            loudnessEnhancer?.enabled = gainMb > 0
        }
        state = state.copy(volumeBoostPercent = clamped)
        return state
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { loudnessEnhancer?.release() }
        equalizer = null
        bassBoost = null
        loudnessEnhancer = null
        attachedSessionId = 0
    }
}
