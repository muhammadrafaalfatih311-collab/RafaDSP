package com.rafa.audiodsp

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt

@Composable
fun DspHomeScreen(engine: DspAudioEngine) {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    val manager = remember(appContext) { AudioDeviceProfileManager(appContext) }
    val engineState by engine.state.collectAsStateWithLifecycle()
    
    var masterOn by remember { mutableStateOf(engineState.isEnabled) }
    var profile by remember { mutableStateOf(manager.load()) }
    var activeDevice by remember { mutableStateOf(manager.activeDeviceName) }
    
    val recordPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val hasRecordPermission = ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    
    fun applyAndSave(next: AudioProfile) {
        profile = next
        manager.save(next)
        engine.applyProfile(next)
    }

    Scaffold(containerColor = Color(0xFF08090E)) { insets ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(insets)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Header(
                masterOn = masterOn,
                deviceName = activeDevice,
                autoSwitch = manager.autoSwitchEnabled,
                onMaster = { masterOn = it; engine.setEnabled(it) },
                onAutoSwitch = { manager.autoSwitchEnabled = it },
                onExport = {},
                onImport = {},
                onAbout = {}
            )

            LiveVisualizerCard(VisualizerFrame(), hasRecordPermission, false, false) { recordPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }

            // Rack Module untuk EQ & Presets
            RackModule(title = "EQUALIZER") {
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PresetGains.keys.forEach { preset ->
                        NeonChoice(
                            label = preset,
                            selected = profile.presetName.equals(preset, ignoreCase = true),
                            onClick = { applyAndSave(profile.copy(presetName = preset, eqBands = PresetGains[preset] ?: profile.eqBands)) }
                        )
                    }
                }
                // (Di sini Anda bisa menambahkan visualisasi Slider EQ jika diperlukan)
            }

            // Rack Module untuk Dynamics
            RackModule(title = "DYNAMICS PROCESSING") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    ControlKnob("Bass", profile.bassBoost.toFloat(), 0f..1000f, 0f, "${profile.bassBoost}", Color(0xFF00F3FF)) { 
                        applyAndSave(profile.copy(bassBoost = it.roundToInt())) 
                    }
                    ControlKnob("Limiter", profile.limiterThreshold, -24f..0f, -1f, "%.1f dB".format(profile.limiterThreshold), Color(0xFFFF007F)) { 
                        applyAndSave(profile.copy(limiterThreshold = it)) 
                    }
                    ControlKnob("Gain", profile.preAmpGain, -12f..12f, 0f, "%+.1f dB".format(profile.preAmpGain), Color(0xFFB537F2)) { 
                        applyAndSave(profile.copy(preAmpGain = it)) 
                    }
                }
            }
        }
    }
}
