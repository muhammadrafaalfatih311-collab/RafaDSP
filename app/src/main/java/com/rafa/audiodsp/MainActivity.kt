package com.rafa.audiodsp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val dspEnabled = getSharedPreferences("audio_profiles", MODE_PRIVATE)
            .getBoolean("master_enabled", false)
        runCatching {
            DspRuntime.engine.initialize()
            val profileManager = AudioDeviceProfileManager(this)
            profileManager.refreshActiveDevice()
            DspRuntime.engine.applyProfile(profileManager.load())
            DspRuntime.engine.setEnabled(dspEnabled)
        }
        
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF08090E)) {
                    DspHomeScreen(DspRuntime.engine)
                }
            }
        }
    }
}
