package com.rafa.dsp

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.abs

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { RafaScreen(::startDsp, ::stopDsp) } }
    }
    private fun startDsp() {
        val intent = Intent(this, DspService::class.java)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
    }
    private fun stopDsp() = stopService(Intent(this, DspService::class.java))
}

@Composable
private fun RafaScreen(start: () -> Unit, stop: () -> Unit) {
    val gains = remember { mutableStateListOf<Float>().apply { repeat(15) { add(0f) } } }
    var gr by remember { mutableStateOf(floatArrayOf(0f, 0f, 0f)) }
    var selectedPreset by remember { mutableStateOf("Flat") }
    var ceiling by remember { mutableFloatStateOf(-1f) }
    LaunchedEffect(Unit) {
        while (true) {
            gr = DspController.nativeReadGainReduction()
            delay(33)
        }
    }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("RAFA DSP ENGINE", style = MaterialTheme.typography.headlineSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = start) { Text("Start test audio") }
            OutlinedButton(onClick = stop) { Text("Stop") }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Preset", modifier = Modifier.padding(end = 8.dp))
            var expanded by remember { mutableStateOf(false) }
            Box {
                TextButton(onClick = { expanded = true }) { Text(selectedPreset) }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    Presets.builtInJson.keys.forEach { name ->
                        DropdownMenuItem(text = { Text(name) }, onClick = {
                            selectedPreset = name
                            val (_, values) = Presets.decode(Presets.builtInJson.getValue(name))
                            values.forEachIndexed { i, value ->
                                gains[i] = value
                                DspController.nativeSetEqBand(i, value)
                            }
                            expanded = false
                        })
                    }
                }
            }
        }
        EqCurve(gains, Modifier.fillMaxWidth().height(150.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            gains.forEachIndexed { index, value ->
                Column(Modifier.width(72.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(eqLabels[index], style = MaterialTheme.typography.labelSmall)
                    Slider(value = value, onValueChange = {
                        gains[index] = it
                        DspController.nativeSetEqBand(index, it)
                    }, valueRange = -15f..15f, modifier = Modifier.height(180.dp))
                    Text("%.1f dB".format(value), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        Text("3-band compressor")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Low", "Mid", "High").forEachIndexed { band, label ->
                var threshold by remember { mutableFloatStateOf(-18f) }
                var ratio by remember { mutableFloatStateOf(2f) }
                Column(Modifier.width(100.dp)) {
                    Text(label)
                    Text("Thr %.0f dB".format(threshold), style = MaterialTheme.typography.labelSmall)
                    Slider(value = threshold, onValueChange = {
                        threshold = it
                        DspController.nativeSetComp(band, threshold, ratio, 10f, 100f, 0f)
                    }, valueRange = -48f..0f)
                    Text("Ratio %.1f:1".format(ratio), style = MaterialTheme.typography.labelSmall)
                    Slider(value = ratio, onValueChange = {
                        ratio = it
                        DspController.nativeSetComp(band, threshold, ratio, 10f, 100f, 0f)
                    }, valueRange = 1f..10f)
                }
            }
        }
        Text("Limiter ceiling: %.1f dBFS".format(ceiling))
        Slider(value = ceiling, onValueChange = {
            ceiling = it
            DspController.nativeSetLimiter(ceiling, 100f, 3f)
        }, valueRange = -6f..-0.1f)
        Text("Lookahead is 3 ms for the current stream; restart playback to apply a changed lookahead.",
            style = MaterialTheme.typography.bodySmall)
        Text("Gain reduction (dB)")
        GrMeter(gr, Modifier.fillMaxWidth().height(50.dp))
    }
}

private val eqLabels = listOf("25", "40", "63", "100", "160", "250", "400", "630", "1k", "1.6k", "2.5k", "4k", "6.3k", "10k", "16k")

@Composable
private fun EqCurve(gains: List<Float>, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val center = size.height / 2f
        drawLine(Color.Gray, Offset(0f, center), Offset(size.width, center), 1.dp.toPx())
        val points = gains.mapIndexed { i, gain ->
            Offset(i.toFloat() / (gains.size - 1) * size.width,
                center - gain.coerceIn(-15f, 15f) / 15f * center * .85f)
        }
        points.zipWithNext().forEach { (a, b) -> drawLine(Color.Cyan, a, b, 3.dp.toPx()) }
        points.forEach { drawCircle(Color.Cyan, 4.dp.toPx(), it) }
    }
}

@Composable
private fun GrMeter(gr: FloatArray, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val gap = size.width / 3f
        gr.take(3).forEachIndexed { i, reduction ->
            val height = size.height * abs(reduction).coerceIn(0f, 24f) / 24f
            val left = i * gap + 8.dp.toPx()
            drawRect(Color(0xFF39C879), Offset(left, size.height - height),
                androidx.compose.ui.geometry.Size(gap - 16.dp.toPx(), height))
        }
    }
}
