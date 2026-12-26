package com.rafa.audiodsp

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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

@Composable
fun DspHomeScreen(engine: DspAudioEngine) {
    val appContext = LocalContext.current.applicationContext
    val manager = remember(appContext) { AudioDeviceProfileManager(appContext) }
    val engineState by engine.state.collectAsStateWithLifecycle()
    
    var masterOn by remember { mutableStateOf(engineState.isEnabled) }
    var autoSwitch by remember { mutableStateOf(manager.autoSwitchEnabled) }
    val recordPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val hasRecordPermission = ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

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
                autoSwitch = autoSwitch,
                onMaster = { masterOn = it; engine.setEnabled(it) },
                onAutoSwitch = { autoSwitch = it; manager.autoSwitchEnabled = it },
                onExport = {},
                onImport = {},
                onAbout = {}
            )

            LiveVisualizerCard(
                frame = VisualizerFrame(),
                permissionGranted = hasRecordPermission,
                visualizerRunning = false,
                visualizerError = false,
                onRequestPermission = { recordPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
            )
        }
    }
}
