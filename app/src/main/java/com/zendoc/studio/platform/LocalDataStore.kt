package com.zendoc.studio.platform

import android.content.Context
import com.zendoc.studio.engine.FormPreset
import com.zendoc.studio.engine.PresetParser
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class RecentExport(
    val fileName: String,
    val presetLabel: String,
    val sizeKb: Double,
    val dimensions: String,
    val timestampMillis: Long
)

enum class ThemePreference {
    AMOLED,
    DARK,
    LIGHT,
    SYSTEM
}

class LocalDataStore(private val context: Context) {

    private val prefs = context.getSharedPreferences("zendoc_prefs", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    fun loadAllPresets(): List<FormPreset> {
        val builtInRaw = context.assets.open("presets.json").bufferedReader().use { it.readText() }
        val builtIn = PresetParser.parseList(builtInRaw)
        val custom = loadCustomPresets()
        return custom + builtIn
    }

    fun loadCustomPresets(): List<FormPreset> {
        val raw = prefs.getString(KEY_CUSTOM_PRESETS, null) ?: return emptyList()
        return runCatching { PresetParser.parseList(raw) }.getOrDefault(emptyList())
    }

    fun saveCustomPreset(preset: FormPreset): List<FormPreset> {
        val updated = listOf(preset.copy(isCustom = true)) + loadCustomPresets().filterNot { it.id == preset.id }
        prefs.edit().putString(KEY_CUSTOM_PRESETS, PresetParser.encodeList(updated)).apply()
        return loadAllPresets()
    }

    fun deleteCustomPreset(id: String): List<FormPreset> {
        val updated = loadCustomPresets().filterNot { it.id == id }
        prefs.edit().putString(KEY_CUSTOM_PRESETS, PresetParser.encodeList(updated)).apply()
        return loadAllPresets()
    }

    fun loadRecentExports(): List<RecentExport> {
        val raw = prefs.getString(KEY_RECENT_EXPORTS, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<RecentExport>>(raw) }.getOrDefault(emptyList())
    }

    fun addRecentExport(item: RecentExport): List<RecentExport> {
        val updated = (listOf(item) + loadRecentExports()).take(8)
        prefs.edit().putString(KEY_RECENT_EXPORTS, json.encodeToString(updated)).apply()
        return updated
    }

    fun getThemePreference(): ThemePreference {
        val name = prefs.getString(KEY_THEME, ThemePreference.AMOLED.name)
        return runCatching { ThemePreference.valueOf(name ?: ThemePreference.AMOLED.name) }
            .getOrDefault(ThemePreference.AMOLED)
    }

    fun setThemePreference(theme: ThemePreference) {
        prefs.edit().putString(KEY_THEME, theme.name).apply()
    }

    fun isDynamicColorEnabled(): Boolean = prefs.getBoolean(KEY_DYNAMIC_COLOR, true)

    fun setDynamicColorEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DYNAMIC_COLOR, enabled).apply()
    }

    fun isReducedEffectsEnabled(): Boolean = prefs.getBoolean(KEY_REDUCED_EFFECTS, false)

    fun setReducedEffectsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_REDUCED_EFFECTS, enabled).apply()
    }

    private companion object {
        const val KEY_CUSTOM_PRESETS = "custom_presets_json"
        const val KEY_RECENT_EXPORTS = "recent_exports_json"
        const val KEY_THEME = "theme_pref"
        const val KEY_DYNAMIC_COLOR = "dynamic_color"
        const val KEY_REDUCED_EFFECTS = "reduced_effects"
    }
}
