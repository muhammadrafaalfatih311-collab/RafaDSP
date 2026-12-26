package com.rafa.audiodsp

import android.Manifest
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun DspHomeScreen(engine: DspAudioEngine) {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    val preferences = remember(appContext) { appContext.getSharedPreferences("audio_profiles", Context.MODE_PRIVATE) }
    val manager = remember(appContext) { AudioDeviceProfileManager(appContext) }
    val engineState by engine.state.collectAsStateWithLifecycle()
    
    // State management
    var masterOn by remember { mutableStateOf(engineState.isEnabled) }
    var activeDevice by remember { mutableStateOf(manager.activeDeviceName) }
    var activeOutput by remember { mutableStateOf(manager.activeProfile) }
    var autoSwitch by remember { mutableStateOf(manager.autoSwitchEnabled) }
    var frame by remember { mutableStateOf(VisualizerFrame()) }
    var visualizerRunning by remember { mutableStateOf(false) }
    var visualizerError by remember { mutableStateOf(false) }
    
    val visualizer = remember { AudioVisualizerEngine { nextFrame -> frame = nextFrame } }
    val recordPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    val hasRecordPermission = ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    Scaffold(
        containerColor = Color(0xFF08090E),
    ) { insets ->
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
                autoSwitch = autoSwitch,
                onMaster = { 
                    masterOn = it
                    engine.setEnabled(it)
                    if (it) DspForegroundService.start(appContext, activeOutput.label) 
                    else DspForegroundService.stop(appContext)
                },
                onAutoSwitch = { autoSwitch = it; manager.autoSwitchEnabled = it },
                onExport = {},
                onImport = {},
                onAbout = {}
            )

            LiveVisualizerCard(
                frame = frame,
                permissionGranted = hasRecordPermission,
                visualizerRunning = visualizerRunning,
                visualizerError = visualizerError,
                onRequestPermission = { recordPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
            )
        }
    }
}
