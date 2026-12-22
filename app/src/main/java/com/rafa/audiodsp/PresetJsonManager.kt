package com.rafa.audiodsp

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

object PresetJsonManager {
    private const val APP_NAME = "RAFA AUDIO DSP"
    private const val APP_VERSION = BuildConfig.VERSION_NAME
    private const val SCHEMA_VERSION = 1
    private const val EQ_BAND_COUNT = 10

    private const val EQ_MIN_DB = -12f
    private const val EQ_MAX_DB = 12f
    private const val BASS_BOOST_MIN = 0
    private const val BASS_BOOST_MAX = 1000
    private const val LIMITER_MIN_DB = -24f
    private const val LIMITER_MAX_DB = 0f
    private const val PRE_AMP_MIN_DB = -12f
    private const val PRE_AMP_MAX_DB = 12f

    private val validDeviceTypes: Set<String> by lazy {
        OutputProfile.entries.mapTo(hashSetOf()) { it.storageKey }
    }

    fun exportSingle(profile: AudioProfile): String =
        profileToJson(profile)
            .put("schemaVersion", SCHEMA_VERSION)
            .toString(2)

    fun exportBackup(profiles: List<AudioProfile>): String {
        require(profiles.isNotEmpty()) { "Tidak ada profil untuk diekspor." }
        val profilesArray = JSONArray().apply {
            profiles.forEach { put(profileToJson(it)) }
        }
        return JSONObject()
            .put("schemaVersion", SCHEMA_VERSION)
            .put("appName", APP_NAME)
            .put("appVersion", APP_VERSION)
            .put("exportedAt", System.currentTimeMillis())
            .put("profiles", profilesArray)
            .toString(2)
    }

    fun importProfiles(json: String): List<AudioProfile> {
        require(json.isNotBlank()) { "Konten JSON kosong." }
        val root = try {
            JSONObject(json)
        } catch (e: JSONException) {
            throw IllegalArgumentException("Format JSON tidak valid: ${e.message}", e)
        }

        if (root.has("schemaVersion") && !root.isNull("schemaVersion")) {
            val schemaVersion = root.optInt("schemaVersion", -1)
            require(schemaVersion == SCHEMA_VERSION) {
                "Versi skema JSON tidak didukung ($schemaVersion)."
            }
        }

        val profiles = if (root.has("profiles") && !root.isNull("profiles")) {
            val appName = root.optString("appName", "")
            require(appName == APP_NAME) { "File backup bukan dari $APP_NAME." }
            val array = root.optJSONArray("profiles")
                ?: throw IllegalArgumentException("Field 'profiles' harus berupa array JSON.")
            require(array.length() > 0) { "File JSON tidak berisi profil." }
            (0 until array.length()).map { index ->
                val item = array.optJSONObject(index)
                    ?: throw IllegalArgumentException("Item profil pada indeks $index bukan objek JSON.")
                parseProfile(item, allowMissingAppName = true, fallbackAppName = appName)
            }
        } else {
            listOf(parseProfile(root, allowMissingAppName = false, fallbackAppName = null))
        }

        return profiles
    }

    private fun profileToJson(profile: AudioProfile): JSONObject {
        val eqArray = JSONArray().apply {
            profile.eqBands.forEach { gain ->
                val safeGain = sanitizeFloat(gain, defaultValue = 0f)
                put(clamp(safeGain, EQ_MIN_DB, EQ_MAX_DB).toDouble())
            }
        }
        val safeBassBoost = profile.bassBoost.coerceIn(BASS_BOOST_MIN, BASS_BOOST_MAX)
        val safeLimiter = clamp(
            sanitizeFloat(profile.limiterThreshold, defaultValue = -1f),
            LIMITER_MIN_DB,
            LIMITER_MAX_DB,
        ).toDouble()
        val safePreAmp = clamp(
            sanitizeFloat(profile.preAmpGain, defaultValue = 0f),
            PRE_AMP_MIN_DB,
            PRE_AMP_MAX_DB,
        ).toDouble()

        return JSONObject()
            .put("appName", APP_NAME)
            .put("appVersion", APP_VERSION)
            .put("profileName", profile.profileName)
            .put("deviceType", profile.deviceType)
            .put("exportedAt", System.currentTimeMillis())
            .put("presetName", profile.presetName)
            .put("eqBands", eqArray)
            .put("bassBoost", safeBassBoost)
            .put("limiterThreshold", safeLimiter)
            .put("preAmpGain", safePreAmp)
    }

    private fun parseProfile(
        value: JSONObject,
        allowMissingAppName: Boolean,
        fallbackAppName: String?,
    ): AudioProfile {
        val appName = value.optString("appName", "").ifBlank {
            if (allowMissingAppName) fallbackAppName.orEmpty() else ""
        }
        require(appName == APP_NAME) { "File bukan profil $APP_NAME." }

        val bands = value.optJSONArray("eqBands")
            ?: throw IllegalArgumentException("Field 'eqBands' wajib ada dan berupa array.")
        require(bands.length() == EQ_BAND_COUNT) {
            "Profil harus memiliki tepat $EQ_BAND_COUNT band EQ."
        }

        val deviceType = value.optString("deviceType", "").trim()
        require(deviceType in validDeviceTypes) { "Tipe perangkat tidak dikenal: $deviceType" }

        val eqBands = (0 until bands.length()).map { index ->
            val raw = bands.optDouble(index, 0.0)
            val sanitized = sanitizeDouble(raw, defaultValue = 0.0).toFloat()
            clamp(sanitized, EQ_MIN_DB, EQ_MAX_DB)
        }

        val profileName = value.optString("profileName", "Imported").trim().ifBlank { "Imported" }
        val presetName = value.optString("presetName", "Custom").trim().ifBlank { "Custom" }

        val bassBoost = value.optInt("bassBoost", 0).coerceIn(BASS_BOOST_MIN, BASS_BOOST_MAX)
        val limiterThreshold = clamp(
            sanitizeDouble(value.optDouble("limiterThreshold", -1.0), defaultValue = -1.0).toFloat(),
            LIMITER_MIN_DB,
            LIMITER_MAX_DB,
        )
        val preAmpGain = clamp(
            sanitizeDouble(value.optDouble("preAmpGain", 0.0), defaultValue = 0.0).toFloat(),
            PRE_AMP_MIN_DB,
            PRE_AMP_MAX_DB,
        )

        return AudioProfile(
            profileName = profileName,
            deviceType = deviceType,
            presetName = presetName,
            eqBands = eqBands,
            bassBoost = bassBoost,
            limiterThreshold = limiterThreshold,
            preAmpGain = preAmpGain,
        )
    }

    private fun sanitizeFloat(value: Float, defaultValue: Float): Float =
        if (value.isFinite()) value else defaultValue

    private fun sanitizeDouble(value: Double, defaultValue: Double): Double =
        if (value.isFinite()) value else defaultValue

    private fun clamp(value: Float, minimum: Float, maximum: Float): Float =
        value.coerceIn(minimum, maximum)
}
