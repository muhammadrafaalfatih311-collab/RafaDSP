package com.rafa.audiodsp

import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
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

        val initialized = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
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
                dynamics = DynamicsProcessing(0, 0, config).also {
                    it.setEnabledAllChannelsTo(isEnabled)
                    it.enabled = isEnabled
                }
                _state.update { it.copy(backendLabel = "DynamicsProcessing · Pre-EQ · Bass · Limiter") }
                true
            } catch (error: Exception) {
                Log.w(TAG, "DynamicsProcessing unavailable, falling back", error)
                initializeFallback()
            } catch (error: LinkageError) {
                Log.w(TAG, "DynamicsProcessing linkage error, falling back", error)
                initializeFallback()
            }
        } else {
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
            val eq = Equalizer(0, 0)
            val bassBoost = BassBoost(0, 0)
            val loudnessEnhancer = LoudnessEnhancer(0)
            equalizer = eq
            bass = bassBoost
            loudness = loudnessEnhancer
            setEffectsEnabled(isEnabled)
            _state.update { it.copy(backendLabel = "Equalizer · BassBoost · LoudnessEnhancer (fallback)") }
            true
        } catch (error: Exception) {
            Log.w(TAG, "Fallback audio effects unavailable", error)
            releaseEffects()
            _state.update { it.copy(backendLabel = "Audio effects unavailable on this device") }
            false
        } catch (error: LinkageError) {
            Log.w(TAG, "Fallback audio effects linkage error", error)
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
        val sanitizedProfile = sanitizeProfile(profile)
        lastProfile = sanitizedProfile
        if (dynamics == null && equalizer == null) {
            if (!initialize()) return
        }
        applyProfileInternal(sanitizedProfile)
    }

    private fun applyProfileInternal(profile: AudioProfile) {
        var firstError: String? = null
        fun recordError(stage: String, error: Throwable) {
            if (firstError == null) firstError = stage
            Log.e(TAG, "Failed to apply $stage", error)
        }

        val bassRatio = profile.bassBoost.coerceIn(0, 1000) / 1000f
        val safeBands = profile.eqBands.take(BAND_COUNT)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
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
                        limiter.isEnabled = true
                        limiter.thresholdDb = profile.limiterThreshold.coerceIn(-24f, 0f)
                        effect.setLimiterByChannelIndex(channel, limiter)
                    }.onFailure { recordError("Limiter/preamp ch$channel", it) }
                }
            }
        }

        equalizer?.let { eq ->
            runCatching {
                val range = eq.bandLevelRange
                val minLevel = range[0].toInt()
                val maxLevel = range[1].toInt()
                safeBands.forEachIndexed { index, gain ->
                    val milliHz = (CENTER_FREQUENCIES_HZ[index] * 1000f).toInt()
                    val band = eq.getBand(milliHz)
                    if (band >= 0) {
                        val targetLevel = (gain * 100f).toInt().coerceIn(minLevel, maxLevel).toShort()
                        eq.setBandLevel(band, targetLevel)
                    }
                }
            }.onFailure { recordError("Fallback Equalizer", it) }
        }

        bass?.let { bassEffect ->
            runCatching {
                if (bassEffect.strengthSupported) {
                    bassEffect.setStrength(profile.bassBoost.coerceIn(0, 1000).toShort())
                }
            }.onFailure { recordError("BassBoost", it) }
        }

        loudness?.let { loudnessEffect ->
            runCatching {
                val gainMb = (profile.preAmpGain * 100f).toInt().coerceIn(-1200, 1200)
                loudnessEffect.setTargetGain(gainMb)
            }.onFailure { recordError("Loudness", it) }
        }

        _state.update { it.copy(lastApplyError = firstError) }
    }

    private fun sanitizeProfile(profile: AudioProfile): AudioProfile {
        val bands = MutableList(BAND_COUNT) { index ->
            val raw = profile.eqBands.getOrElse(index) { 0f }
            val finite = if (raw.isFinite()) raw else 0f
            finite.coerceIn(-12f, 12f)
        }
        val safeBass = profile.bassBoost.coerceIn(0, 1000)
        val rawLimiter = if (profile.limiterThreshold.isFinite()) profile.limiterThreshold else -1f
        val safeLimiter = rawLimiter.coerceIn(-24f, 0f)
        val rawPreAmp = if (profile.preAmpGain.isFinite()) profile.preAmpGain else 0f
        val safePreAmp = rawPreAmp.coerceIn(-12f, 12f)
        return profile.copy(
            eqBands = bands,
            bassBoost = safeBass,
            limiterThreshold = safeLimiter,
            preAmpGain = safePreAmp,
        )
    }

    private fun setEffectsEnabled(enabled: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                dynamics?.let { effect ->
                    effect.setEnabledAllChannelsTo(enabled)
                    effect.enabled = enabled
                }
            }
        }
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
        private const val TAG = "DspAudioEngine"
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
