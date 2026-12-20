package com.rafa.audiodsp

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject

class AudioDeviceProfileManager(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(AudioManager::class.java)
    private val preferences = appContext.getSharedPreferences("audio_profiles", Context.MODE_PRIVATE)
    private var callback: AudioDeviceCallback? = null
    var activeDeviceName: String = "System output"
        private set
    var activeProfile: OutputProfile = OutputProfile.OTHER
        private set
    var onProfileChanged: ((OutputProfile, String) -> Unit)? = null
    var autoSwitchEnabled: Boolean = preferences.getBoolean("auto_switch", true)
        set(value) {
            field = value
            preferences.edit().putBoolean("auto_switch", value).apply()
        }

    fun start() {
        refreshActiveDevice()
        if (callback != null) return
        callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) = refreshActiveDevice()
            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) = refreshActiveDevice()
        }.also { audioManager.registerAudioDeviceCallback(it, null) }
    }

    fun stop() {
        callback?.let(audioManager::unregisterAudioDeviceCallback)
        callback = null
    }

    fun refreshActiveDevice() {
        val device = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .sortedByDescending {
                when (OutputProfile.forDeviceType(it.type)) {
                    OutputProfile.BLUETOOTH -> 3
                    OutputProfile.WIRED -> 2
                    OutputProfile.SPEAKER -> 1
                    OutputProfile.OTHER -> 0
                }
            }
            .firstOrNull { OutputProfile.forDeviceType(it.type) != OutputProfile.OTHER }
        val next = device?.let { OutputProfile.forDeviceType(it.type) } ?: OutputProfile.OTHER
        activeDeviceName = device?.productName?.toString()?.takeIf(String::isNotBlank) ?: next.label
        if (autoSwitchEnabled || activeProfile == OutputProfile.OTHER) activeProfile = next
        onProfileChanged?.invoke(activeProfile, activeDeviceName)
    }

    fun load(profile: OutputProfile = activeProfile): AudioProfile {
        val raw = preferences.getString(profile.storageKey, null) ?: return profile.defaultProfile()
        return runCatching { PresetJsonManager.importProfiles(raw).first() }
            .getOrElse {
                Log.w("AudioDeviceProfiles", "Stored profile ${profile.storageKey} is invalid; using defaults.", it)
                profile.defaultProfile()
            }
    }

    fun save(profile: AudioProfile) {
        preferences.edit().putString(profile.deviceType, PresetJsonManager.exportSingle(profile)).apply()
    }

    fun allProfiles(): List<AudioProfile> = OutputProfile.entries
        .filter { it != OutputProfile.OTHER }
        .map(::load)

    fun importProfiles(profiles: List<AudioProfile>) {
        profiles.forEach { imported ->
            val destination = OutputProfile.entries.firstOrNull { it.storageKey == imported.deviceType }
                ?: throw IllegalArgumentException("Tipe profil tidak valid.")
            save(imported.copy(deviceType = destination.storageKey))
        }
    }
}
