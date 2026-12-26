package com.rafa.audiodsp

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
    var frame by remember { mutableStateOf(VisualizerFrame()) }
    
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
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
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

            LiveVisualizerCard(
                frame = frame,
                permissionGranted = hasRecordPermission,
                visualizerRunning = false,
                visualizerError = false,
                onRequestPermission = { recordPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
            )

            RackModule(title = "EQUALIZER") {
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PresetGains.forEach { (name, gains) ->
                        NeonChoice(
                            label = name,
                            selected = profile.presetName.equals(name, ignoreCase = true),
                            onClick = { applyAndSave(profile.copy(presetName = name, eqBands = gains)) }
                        )
                    }
                }
            }

            RackModule(title = "DYNAMICS") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    ControlKnob("BASS", profile.bassBoost.toFloat(), 0f..1000f, 0f, "${profile.bassBoost}", Color(0xFF00F3FF)) { 
                        applyAndSave(profile.copy(bassBoost = it.roundToInt())) 
                    }
                    ControlKnob("LIMIT", profile.limiterThreshold, -24f..0f, -1f, "%.1f dB".format(profile.limiterThreshold), Color(0xFFFF007F)) { 
                        applyAndSave(profile.copy(limiterThreshold = it)) 
                    }
                }
            }
        }
    }
}
