package com.rafa.audiodsp

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max

val Frequencies = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

val PresetGains = mapOf(
    "Flat" to List(10) { 0f },
    "Punchy Bass" to listOf(5f, 6f, 3f, 0f, -1f, 0f, 0f, 1f, 2f, 2f),
    "Clarity" to listOf(0f, 0f, 0f, 0f, 2f, 3f, 4f, 5f, 5f, 4f),
    "Bass & Clarity" to listOf(4f, 5f, 3f, 0f, -1f, 0f, 2f, 3f, 4f, 3f),
    "Jedug Gler" to listOf(9f, 8f, 5f, -3f, -2f, 0f, 1f, 3f, 4f, 3f),
)

@Composable
fun RackModule(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF0F1012), RoundedCornerShape(8.dp))
            .border(BorderStroke(0.5.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.1f), Color.Black.copy(alpha = 0.2f)))), RoundedCornerShape(8.dp))
            .padding(12.dp)
    ) {
        Text(text = title.uppercase(), color = Color.Gray, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
fun Header(masterOn: Boolean, deviceName: String, autoSwitch: Boolean, onMaster: (Boolean) -> Unit, onAutoSwitch: (Boolean) -> Unit, onExport: () -> Unit, onImport: () -> Unit, onAbout: () -> Unit) {
    val masterColor by animateColorAsState(if (masterOn) Color(0xFF39FF14) else Color(0xFF121520), label = "masterColor")
    val masterContentColor by animateColorAsState(if (masterOn) Color(0xFF08090E) else Color.White, label = "masterContentColor")

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("RAFA AUDIO DSP", color = Color(0xFF00F3FF), fontSize = 20.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
            Button(onClick = { onMaster(!masterOn) }, colors = ButtonDefaults.buttonColors(containerColor = masterColor, contentColor = masterContentColor)) {
                Text(if (masterOn) "DSP ON" else "DSP OFF", fontWeight = FontWeight.Bold)
            }
        }
        Text("●  $deviceName", color = Color(0xFF39FF14), fontSize = 12.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Auto-Switch", color = Color.White, fontSize = 11.sp, modifier = Modifier.weight(1f))
            Switch(checked = autoSwitch, onCheckedChange = onAutoSwitch)
            HeaderAction("Export", Color(0xFF00F3FF), onExport)
            HeaderAction("Import", Color(0xFFFF007F), onImport)
            HeaderAction("ⓘ", Color(0xFFB537F2), onAbout)
        }
    }
}

@Composable
fun HeaderAction(label: String, color: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier = modifier.clickable(role = Role.Button, onClick = onClick).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
        Text(label, color = color, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
fun ValueText(text: String, color: Color = Color.White, fontSize: Int = 10, modifier: Modifier = Modifier, textAlign: TextAlign? = null) {
    Text(text = text, color = color, fontSize = fontSize.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, modifier = modifier, textAlign = textAlign)
}

@Composable
fun LiveVisualizerCard(frame: VisualizerFrame, permissionGranted: Boolean, visualizerRunning: Boolean, visualizerError: Boolean, onRequestPermission: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().height(118.dp).background(Color(0xFF0D1117), RoundedCornerShape(16.dp)).padding(10.dp)) {
        Text("LIVE SPECTRUM ANALYZER", color = Color(0xFF00F3FF), fontSize = 10.sp, fontWeight = FontWeight.Bold)
        if (permissionGranted) SpectrumCanvas(frame.spectrum, Modifier.fillMaxWidth().weight(1f))
        else TextButton(onClick = onRequestPermission) { Text("Aktifkan Visualizer") }
    }
}

@Composable
fun SpectrumCanvas(bands: List<Float>, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        val count = bands.size.coerceAtLeast(1)
        val gap = 4.dp.toPx()
        val barWidth = (size.width - gap * (count + 1)) / count
        bands.forEachIndexed { index, value ->
            val height = max(3.dp.toPx(), size.height * value.coerceIn(0f, 1f))
            val left = gap + index * (barWidth + gap)
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF00F3FF), Color(0xFFB537F2), Color(0xFFFF007F))), topLeft = Offset(left, size.height - height), size = Size(barWidth, height), cornerRadius = CornerRadius(barWidth / 2))
        }
    }
}
