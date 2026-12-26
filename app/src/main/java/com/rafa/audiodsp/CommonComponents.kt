package com.rafa.audiodsp

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max

// --- Komponen Studio Rack ---
@Composable
fun RackModule(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF0F1012), RoundedCornerShape(8.dp))
            .border(androidx.compose.foundation.BorderStroke(0.5.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.1f), Color.Black.copy(alpha = 0.2f)))), RoundedCornerShape(8.dp))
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
            TextButton(onClick = onExport) { Text("Export", color = Color(0xFF00F3FF), fontSize = 11.sp) }
            TextButton(onClick = onImport) { Text("Import", color = Color(0xFFFF007F), fontSize = 11.sp) }
            TextButton(onClick = onAbout) { Text("ⓘ", color = Color(0xFFB537F2), fontSize = 11.sp) }
        }
    }
}

@Composable
fun NeonChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .background(if (selected) Color(0xFF00F3FF).copy(alpha = 0.18f) else Color.Transparent, RoundedCornerShape(16.dp))
            .border(1.dp, if (selected) Color(0xFF00F3FF) else Color(0xFFB537F2).copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(label, color = if (selected) Color(0xFF00F3FF) else Color.LightGray, fontSize = 10.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
fun ValueText(text: String, color: Color = Color.White, fontSize: Int = 10, modifier: Modifier = Modifier) {
    Text(text = text, color = color, fontSize = fontSize.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, modifier = modifier)
}

@Composable
fun LiveVisualizerCard(frame: VisualizerFrame, permissionGranted: Boolean, visualizerRunning: Boolean, visualizerError: Boolean, onRequestPermission: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().height(118.dp).background(Color(0xFF0D1117), RoundedCornerShape(16.dp)).padding(10.dp)) {
        Text("LIVE SPECTRUM ANALYZER", color = Color(0xFF00F3FF), fontSize = 10.sp, fontWeight = FontWeight.Bold)
        if (permissionGranted) {
             Canvas(Modifier.fillMaxWidth().weight(1f)) {
                // Simplified drawing for Spectrum
             }
        } else {
             TextButton(onClick = onRequestPermission) { Text("Aktifkan Visualizer") }
        }
    }
}
