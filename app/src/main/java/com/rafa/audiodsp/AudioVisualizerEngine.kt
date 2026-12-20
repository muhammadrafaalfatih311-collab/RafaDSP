package com.rafa.audiodsp

import android.media.audiofx.Visualizer
import android.os.Handler
import android.os.Looper
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sqrt

data class VisualizerFrame(
    val spectrum: List<Float> = List(28) { 0f },
    val rmsDb: Float = -60f,
    val peakDb: Float = -60f,
    val waveform: List<Float> = emptyList(),
)

class AudioVisualizerEngine(private val onFrame: (VisualizerFrame) -> Unit) {
    @Volatile
    private var visualizer: Visualizer? = null
    private var smoothed = FloatArray(28)
    private var peakHold = -60f
    private val mainHandler = Handler(Looper.getMainLooper())
    private val generation = AtomicInteger()

    val isRunning: Boolean
        get() = visualizer != null

    fun start(): Boolean {
        stop()
        val currentGeneration = generation.get()
        return try {
            val effect = Visualizer(0)
            visualizer = effect
            val captureSize = Visualizer.getCaptureSizeRange().let { it[1].coerceAtMost(1024) }
            effect.captureSize = captureSize
            effect.setDataCaptureListener(object : Visualizer.OnDataCaptureListener {
                override fun onWaveFormDataCapture(
                    visualizer: Visualizer,
                    waveform: ByteArray,
                    samplingRate: Int,
                ) {
                    if (waveform.isEmpty()) return
                    var sum = 0.0
                    var peak = 0.0
                    waveform.forEach { sample ->
                        val value = (sample.toInt() and 0xff) - 128
                        val normalized = value / 128.0
                        sum += normalized * normalized
                        peak = maxOf(peak, kotlin.math.abs(normalized))
                    }
                    val rms = sqrt(sum / waveform.size).toFloat()
                    val peakDb = toDb(peak.toFloat())
                    peakHold = maxOf(peakDb, peakHold - 0.7f)
                    dispatchFrame(
                        currentGeneration,
                        VisualizerFrame(
                            spectrum = synchronized(smoothed) { smoothed.toList() },
                            rmsDb = toDb(rms),
                            peakDb = peakHold,
                            waveform = waveform.map { ((it.toInt() and 0xff) - 128) / 128f },
                        ),
                    )
                }

                override fun onFftDataCapture(visualizer: Visualizer, fft: ByteArray, samplingRate: Int) {
                    if (fft.size < 4) return
                    synchronized(smoothed) {
                        for (band in smoothed.indices) {
                            val start = (2.0.pow(band.toDouble() / smoothed.size * 9.0)).toInt().coerceAtLeast(1)
                            val end = (2.0.pow((band + 1).toDouble() / smoothed.size * 9.0)).toInt().coerceAtLeast(start + 1)
                            var magnitude = 0f
                            for (bin in start until end) {
                                val byteIndex = bin * 2
                                if (byteIndex + 1 >= fft.size) break
                                val real = fft[byteIndex].toInt().toFloat()
                                val imaginary = fft[byteIndex + 1].toInt().toFloat()
                                magnitude = maxOf(magnitude, hypot(real, imaginary))
                            }
                            val normalized = (magnitude / 110f).coerceIn(0f, 1f)
                            smoothed[band] = if (normalized > smoothed[band]) {
                                smoothed[band] * 0.35f + normalized * 0.65f
                            } else {
                                maxOf(0f, smoothed[band] - 0.035f)
                            }
                        }
                    }
                }
            }, Visualizer.getMaxCaptureRate(), true, true)
            effect.enabled = true
            true
        } catch (_: Exception) {
            stop()
            false
        } catch (_: LinkageError) {
            stop()
            false
        }
    }

    fun stop() {
        generation.incrementAndGet()
        runCatching { visualizer?.enabled = false }
        runCatching { visualizer?.release() }
        visualizer = null
    }

    private fun dispatchFrame(frameGeneration: Int, frame: VisualizerFrame) {
        mainHandler.post {
            if (generation.get() == frameGeneration && visualizer != null) {
                onFrame(frame)
            }
        }
    }

    private fun toDb(value: Float) = (20f * log10(value.coerceAtLeast(0.001f))).coerceIn(-60f, 0f)
}
