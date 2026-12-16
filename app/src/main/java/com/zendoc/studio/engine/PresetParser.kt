package com.zendoc.studio.engine

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object PresetParser {
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    fun parseList(rawJson: String): List<FormPreset> {
        if (rawJson.isBlank()) return emptyList()
        return json.decodeFromString(rawJson)
    }

    fun encodeList(presets: List<FormPreset>): String {
        return json.encodeToString(presets)
    }
}
