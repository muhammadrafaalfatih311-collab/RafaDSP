package com.rafa.audiodsp

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt

@Composable
fun DspHomeScreen(engine: DspAudioEngine) {
    val appContext = LocalContext.current.applicationContext
    val manager = remember(appContext) { AudioDeviceProfileManager(appContext) }
    val engineState by engine.state.collectAsStateWithLifecycle()
    
    var masterOn by remember { mutableStateOf(engineState.isEnabled) }
    var profile by remember { mutableStateOf(manager.load()) }
    var eqValues by remember { mutableStateOf(List(30) { 0f }) }
    var masterVol by remember { mutableStateOf(0f) }

    val recordPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val hasRecordPermission = ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    Scaffold(containerColor = Color(0xFF08090E)) { insets ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(insets)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Header(
                masterOn = masterOn,
                deviceName = manager.activeDeviceName,
                autoSwitch = manager.autoSwitchEnabled,
                onMaster = { masterOn = it; engine.setEnabled(it) },
                onAutoSwitch = { manager.autoSwitchEnabled = it },
                onExport = {},
                onImport = {},
                onAbout = {}
            )

            // Konsol Mixer: L Fader | 30 Band EQ | R Fader
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .background(Color(0xFF161622), RoundedCornerShape(8.dp))
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Fader Kiri (L)
                ConsoleFader(masterVol, "L VOL", { masterVol = it })
                
                Spacer(modifier = Modifier.width(16.dp))

                // EQ Bank 30 Band
                Row(modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
                    repeat(30) { i ->
                        ConsoleFader(
                            value = eqValues[i],
                            label = Frequencies.getOrElse(i % 10) { "x" },
                            onValueChange = { newValue ->
                                val newList = eqValues.toMutableList()
                                newList[i] = newValue
                                eqValues = newList
                                // Map 30 band ke 10 band DSP engine
                                val mappedGains = List(10) { b -> newList.subList(b*3, (b*3)+3).average().toFloat() }
                                engine.applyPreset(mappedGains)
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.width(16.dp))

                // Fader Kanan (R)
                ConsoleFader(masterVol, "R VOL", { masterVol = it })
            }
        }
    }
}
