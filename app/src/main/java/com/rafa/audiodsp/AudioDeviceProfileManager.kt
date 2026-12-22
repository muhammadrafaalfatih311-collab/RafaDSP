package com.rafa.audiodsp

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.util.Log

class AudioDeviceProfileManager(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager: AudioManager? = appContext.getSystemService(AudioManager::class.java)
    private val preferences = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var callback: AudioDeviceCallback? = null
    private var lastNotifiedProfile: OutputProfile? = null
    private var lastNotifiedDeviceName: String? = null

    var activeDeviceName: String = DEFAULT_DEVICE_NAME
        private set

    var activeProfile: OutputProfile = OutputProfile.OTHER
        private set

    var onProfileChanged: ((OutputProfile, String) -> Unit)? = null

    var autoSwitchEnabled: Boolean = preferences.getBoolean(KEY_AUTO_SWITCH, true)
        set(value) {
            if (field == value) return
            field = value
            preferences.edit().putBoolean(KEY_AUTO_SWITCH, value).apply()
            if (value) {
                refreshActiveDevice()
            }
        }

    fun start() {
        refreshActiveDevice(forceNotify = true)
        val manager = audioManager ?: return
        if (callback != null) return

        val deviceCallback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
                refreshActiveDevice()
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
                refreshActiveDevice()
            }
        }
        callback = deviceCallback
        runCatching {
            manager.registerAudioDeviceCallback(deviceCallback, mainHandler)
        }.onFailure {
            Log.w(TAG, "Failed to register AudioDeviceCallback", it)
            callback = null
        }
    }

    fun stop() {
        val currentCallback = callback ?: return
        callback = null
        runCatching {
            audioManager?.unregisterAudioDeviceCallback(currentCallback)
        }.onFailure {
            Log.w(TAG, "Failed to unregister AudioDeviceCallback", it)
        }
    }

    fun refreshActiveDevice(forceNotify: Boolean = false) {
        val devices = runCatching {
            audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty()
        }.getOrElse {
            Log.w(TAG, "Failed to query audio output devices", it)
            emptyArray()
        }

        val selectedDevice = devices
            .filter { OutputProfile.forDeviceType(it.type) != OutputProfile.OTHER }
            .maxByOrNull { devicePriority(OutputProfile.forDeviceType(it.type)) }

        val detectedProfile = selectedDevice?.let { OutputProfile.forDeviceType(it.type) } ?: OutputProfile.OTHER
        val nextDeviceName = selectedDevice?.productName?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            ?: detectedProfile.label

        val previousProfile = activeProfile
        if (autoSwitchEnabled || previousProfile == OutputProfile.OTHER) {
            activeProfile = detectedProfile
        }
        activeDeviceName = nextDeviceName

        val changed = forceNotify ||
            activeProfile != lastNotifiedProfile ||
            activeDeviceName != lastNotifiedDeviceName ||
            previousProfile != activeProfile

        if (changed) {
            lastNotifiedProfile = activeProfile
            lastNotifiedDeviceName = activeDeviceName
            onProfileChanged?.invoke(activeProfile, activeDeviceName)
        }
    }

    fun load(profile: OutputProfile = activeProfile): AudioProfile {
        val target = if (profile == OutputProfile.OTHER) OutputProfile.SPEAKER else profile
        val raw = preferences.getString(target.storageKey, null) ?: return target.defaultProfile()
        return runCatching { PresetJsonManager.importProfiles(raw).first() }
            .getOrElse {
                Log.w(TAG, "Stored profile \${target.storageKey} is invalid; using defaults.", it)
                target.defaultProfile()
            }
    }

    fun save(profile: AudioProfile) {
        val normalizedKey = OutputProfile.entries
            .firstOrNull { it.storageKey == profile.deviceType }
            ?.storageKey
            ?: OutputProfile.SPEAKER.storageKey
        val normalizedProfile = profile.copy(deviceType = normalizedKey)
        preferences.edit()
            .putString(normalizedKey, PresetJsonManager.exportSingle(normalizedProfile))
            .apply()
    }

    fun allProfiles(): List<AudioProfile> = OutputProfile.entries
        .filter { it != OutputProfile.OTHER }
        .map(::load)

    fun importProfiles(profiles: List<AudioProfile>) {
        val editor = preferences.edit()
        profiles.forEach { imported ->
            val destination = OutputProfile.entries.firstOrNull { it.storageKey == imported.deviceType }
                ?: throw IllegalArgumentException("Tipe profil tidak valid: \${imported.deviceType}")
            val normalized = imported.copy(deviceType = destination.storageKey)
            editor.putString(destination.storageKey, PresetJsonManager.exportSingle(normalized))
        }
        editor.apply()
    }

    private fun devicePriority(profile: OutputProfile): Int = when (profile) {
        OutputProfile.BLUETOOTH -> 3
        OutputProfile.WIRED -> 2
        OutputProfile.SPEAKER -> 1
        OutputProfile.OTHER -> 0
    }

    companion object {
        private const val TAG = "AudioDeviceProfiles"
        private const val PREFS_NAME = "audio_profiles"
        private const val KEY_AUTO_SWITCH = "auto_switch"
        private const val DEFAULT_DEVICE_NAME = "System output"
    }
}
