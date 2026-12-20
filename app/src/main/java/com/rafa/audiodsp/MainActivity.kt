@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.rafa.audiodsp

import android.Manifest
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.Bundle
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.PI
import kotlin.math.sin

private val Background = Color(0xFF08090E)
private val Card = Color(0xFF121520)
private val Cyan = Color(0xFF00F3FF)
private val Magenta = Color(0xFFFF007F)
private val Purple = Color(0xFFB537F2)
private val Green = Color(0xFF39FF14)
private val Frequencies = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")
private val PresetGains = mapOf(
    "Flat" to List(10) { 0f },
    "Bass Boost" to listOf(5f, 4f, 3f, 1f, 0f, 0f, 0f, 0f, 0f, 0f),
    "Vocal Clear" to listOf(-2f, -1f, 0f, 1f, 2f, 3f, 2f, 1f, 0f, -1f),
    "Cinema" to listOf(4f, 3f, 2f, 0f, -1f, -1f, 0f, 2f, 3f, 4f),
    "Club" to listOf(4f, 3f, 1f, 0f, 0f, 0f, 1f, 2f, 3f, 2f),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DspRuntime.engine.initialize()
        val dspEnabled = getSharedPreferences("audio_profiles", Context.MODE_PRIVATE)
            .getBoolean("master_enabled", false)
        DspRuntime.engine.setEnabled(dspEnabled)
        if (dspEnabled) DspForegroundService.start(this, "Output Audio")
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Cyan,
                secondary = Magenta,
                background = Background,
                surface = Card,
                onBackground = Color.White,
                onSurface = Color.White,
            )) {
                Surface(modifier = Modifier.fillMaxSize(), color = Background) {
                    DspHomeScreen(DspRuntime.engine)
                }
            }
        }
    }
}

@Composable
private fun DspHomeScreen(engine: DspAudioEngine) {
    val context = LocalContext.current
    val preferences = remember(context) { context.getSharedPreferences("audio_profiles", Context.MODE_PRIVATE) }
    val manager = remember { AudioDeviceProfileManager(context) }
    val engineState by engine.state.collectAsStateWithLifecycle()
    var activeDevice by remember { mutableStateOf(manager.activeDeviceName) }
    var activeOutput by remember { mutableStateOf(manager.activeProfile) }
    var autoSwitch by remember { mutableStateOf(manager.autoSwitchEnabled) }
    var profile by remember { mutableStateOf(manager.load()) }
    var masterOn by remember(preferences) {
        mutableStateOf(preferences.getBoolean("master_enabled", false))
    }
    val currentMasterOn by rememberUpdatedState(masterOn)
    val currentActiveOutput by rememberUpdatedState(activeOutput)
    var frame by remember { mutableStateOf(VisualizerFrame()) }
    var visualizerRunning by remember { mutableStateOf(false) }
    var visualizerError by remember { mutableStateOf(false) }
    var visualizerMode by remember { mutableStateOf("Waveform") }
    var showAbout by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }
    var showImportError by remember { mutableStateOf<String?>(null) }
    val visualizer = remember { AudioVisualizerEngine { frame = it } }
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val hasRecordPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    var recordPermission by remember { mutableStateOf(hasRecordPermission) }

    val recordPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        recordPermission = it
    }
    val hasNotificationPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    var notificationPermission by remember { mutableStateOf(hasNotificationPermission) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notificationPermission = it
    }
    LaunchedEffect(masterOn) {
        if (
            masterOn &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !notificationPermission
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    var pendingExportJson by remember { mutableStateOf("") }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) {
            val payload = pendingExportJson
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(payload) }
                            ?: error("Tidak dapat menulis file.")
                    }
                }.onSuccess { snackbar.showSnackbar("Profil JSON berhasil diekspor") }
                    .onFailure { snackbar.showSnackbar("Ekspor gagal: ${it.message}") }
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val imported = withContext(Dispatchers.IO) {
                        val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                            ?: error("Tidak dapat membaca file.")
                        PresetJsonManager.importProfiles(json)
                    }
                    manager.importProfiles(imported)
                    manager.load(currentActiveOutput).also { loaded ->
                        profile = loaded
                        engine.applyProfile(loaded)
                    }
                }.onSuccess { snackbar.showSnackbar("Profil JSON berhasil diimpor") }
                    .onFailure { showImportError = it.message ?: "File JSON tidak valid." }
            }
        }
    }
    fun applyAndSave(next: AudioProfile) {
        profile = next
        manager.save(next)
        engine.applyProfile(next)
    }

    DisposableEffect(manager) {
        manager.onProfileChanged = { output, device ->
            activeDevice = device
            activeOutput = output
            val selected = manager.load(output)
            profile = selected
            engine.applyProfile(selected)
            if (currentMasterOn) DspForegroundService.start(context, output.label)
        }
        manager.start()
        onDispose {
            manager.stop()
        }
    }

    LaunchedEffect(engineState.isEnabled) {
        if (masterOn != engineState.isEnabled) {
            masterOn = engineState.isEnabled
        }
    }

    val preferenceListener = remember(preferences, engine) {
        SharedPreferences.OnSharedPreferenceChangeListener { sharedPreferences, key ->
            if (key == "master_enabled") {
                val enabled = sharedPreferences.getBoolean(key, false)
                masterOn = enabled
                if (engine.isEnabled != enabled) {
                    engine.setEnabled(enabled)
                }
            }
        }
    }

    DisposableEffect(preferences, preferenceListener) {
        preferences.registerOnSharedPreferenceChangeListener(preferenceListener)
        onDispose {
            preferences.unregisterOnSharedPreferenceChangeListener(preferenceListener)
        }
    }

    DisposableEffect(lifecycleOwner, recordPermission, visualizerMode, visualizer) {
        fun startVisualizer() {
            if (recordPermission && visualizerMode != "Off" && !visualizerRunning) {
                visualizerRunning = visualizer.start()
                visualizerError = !visualizerRunning
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                visualizer.stop()
                visualizerRunning = false
            } else if (event == Lifecycle.Event.ON_START) {
                startVisualizer()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            startVisualizer()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            visualizer.stop()
            visualizerRunning = false
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val screenWidth = maxWidth
        androidx.compose.material3.Scaffold(
            containerColor = Background,
            contentWindowInsets = WindowInsets(0.dp, 0.dp, 0.dp, 0.dp),
            snackbarHost = { SnackbarHost(snackbar) },
        ) { insets ->
            Column(
                modifier = Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets)
                    .statusBarsPadding().navigationBarsPadding()
                    .verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Header(
                    masterOn = masterOn,
                    deviceName = activeDevice,
                    autoSwitch = autoSwitch,
                    onMaster = { enabled ->
                        masterOn = enabled
                        engine.setEnabled(enabled)
                        preferences.edit().putBoolean("master_enabled", enabled).apply()
                        if (enabled) DspForegroundService.start(context, activeOutput.label)
                        else DspForegroundService.stop(context)
                    },
                    onAutoSwitch = {
                        autoSwitch = it
                        manager.autoSwitchEnabled = it
                        manager.refreshActiveDevice()
                    },
                    onExport = { showExport = true },
                    onImport = { importLauncher.launch(arrayOf("application/json", "text/json")) },
                    onAbout = { showAbout = true },
                )

                LiveVisualizerCard(
                    frame = frame,
                    mode = visualizerMode,
                    permissionGranted = recordPermission,
                    visualizerRunning = visualizerRunning,
                    visualizerError = visualizerError,
                    onModeSelected = { visualizerMode = it },
                    onRequestPermission = { recordPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                )

                SectionCard("OUTPUT PROFILE · ${activeOutput.label.uppercase()}") {
                    Text(
                        "$activeDevice · ${engineState.backendLabel}",
                        color = Color.LightGray,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    engineState.lastApplyError?.let { errorStage ->
                        Text(
                            "Penerapan gagal: $errorStage",
                            color = Magenta,
                            fontSize = 11.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val presets = listOf("Flat", "Bass Boost", "Vocal Clear", "Cinema", "Club", "Custom")
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        presets.chunked((presets.size + 1) / 2).forEach { rowPresets ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                rowPresets.forEach { preset ->
                                    NeonChoice(
                                        preset,
                                        profile.presetName.equals(preset, true),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        val gains = PresetGains[preset] ?: profile.eqBands
                                        applyAndSave(profile.copy(presetName = preset, eqBands = gains))
                                    }
                                }
                                if (rowPresets.size < (presets.size + 1) / 2) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    Text(
                        "10-BAND EQ · -12 dB / +12 dB",
                        modifier = Modifier.fillMaxWidth(),
                        color = Cyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        modifier = if (screenWidth < 330.dp) {
                            Modifier.horizontalScroll(rememberScrollState())
                        } else {
                            Modifier.fillMaxWidth()
                        },
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        profile.eqBands.forEachIndexed { index, gain ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = if (screenWidth < 330.dp) {
                                    Modifier.width(34.dp)
                                } else {
                                    Modifier.weight(1f)
                                },
                            ) {
                                Text(
                                    "%+.0f".format(gain),
                                    modifier = Modifier.fillMaxWidth(),
                                    color = Cyan,
                                    fontSize = 9.sp,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                BoxWithConstraints(
                                    modifier = Modifier.fillMaxWidth().height(170.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Slider(
                                        value = gain,
                                        onValueChange = { value ->
                                            val updated = profile.eqBands.toMutableList().also { it[index] = value }
                                            applyAndSave(profile.copy(presetName = "Custom", eqBands = updated))
                                        },
                                        valueRange = -12f..12f,
                                        modifier = Modifier.requiredWidth(170.dp).requiredHeight(maxWidth).rotate(-90f),
                                        thumb = {
                                            Canvas(Modifier.size(16.dp)) {
                                                drawCircle(Cyan)
                                                drawCircle(Color.White.copy(alpha = 0.8f), radius = size.minDimension * 0.22f)
                                            }
                                        },
                                    )
                                }
                                Text(
                                    Frequencies[index],
                                    modifier = Modifier.fillMaxWidth(),
                                    color = Color.LightGray,
                                    fontSize = 9.sp,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                    ControlSlider("Bass Boost", profile.bassBoost.toFloat(), 0f..1000f, "%d".format(profile.bassBoost)) {
                        applyAndSave(profile.copy(presetName = "Custom", bassBoost = it.toInt()))
                    }
                    ControlSlider("Limiter Threshold", profile.limiterThreshold, -24f..0f, "%.1f dB".format(profile.limiterThreshold)) {
                        applyAndSave(profile.copy(limiterThreshold = it))
                    }
                    ControlSlider("Pre-Amp Gain", profile.preAmpGain, -12f..12f, "%+.1f dB".format(profile.preAmpGain)) {
                        applyAndSave(profile.copy(preAmpGain = it))
                    }
                }
                Text(
                    "Output processing capability depends on Android device and vendor audio policy.",
                    modifier = Modifier.fillMaxWidth(),
                    color = Color.Gray,
                    fontSize = 10.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    if (showAbout) AboutDialog { showAbout = false }
    if (showExport) {
        AlertDialog(
            onDismissRequest = { showExport = false },
            containerColor = Card,
            title = { Text("Ekspor Profil JSON", color = Cyan) },
            text = { Text("Pilih profil yang ingin disimpan.", color = Color.White) },
            confirmButton = {
                Column {
                    TextButton(onClick = {
                        pendingExportJson = PresetJsonManager.exportSingle(profile)
                        showExport = false
                        exportLauncher.launch("rafa-audio-dsp-${profile.deviceType}.json")
                    }) { Text("Single Profile (aktif)", color = Cyan) }
                    TextButton(onClick = {
                        pendingExportJson = PresetJsonManager.exportBackup(manager.allProfiles())
                        showExport = false
                        exportLauncher.launch("rafa-audio-dsp-backup.json")
                    }) { Text("Full Backup (semua profil)", color = Magenta) }
                }
            },
            dismissButton = { TextButton(onClick = { showExport = false }) { Text("Batal") } },
        )
    }
    showImportError?.let { message ->
        AlertDialog(
            onDismissRequest = { showImportError = null },
            containerColor = Card,
            title = { Text("Impor gagal", color = Magenta) },
            text = { Text(message, color = Color.White) },
            confirmButton = { TextButton(onClick = { showImportError = null }) { Text("Tutup") } },
        )
    }
}

@Composable
private fun LiveVisualizerCard(
    frame: VisualizerFrame,
    mode: String,
    permissionGranted: Boolean,
    visualizerRunning: Boolean,
    visualizerError: Boolean,
    onModeSelected: (String) -> Unit,
    onRequestPermission: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().height(118.dp)
            .background(Color(0xFF0D1117), RoundedCornerShape(16.dp))
            .border(1.dp, Brush.linearGradient(listOf(Cyan.copy(alpha = 0.75f), Purple.copy(alpha = 0.7f))), RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(
                "LIVE WAVEFORM · SESSION 0",
                modifier = Modifier.weight(1f),
                color = Cyan,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            if (!permissionGranted) {
                TextButton(onClick = onRequestPermission, modifier = Modifier.height(26.dp)) {
                    Text("Aktifkan Visualizer", color = Purple, fontSize = 10.sp, maxLines = 1, softWrap = false)
                }
            } else {
                Text(
                    when {
                        mode == "Off" -> "OFF"
                        visualizerError -> "IDLE"
                        visualizerRunning -> "LIVE"
                        else -> "PAUSED"
                    },
                    color = if (visualizerRunning) Green else Color.Gray,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        if (permissionGranted) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("Waveform", "Spectrum", "VU", "Off").forEach { option ->
                    Text(
                        option,
                        modifier = Modifier.weight(1f)
                            .background(if (mode == option) Purple.copy(alpha = 0.25f) else Color.Transparent, RoundedCornerShape(8.dp))
                            .border(1.dp, if (mode == option) Purple else Color.Gray.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                            .clickable { onModeSelected(option) }
                            .padding(vertical = 2.dp),
                        color = if (mode == option) Color.White else Color.LightGray,
                        fontSize = 9.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        when {
            mode == "Spectrum" && permissionGranted -> SpectrumCanvas(frame.spectrum, Modifier.fillMaxWidth().weight(1f))
            mode == "VU" && permissionGranted -> VuMeter(frame.rmsDb, frame.peakDb, Modifier.fillMaxWidth().weight(1f))
            mode == "Off" && permissionGranted -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text("VISUALIZER NONAKTIF", color = Color.Gray, fontSize = 9.sp)
            }
            else -> WaveformCanvas(frame.waveform, Modifier.fillMaxWidth().weight(1f))
        }
    }
}

@Composable
private fun Header(
    masterOn: Boolean,
    deviceName: String,
    autoSwitch: Boolean,
    onMaster: (Boolean) -> Unit,
    onAutoSwitch: (Boolean) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onAbout: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "RAFA AUDIO DSP",
                    color = Cyan,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "GLOBAL OUTPUT AUDIO PROCESSING",
                    color = Purple,
                    fontSize = 9.sp,
                    letterSpacing = 1.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Button(
                onClick = { onMaster(!masterOn) },
                colors = ButtonDefaults.buttonColors(containerColor = if (masterOn) Green else Card, contentColor = if (masterOn) Background else Color.White),
                modifier = Modifier.border(1.dp, if (masterOn) Green else Magenta, RoundedCornerShape(24.dp)),
            ) { Text(if (masterOn) "DSP ON" else "DSP OFF", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) }
        }
        Text("●  $deviceName", color = Green, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            if (maxWidth < 330.dp) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            "Auto-Switch Profile",
                            modifier = Modifier.weight(1f),
                            color = Color.White,
                            fontSize = 11.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Switch(checked = autoSwitch, onCheckedChange = onAutoSwitch)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        HeaderAction("Export", Cyan, onExport, Modifier.weight(1f))
                        HeaderAction("Import", Magenta, onImport, Modifier.weight(1f))
                        HeaderAction("ⓘ About", Purple, onAbout, Modifier.weight(1f))
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        "Auto-Switch Profile",
                        modifier = Modifier.weight(1f),
                        color = Color.White,
                        fontSize = 11.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Switch(checked = autoSwitch, onCheckedChange = onAutoSwitch)
                    HeaderAction("Export", Cyan, onExport)
                    HeaderAction("Import", Magenta, onImport)
                    HeaderAction("ⓘ About", Purple, onAbout)
                }
            }
        }
    }
}

@Composable
private fun HeaderAction(
    label: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.clickable(role = Role.Button, onClick = onClick)
            .height(48.dp).padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = color, fontSize = 11.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().background(Card, RoundedCornerShape(16.dp))
            .border(1.dp, Cyan.copy(alpha = 0.25f), RoundedCornerShape(16.dp)).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            title,
            color = Cyan,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        content()
    }
}

@Composable
private fun NeonChoice(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = modifier.border(1.dp, if (selected) Cyan else Purple.copy(alpha = 0.4f), RoundedCornerShape(20.dp)),
    ) {
        Text(
            label,
            color = if (selected) Cyan else Color.LightGray,
            fontSize = 10.sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ControlSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, display: String, onChange: (Float) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(display, color = Magenta, fontSize = 12.sp, maxLines = 1, softWrap = false)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun SpectrumCanvas(bands: List<Float>, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        val count = bands.size.coerceAtLeast(1)
        val gap = 4.dp.toPx()
        val barWidth = (size.width - gap * (count + 1)) / count
        bands.forEachIndexed { index, value ->
            val height = max(3.dp.toPx(), size.height * value.coerceIn(0f, 1f))
            val left = gap + index * (barWidth + gap)
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Cyan, Purple, Magenta), startY = size.height - height, endY = size.height),
                topLeft = Offset(left, size.height - height),
                size = androidx.compose.ui.geometry.Size(barWidth, height),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth / 2),
            )
        }
    }
}

@Composable
private fun VuMeter(rms: Float, peak: Float, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text("RMS  %.1f dBFS     PEAK-HOLD  %.1f dBFS".format(rms, peak), color = Cyan, fontSize = 9.sp)
        Canvas(Modifier.fillMaxWidth().weight(1f)) {
            val fraction = ((rms + 60f) / 60f).coerceIn(0f, 1f)
            drawLine(Color.DarkGray, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), strokeWidth = 12.dp.toPx(), cap = StrokeCap.Round)
            drawLine(
                Brush.horizontalGradient(listOf(Cyan, Green, Magenta)),
                Offset(0f, size.height / 2),
                Offset(size.width * fraction, size.height / 2),
                strokeWidth = 12.dp.toPx(),
                cap = StrokeCap.Round,
            )
            val peakX = size.width * ((peak + 60f) / 60f).coerceIn(0f, 1f)
            drawLine(Color.White, Offset(peakX, 2.dp.toPx()), Offset(peakX, size.height - 2.dp.toPx()), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
        }
    }
}

@Composable
private fun WaveformCanvas(samples: List<Float>, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "waveform")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(durationMillis = 2200, easing = LinearEasing)),
        label = "waveform phase",
    )
    val smoothed = remember { FloatArray(65) }
    Canvas(modifier) {
        val centerY = size.height / 2f
        drawLine(
            Color.White.copy(alpha = 0.15f),
            Offset(0f, centerY),
            Offset(size.width, centerY),
            strokeWidth = 1.dp.toPx(),
        )

        val points = FloatArray(smoothed.size)
        points.indices.forEach { index ->
            val position = index.toFloat() / (points.size - 1)
            val target = if (samples.size > 1) {
                val samplePosition = position * (samples.size - 1)
                val left = samplePosition.toInt()
                val right = (left + 1).coerceAtMost(samples.lastIndex)
                val fraction = samplePosition - left
                samples[left] * (1f - fraction) + samples[right] * fraction
            } else {
                (sin(phase + position * 2f * PI).toFloat() * 0.12f)
            }
            smoothed[index] += (target - smoothed[index]) * 0.24f
            points[index] = smoothed[index].coerceIn(-1f, 1f)
        }

        val path = androidx.compose.ui.graphics.Path()
        val firstX = 0f
        val firstY = centerY - points.first() * size.height * 0.42f
        path.moveTo(firstX, firstY)
        for (index in 1 until points.size) {
            val previousX = size.width * (index - 1) / (points.size - 1)
            val currentX = size.width * index / (points.size - 1)
            val previousY = centerY - points[index - 1] * size.height * 0.42f
            val currentY = centerY - points[index] * size.height * 0.42f
            val middleX = (previousX + currentX) / 2f
            path.cubicTo(middleX, previousY, middleX, currentY, currentX, currentY)
        }
        val glow = Brush.horizontalGradient(listOf(Cyan.copy(alpha = 0.32f), Purple.copy(alpha = 0.42f), Magenta.copy(alpha = 0.32f)))
        val line = Brush.horizontalGradient(listOf(Color(0xFF00E5FF), Color(0xFFD500F9)))
        drawPath(path, glow, style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round))
        drawPath(path, line, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Background,
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text("RAFA AUDIO DSP", color = Cyan, fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Text("Global Output Audio Processing Engine", color = Purple, fontSize = 12.sp)
                Text("Version ${BuildConfig.VERSION_NAME}", color = Color.LightGray, fontSize = 11.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().border(1.dp, Brush.linearGradient(listOf(Cyan, Purple)), RoundedCornerShape(12.dp))
                    .background(Card, RoundedCornerShape(12.dp)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("CREATOR & DEVELOPER", color = Magenta, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text("Created & Engineered by RAFA", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("Android Native DynamicsProcessing 10-Band EQ, MBC & Limiter", color = Color.LightGray, fontSize = 12.sp)
                Text("Output effect support is subject to Android device and vendor policy.", color = Color.Gray, fontSize = 10.sp)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup", color = Cyan) } },
    )
}
