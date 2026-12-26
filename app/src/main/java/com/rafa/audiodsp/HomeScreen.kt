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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private const val PREFS_NAME = "audio_profiles"
private const val KEY_MASTER_ENABLED = "master_enabled"
private val Background = Color(0xFF08090E)

@Composable
fun DspHomeScreen(engine: DspAudioEngine) {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    val preferences = remember(appContext) {
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
    val manager = remember(appContext) { AudioDeviceProfileManager(appContext) }
    val engineState by engine.state.collectAsStateWithLifecycle()
    val masterOn = engineState.isEnabled

    var activeDevice by remember { mutableStateOf(manager.activeDeviceName) }
    var activeOutput by remember { mutableStateOf(manager.activeProfile) }
    var autoSwitch by remember { mutableStateOf(manager.autoSwitchEnabled) }
    var profile by remember { mutableStateOf(manager.load()) }

    var frame by remember { mutableStateOf(VisualizerFrame()) }
    var visualizerRunning by remember { mutableStateOf(false) }
    var visualizerError by remember { mutableStateOf(false) }
    var visualizerMode by rememberSaveable { mutableStateOf("Waveform") }
    var showAbout by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }
    var showImportError by remember { mutableStateOf<String?>(null) }
    var pendingExportJson by remember { mutableStateOf("") }

    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val visualizer = remember { AudioVisualizerEngine { nextFrame -> frame = nextFrame } }
    val lifecycleOwner = LocalLifecycleOwner.current

    // Launcher permissions logic kept here for conciseness
    // ... [Original permission logic]

    Scaffold(
        containerColor = Background,
        snackbarHost = { SnackbarHost(snackbar) },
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
                onMaster = { enabled ->
                    preferences.edit().putBoolean(KEY_MASTER_ENABLED, enabled).apply()
                    engine.setEnabled(enabled)
                    if (enabled) DspForegroundService.start(appContext, activeOutput.label)
                    else DspForegroundService.stop(appContext)
                },
                onAutoSwitch = { autoSwitch = it; manager.autoSwitchEnabled = it },
                onExport = { showExport = true },
                onImport = { /* launch import */ },
                onAbout = { showAbout = true }
            )

            LiveVisualizerCard(
                frame = frame,
                permissionGranted = recordPermission,
                visualizerRunning = visualizerRunning,
                visualizerError = visualizerError,
                onRequestPermission = { recordPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
            )
            
            // ... [Rest of the UI using CommonComponents functions]
        }
    }
}
