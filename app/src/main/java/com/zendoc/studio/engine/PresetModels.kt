package com.zendoc.studio.engine

import kotlinx.serialization.Serializable

@Serializable
enum class PresetType {
    PHOTO,
    SIGNATURE
}

@Serializable
data class FormPreset(
    val id: String,
    val label: String,
    val examTag: String,
    val type: PresetType,
    val width: Int,
    val height: Int,
    val minKb: Int,
    val maxKb: Int,
    val requiredDpi: Int? = 200,
    val supportsDopStrip: Boolean = false,
    val lastVerified: String = "",
    val sourceNote: String = "",
    val isCustom: Boolean = false
) {
    val minBytes: Int get() = minKb * 1024
    val maxBytes: Int get() = maxKb * 1024
}
