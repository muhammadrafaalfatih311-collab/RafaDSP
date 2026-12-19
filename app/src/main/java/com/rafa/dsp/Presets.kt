package com.rafa.dsp

import org.json.JSONObject

object Presets {
    private val flat = List(15) { 0f }
    private val bass = listOf(5f, 4f, 3f, 2f, 1f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)
    private val vocal = listOf(0f, 0f, 0f, 0f, 0f, -1f, -1f, 0f, 2f, 3f, 2f, 1f, 0f, 0f, 0f)

    val builtInJson: Map<String, String> = mapOf(
        "Flat" to encode("Flat", flat),
        "Bass Boost" to encode("Bass Boost", bass),
        "Vocal" to encode("Vocal", vocal),
        "Live PA" to encode("Live PA", flat),
        "Mastering" to encode("Mastering", flat)
    )

    fun decode(json: String): Pair<String, List<Float>> {
        val obj = JSONObject(json)
        val array = obj.getJSONArray("eqDb")
        require(array.length() == 15) { "Preset must contain 15 EQ bands" }
        val gains = List(array.length()) { array.getDouble(it).toFloat().coerceIn(-15f, 15f) }
        return obj.getString("name") to gains
    }

    private fun encode(name: String, gains: List<Float>) = JSONObject()
        .put("name", name)
        .put("eqDb", org.json.JSONArray(gains))
        .put("crossoversHz", org.json.JSONArray(listOf(120, 4000)))
        .put("limiterCeilingDb", -1.0)
        .put("limiterReleaseMs", 100.0)
        .put("limiterLookaheadMs", 3.0)
        .toString()
}
