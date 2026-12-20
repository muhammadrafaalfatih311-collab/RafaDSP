package com.rafa.audiodsp

data class AudioProfile(
    val profileName: String,
    val deviceType: String,
    val presetName: String = "Flat",
    val eqBands: List<Float> = List(10) { 0f },
    val bassBoost: Int = 0,
    val limiterThreshold: Float = -1f,
    val preAmpGain: Float = 0f,
)

enum class OutputProfile(val storageKey: String, val label: String) {
    SPEAKER("speaker", "Speaker HP"),
    WIRED("wired", "Headset Kabel / USB DAC"),
    BLUETOOTH("bluetooth", "Bluetooth / TWS"),
    OTHER("other", "Output Audio");

    fun defaultProfile() = AudioProfile(label, storageKey)

    companion object {
        fun forDeviceType(type: Int): OutputProfile = when (type) {
            android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> SPEAKER
            android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET,
            android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            android.media.AudioDeviceInfo.TYPE_USB_HEADSET,
            android.media.AudioDeviceInfo.TYPE_USB_DEVICE -> WIRED
            android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            android.media.AudioDeviceInfo.TYPE_BLE_HEADSET -> BLUETOOTH
            else -> OTHER
        }
    }
}
