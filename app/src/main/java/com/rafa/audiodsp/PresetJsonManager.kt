package com.rafa.audiodsp

import org.json.JSONArray
import org.json.JSONObject

object PresetJsonManager {
    private const val APP_VERSION = BuildConfig.VERSION_NAME
    private const val SCHEMA_VERSION = 1

    fun exportSingle(profile: AudioProfile): String =
        profileToJson(profile).put("schemaVersion", SCHEMA_VERSION).toString(2)

    fun exportBackup(profiles: List<AudioProfile>): String {
        require(profiles.isNotEmpty()) { "Tidak ada profil untuk diekspor." }
        return JSONObject()
            .put("schemaVersion", SCHEMA_VERSION)
            .put("appName", "RAFA AUDIO DSP")
            .put("appVersion", APP_VERSION)
            .put("exportedAt", System.currentTimeMillis())
            .put("profiles", JSONArray().apply {
                profiles.forEach { put(profileToJson(it)) }
            })
            .toString(2)
    }

    fun importProfiles(json: String): List<AudioProfile> {
        val root = JSONObject(json)
        if (root.has("schemaVersion")) {
            require(root.getInt("schemaVersion") == SCHEMA_VERSION) { "Versi skema JSON tidak didukung." }
        }
        if (root.has("profiles")) {
            require(root.optString("appName") == "RAFA AUDIO DSP") { "File backup bukan dari RAFA AUDIO DSP." }
        }
        val profiles = if (root.has("profiles")) {
            val array = root.getJSONArray("profiles")
            (0 until array.length()).map { parseProfile(array.getJSONObject(it)) }
        } else {
            listOf(parseProfile(root))
        }
        require(profiles.isNotEmpty()) { "File JSON tidak berisi profil." }
        return profiles
    }

    private fun profileToJson(profile: AudioProfile) = JSONObject()
        .put("appName", "RAFA AUDIO DSP")
        .put("appVersion", APP_VERSION)
        .put("profileName", profile.profileName)
        .put("deviceType", profile.deviceType)
        .put("exportedAt", System.currentTimeMillis())
        .put("presetName", profile.presetName)
        .put("eqBands", JSONArray(profile.eqBands.map { clamp(it, -12f, 12f).toDouble() }))
        .put("bassBoost", profile.bassBoost.coerceIn(0, 1000))
        .put("limiterThreshold", clamp(profile.limiterThreshold, -24f, 0f).toDouble())
        .put("preAmpGain", clamp(profile.preAmpGain, -12f, 12f).toDouble())

    private fun parseProfile(value: JSONObject): AudioProfile {
        require(value.optString("appName") == "RAFA AUDIO DSP") { "File bukan profil RAFA AUDIO DSP." }
        val bands = value.getJSONArray("eqBands")
        require(bands.length() == 10) { "Profil harus memiliki tepat 10 band EQ." }
        val deviceType = value.getString("deviceType")
        require(deviceType in OutputProfile.entries.map { it.storageKey }) { "Tipe perangkat tidak dikenal." }
        return AudioProfile(
            profileName = value.getString("profileName").ifBlank { "Imported" },
            deviceType = deviceType,
            presetName = value.optString("presetName", "Custom"),
            eqBands = (0 until bands.length()).map { clamp(bands.getDouble(it).toFloat(), -12f, 12f) },
            bassBoost = value.optInt("bassBoost", 0).coerceIn(0, 1000),
            limiterThreshold = clamp(value.optDouble("limiterThreshold", -1.0).toFloat(), -24f, 0f),
            preAmpGain = clamp(value.optDouble("preAmpGain", 0.0).toFloat(), -12f, 12f),
        )
    }

    private fun clamp(value: Float, minimum: Float, maximum: Float) = value.coerceIn(minimum, maximum)
}
