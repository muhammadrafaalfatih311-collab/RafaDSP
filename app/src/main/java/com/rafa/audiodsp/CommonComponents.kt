package com.rafa.audiodsp

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

val Frequencies = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

val PresetGains = mapOf(
    "Flat" to List(10) { 0f },
    "Punchy Bass" to listOf(5f, 6f, 3f, 0f, -1f, 0f, 0f, 1f, 2f, 2f),
    "Clarity" to listOf(0f, 0f, 0f, 0f, 2f, 3f, 4f, 5f, 5f, 4f),
    "Bass & Clarity" to listOf(4f, 5f, 3f, 0f, -1f, 0f, 2f, 3f, 4f, 3f),
    "Jedug Gler" to listOf(9f, 8f, 5f, -3f, -2f, 0f, 1f, 3f, 4f, 3f),
)

@Composable
fun RackModule(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF0F1012), RoundedCornerShape(8.dp))
            .border(
                BorderStroke(0.5.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.1f), Color.Black.copy(alpha = 0.2f)))),
                RoundedCornerShape(8.dp)
            )
            .padding(12.dp)
    ) {
        Text(
            text = title.uppercase(),
            color = Color.Gray,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.5.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}

@Composable
fun Header(
    masterOn: Boolean,
    deviceName: String,
    onMaster: (Boolean) -> Unit,
) {
    val masterColor by animateColorAsState(if (masterOn) Color(0xFF39FF14) else Color(0xFF121520), label = "masterColor")
    val masterContentColor by animateColorAsState(if (masterOn) Color(0xFF08090E) else Color.White, label = "masterContentColor")

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "RAFA AUDIO DSP",
                    color = Color(0xFF00F3FF),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp,
                )
            }
            Button(
                onClick = { onMaster(!masterOn) },
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = masterColor,
                    contentColor = masterContentColor,
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Text(if (masterOn) "DSP ON" else "DSP OFF", fontWeight = FontWeight.Bold)
            }
        }
        Text("●  $deviceName", color = Color(0xFF39FF14), fontSize = 12.sp)
    }
}

@Composable
fun ValueText(
    text: String,
    color: Color = Color.White,
    fontSize: Int = 10,
    modifier: Modifier = Modifier,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    softWrap: Boolean = true
) {
    Text(
        text = text,
        color = color,
        fontSize = fontSize.sp,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        modifier = modifier,
        textAlign = textAlign,
        maxLines = maxLines,
        softWrap = softWrap
    )
}

// ... include other components (NeonChoice, ControlKnob, etc)
