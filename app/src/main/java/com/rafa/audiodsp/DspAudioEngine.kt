package com.rafa.audiodsp

import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.util.Log

class DspAudioEngine {
    private var dynamics: DynamicsProcessing? = null
    private var equalizer: Equalizer? = null
    private var bass: BassBoost? = null
    private var loudness: LoudnessEnhancer? = null
    var isEnabled: Boolean = false
        private set
    var backendLabel: String = "Belum aktif"
        private set
    var lastApplyError: String? = null
        private set

    fun initialize(): Boolean {
        releaseEffects()
        lastApplyError = null
        return try {
            val config = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                2,
                true,
                10,
                true,
                3,
                true,
                10,
                true,
            ).build()
            dynamics = DynamicsProcessing(0, 0, config).also { it.enabled = isEnabled }
            backendLabel = "DynamicsProcessing · Pre/Post EQ · MBC · Limiter"
            true
        } catch (_: Exception) {
            initializeFallback()
        } catch (_: LinkageError) {
            initializeFallback()
        }
    }

    private fun initializeFallback(): Boolean {
        releaseEffects()
        lastApplyError = null
        return try {
            equalizer = Equalizer(0, 0)
            bass = BassBoost(0, 0)
            loudness = LoudnessEnhancer(0)
            setEffectsEnabled(isEnabled)
            backendLabel = "Equalizer · BassBoost · LoudnessEnhancer (fallback)"
            true
        } catch (_: Exception) {
            releaseEffects()
            backendLabel = "Audio effects unavailable on this device"
            false
        } catch (_: LinkageError) {
            releaseEffects()
            backendLabel = "Audio effects unavailable on this device"
            false
        }
    }

    fun setEnabled(enabled: Boolean) {
        isEnabled = enabled
        setEffectsEnabled(enabled)
    }

    fun applyProfile(profile: AudioProfile) {
        if (dynamics == null && equalizer == null) initialize()
        lastApplyError = null
        val frequenciesHz = floatArrayOf(31f, 62f, 125f, 250f, 500f, 1_000f, 2_000f, 4_000f, 8_000f, 16_000f)
        dynamics?.let { effect ->
            runCatching {
                profile.eqBands.forEachIndexed { index, gain ->
                    val cutoff = frequenciesHz[index]
                    for (channel in 0..1) {
                        runCatching {
                            effect.setPreEqBandByChannelIndex(channel, index, DynamicsProcessing.EqBand(true, cutoff, gain))
                            effect.setPostEqBandByChannelIndex(channel, index, DynamicsProcessing.EqBand(true, cutoff, gain))
                        }.onFailure { reportApplyError("EQ channel $channel band $index", it) }
                    }
                }
            }.onFailure { reportApplyError("Dynamics EQ", it) }
            for (channel in 0..1) {
                runCatching {
                    effect.setInputGainbyChannel(channel, profile.preAmpGain)
                    val limiter = effect.getLimiterByChannelIndex(channel)
                    limiter.setThreshold(profile.limiterThreshold.coerceIn(-24f, 0f))
                    effect.setLimiterByChannelIndex(channel, limiter)
                }.onFailure { reportApplyError("Limiter/preamp channel $channel", it) }
            }
        }
        equalizer?.let { eq ->
            runCatching {
                profile.eqBands.forEachIndexed { index, gain ->
                    val band = eq.getBand((frequenciesHz[index] * 1000f).toInt())
                    val range = eq.bandLevelRange
                    eq.setBandLevel(band, (gain * 100).toInt().coerceIn(range[0].toInt(), range[1].toInt()).toShort())
                }
            }.onFailure { reportApplyError("Fallback Equalizer", it) }
        }
        runCatching {
            bass?.setStrength(profile.bassBoost.coerceIn(0, 1000).toShort())
        }.onFailure { reportApplyError("BassBoost", it) }
        runCatching {
            loudness?.setTargetGain((profile.preAmpGain * 100).toInt().coerceIn(-1200, 1200))
        }.onFailure { reportApplyError("Loudness", it) }
    }

    private fun setEffectsEnabled(enabled: Boolean) {
        runCatching { dynamics?.enabled = enabled }
        runCatching { equalizer?.enabled = enabled }
        runCatching { bass?.enabled = enabled }
        runCatching { loudness?.enabled = enabled }
    }

    private fun reportApplyError(stage: String, error: Throwable) {
        if (lastApplyError == null) lastApplyError = stage
        Log.e("DspAudioEngine", "Failed to apply $stage", error)
    }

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
}
