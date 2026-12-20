package com.rafa.audiodsp

import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class DspEngineState(
    val isEnabled: Boolean = false,
    val backendLabel: String = "Belum aktif",
    val lastApplyError: String? = null,
)

class DspAudioEngine {
    private var dynamics: DynamicsProcessing? = null
    private var equalizer: Equalizer? = null
    private var bass: BassBoost? = null
    private var loudness: LoudnessEnhancer? = null
    private var lastProfile: AudioProfile? = null

    private val _state = MutableStateFlow(DspEngineState())
    val state: StateFlow<DspEngineState> = _state.asStateFlow()

    val isEnabled: Boolean
        get() = _state.value.isEnabled
    val backendLabel: String
        get() = _state.value.backendLabel
    val lastApplyError: String?
        get() = _state.value.lastApplyError

    @Synchronized
    fun initialize(force: Boolean = false): Boolean {
        if (!force && (dynamics != null || equalizer != null)) {
            return true
        }
        releaseEffects()
        _state.update { it.copy(lastApplyError = null) }
        val initialized = try {
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                CHANNEL_COUNT,
                true, // Pre-EQ: 10-band EQ + Bass Boost before limiter
                BAND_COUNT,
                false, // MBC disabled until user-configurable bands are added
                0,
                false, // Post-EQ disabled to prevent double-EQ gain stacking
                0,
                true, // Limiter enabled to prevent clipping
            ).build()
            dynamics = DynamicsProcessing(0, 0, config).also { it.enabled = isEnabled }
            _state.update { it.copy(backendLabel = "DynamicsProcessing · Pre-EQ · Bass · Limiter") }
            true
        } catch (_: Exception) {
            initializeFallback()
        } catch (_: LinkageError) {
            initializeFallback()
        }
        if (initialized) {
            lastProfile?.let(::applyProfileInternal)
        }
        return initialized
    }

    private fun initializeFallback(): Boolean {
        releaseEffects()
        _state.update { it.copy(lastApplyError = null) }
        return try {
            equalizer = Equalizer(0, 0)
            bass = BassBoost(0, 0)
            loudness = LoudnessEnhancer(0)
            setEffectsEnabled(isEnabled)
            _state.update { it.copy(backendLabel = "Equalizer · BassBoost · LoudnessEnhancer (fallback)") }
            true
        } catch (_: Exception) {
            releaseEffects()
            _state.update { it.copy(backendLabel = "Audio effects unavailable on this device") }
            false
        } catch (_: LinkageError) {
            releaseEffects()
            _state.update { it.copy(backendLabel = "Audio effects unavailable on this device") }
            false
        }
    }

    @Synchronized
    fun setEnabled(enabled: Boolean) {
        _state.update { it.copy(isEnabled = enabled) }
        setEffectsEnabled(enabled)
    }

    @Synchronized
    fun applyProfile(profile: AudioProfile) {
        lastProfile = profile
        if (dynamics == null && equalizer == null) {
            if (!initialize()) return
        }
        applyProfileInternal(profile)
    }

    private fun applyProfileInternal(profile: AudioProfile) {
        var firstError: String? = null
        fun recordError(stage: String, error: Throwable) {
            if (firstError == null) firstError = stage
            Log.e("DspAudioEngine", "Failed to apply $stage", error)
        }

        val bassRatio = profile.bassBoost.coerceIn(0, 1000) / 1000f
        val safeBands = profile.eqBands.take(BAND_COUNT)

        dynamics?.let { effect ->
            safeBands.forEachIndexed { index, gain ->
                val cutoff = EQ_UPPER_CUTOFFS_HZ[index]
                val bassExtraDb = when (index) {
                    0 -> 6.0f * bassRatio
                    1 -> 4.5f * bassRatio
                    2 -> 2.5f * bassRatio
                    else -> 0f
                }
                val combinedGain = (gain + bassExtraDb).coerceIn(-12f, 15f)
                for (channel in 0 until CHANNEL_COUNT) {
                    runCatching {
                        effect.setPreEqBandByChannelIndex(
                            channel,
                            index,
                            DynamicsProcessing.EqBand(true, cutoff, combinedGain),
                        )
                    }.onFailure { recordError("EQ ch$channel band $index", it) }
                }
            }
            for (channel in 0 until CHANNEL_COUNT) {
                runCatching {
                    effect.setInputGainbyChannel(channel, profile.preAmpGain.coerceIn(-12f, 12f))
                    val limiter = effect.getLimiterByChannelIndex(channel)
                    limiter.setEnabled(true)
                    limiter.setThreshold(profile.limiterThreshold.coerceIn(-24f, 0f))
                    effect.setLimiterByChannelIndex(channel, limiter)
                }.onFailure { recordError("Limiter/preamp ch$channel", it) }
            }
        }

        equalizer?.let { eq ->
            runCatching {
                val range = eq.bandLevelRange
                safeBands.forEachIndexed { index, gain ->
                    val band = eq.getBand((CENTER_FREQUENCIES_HZ[index] * 1000f).toInt())
                    eq.setBandLevel(
                        band,
                        (gain * 100).toInt().coerceIn(range[0].toInt(), range[1].toInt()).toShort(),
                    )
                }
            }.onFailure { recordError("Fallback Equalizer", it) }
        }
        runCatching {
            bass?.setStrength(profile.bassBoost.coerceIn(0, 1000).toShort())
        }.onFailure { recordError("BassBoost", it) }
        runCatching {
            loudness?.setTargetGain((profile.preAmpGain * 100).toInt().coerceIn(-1200, 1200))
        }.onFailure { recordError("Loudness", it) }

        _state.update { it.copy(lastApplyError = firstError) }
    }

    private fun setEffectsEnabled(enabled: Boolean) {
        runCatching { dynamics?.enabled = enabled }
        runCatching { equalizer?.enabled = enabled }
        runCatching { bass?.enabled = enabled }
        runCatching { loudness?.enabled = enabled }
    }

    @Synchronized
    fun release() = releaseEffects()

    private fun releaseEffects() {
        runCatching { dynamics?.release() }
        runCatching { equalizer?.release() }
        runCatching { bass?.release() }
        runCatching { loudness?.release() }
        dynamics = null
        equalizer = null
        bass = null
        loudness = null
    }

    companion object {
        private const val CHANNEL_COUNT = 2
        private const val BAND_COUNT = 10
        // Geometric midpoint upper cutoffs for octave centers 31..16k Hz (DynamicsProcessing.EqBand uses upper cutoff).
        private val EQ_UPPER_CUTOFFS_HZ = floatArrayOf(
            44f, 88f, 177f, 355f, 710f, 1_420f, 2_840f, 5_680f, 11_360f, 20_000f,
        )
        // Center frequencies for fallback android.media.audiofx.Equalizer.
        private val CENTER_FREQUENCIES_HZ = floatArrayOf(
            31f, 62f, 125f, 250f, 500f, 1_000f, 2_000f, 4_000f, 8_000f, 16_000f,
        )
    }
}
