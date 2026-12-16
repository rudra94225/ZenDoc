package com.zendoc.studio.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zendoc.studio.engine.FormPreset
import com.zendoc.studio.engine.PresetType
import com.zendoc.studio.engine.ResizeResult
import com.zendoc.studio.platform.AndroidImageProcessor
import com.zendoc.studio.platform.LocalDataStore
import com.zendoc.studio.platform.MediaStoreSaver
import com.zendoc.studio.platform.PermissionAuditor
import com.zendoc.studio.platform.PrivacyAuditReport
import com.zendoc.studio.platform.ProcessingOptions
import com.zendoc.studio.platform.RecentExport
import com.zendoc.studio.platform.ThemePreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ZenScreen {
    HOME,
    EDITOR,
    PRIVACY
}

data class ZenUiState(
    val currentScreen: ZenScreen = ZenScreen.HOME,
    val presets: List<FormPreset> = emptyList(),
    val selectedPreset: FormPreset? = null,
    val activeMode: PresetType = PresetType.PHOTO,
    val originalBitmap: Bitmap? = null,
    val processedBitmap: Bitmap? = null,
    val resizeResult: ResizeResult? = null,
    val options: ProcessingOptions = ProcessingOptions(),
    val isProcessing: Boolean = false,
    val errorMessage: String? = null,
    val savedMessage: String? = null,
    val recentExports: List<RecentExport> = emptyList(),
    val privacyReport: PrivacyAuditReport? = null,
    val themePreference: ThemePreference = ThemePreference.AMOLED,
    val dynamicColor: Boolean = true,
    val reducedEffects: Boolean = false
)

class ZenDocViewModel(application: Application) : AndroidViewModel(application) {

    private val dataStore = LocalDataStore(application)
    private val processor = AndroidImageProcessor(application)

    private val _uiState = MutableStateFlow(ZenUiState())
    val uiState: StateFlow<ZenUiState> = _uiState.asStateFlow()

    private var processJob: Job? = null

    init {
        val presets = dataStore.loadAllPresets()
        val audit = PermissionAuditor.inspectSelf(application)
        _uiState.update {
            it.copy(
                presets = presets,
                selectedPreset = presets.firstOrNull { p -> p.type == PresetType.PHOTO } ?: presets.firstOrNull(),
                recentExports = dataStore.loadRecentExports(),
                privacyReport = audit,
                themePreference = dataStore.getThemePreference(),
                dynamicColor = dataStore.isDynamicColorEnabled(),
                reducedEffects = dataStore.isReducedEffectsEnabled()
            )
        }
    }

    fun navigateTo(screen: ZenScreen) {
        _uiState.update { it.copy(currentScreen = screen, errorMessage = null, savedMessage = null) }
    }

    fun startFlow(mode: PresetType, specificPreset: FormPreset? = null) {
        val currentPresets = _uiState.value.presets
        val chosen = specificPreset
            ?: currentPresets.firstOrNull { it.type == mode }
            ?: currentPresets.firstOrNull()

        _uiState.update {
            it.copy(
                activeMode = chosen?.type ?: mode,
                selectedPreset = chosen,
                options = ProcessingOptions(
                    allowSafeMinKbPadding = (chosen?.type ?: mode) == PresetType.SIGNATURE
                ),
                errorMessage = null,
                savedMessage = null
            )
        }
    }

    fun onImagePicked(uri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    currentScreen = ZenScreen.EDITOR,
                    isProcessing = true,
                    errorMessage = null,
                    savedMessage = null
                )
            }
            try {
                val decoded = withContext(Dispatchers.IO) {
                    processor.decodeOrientedSampled(uri)
                }
                _uiState.update { it.copy(originalBitmap = decoded) }
                reprocessCurrent(debounceMs = 0L)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        errorMessage = "Could not open image: ${e.localizedMessage ?: "Unsupported format"}"
                    )
                }
            }
        }
    }

    fun selectPreset(preset: FormPreset) {
        _uiState.update {
            it.copy(
                selectedPreset = preset,
                activeMode = preset.type,
                options = it.options.copy(
                    allowSafeMinKbPadding = preset.type == PresetType.SIGNATURE
                ),
                savedMessage = null
            )
        }
        reprocessCurrent(debounceMs = 0L)
    }

    fun rotate90() {
        _uiState.update {
            val nextRot = (it.options.rotationDegrees + 90) % 360
            it.copy(options = it.options.copy(rotationDegrees = nextRot), savedMessage = null)
        }
        reprocessCurrent(debounceMs = 0L)
    }

    fun updateDopOptions(enabled: Boolean, name: String, date: String) {
        _uiState.update {
            it.copy(
                options = it.options.copy(
                    addDopStrip = enabled,
                    candidateName = name,
                    photoDate = date
                ),
                savedMessage = null
            )
        }
        reprocessCurrent(debounceMs = 140L)
    }

    fun updateSignatureOptions(inkStrength: Float, autoCrop: Boolean, safePadding: Boolean) {
        _uiState.update {
            it.copy(
                options = it.options.copy(
                    inkStrength = inkStrength,
                    autoCropSignature = autoCrop,
                    allowSafeMinKbPadding = safePadding
                ),
                savedMessage = null
            )
        }
        reprocessCurrent(debounceMs = 120L)
    }

    fun addCustomPreset(preset: FormPreset) {
        val updated = dataStore.saveCustomPreset(preset)
        _uiState.update {
            it.copy(
                presets = updated,
                selectedPreset = preset.copy(isCustom = true),
                activeMode = preset.type
            )
        }
        if (_uiState.value.originalBitmap != null) {
            reprocessCurrent(debounceMs = 0L)
        }
    }

    fun deleteCustomPreset(id: String) {
        val updated = dataStore.deleteCustomPreset(id)
        val currentSelected = _uiState.value.selectedPreset
        val nextSelected = if (currentSelected?.id == id) {
            updated.firstOrNull { it.type == currentSelected.type } ?: updated.firstOrNull()
        } else {
            currentSelected
        }
        _uiState.update {
            it.copy(presets = updated, selectedPreset = nextSelected)
        }
        if (_uiState.value.originalBitmap != null && nextSelected != null) {
            reprocessCurrent(debounceMs = 0L)
        }
    }

    fun saveCurrentExport() {
        val state = _uiState.value
        val result = state.resizeResult ?: return
        val preset = state.selectedPreset ?: return

        viewModelScope.launch {
            try {
                val saved = withContext(Dispatchers.IO) {
                    MediaStoreSaver.saveJpegToGallery(
                        context = getApplication(),
                        jpegBytes = result.jpegBytes,
                        prefix = preset.examTag
                    )
                }
                val entry = RecentExport(
                    fileName = saved.displayName,
                    presetLabel = preset.label,
                    sizeKb = result.sizeKb,
                    dimensions = "${result.width}x${result.height}",
                    timestampMillis = System.currentTimeMillis()
                )
                val datedHistory = dataStore.addRecentExport(entry)
                _uiState.update {
                    it.copy(
                        recentExports = updatedHistory,
                        savedMessage = "Saved to Pictures/ZenDoc/${saved.displayName}"
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(errorMessage = "Save failed: ${e.localizedMessage ?: "Unknown error"}")
                }
            }
        }
    }

    fun createShareIntent(): Intent? {
        val state = _uiState.value
        val result = state.resizeResult ?: return null
        val preset = state.selectedPreset ?: return null
        return runCatching {
            MediaStoreSaver.buildShareIntent(
                context = getApplication(),
                jpegBytes = result.jpegBytes,
                prefix = preset.examTag
            )
        }.getOrNull()
    }

    fun setThemePreference(pref: ThemePreference) {
        dataStore.setThemePreference(pref)
        _uiState.update { it.copy(themePreference = pref) }
    }

    fun setDynamicColor(enabled: Boolean) {
        dataStore.setDynamicColorEnabled(enabled)
        _uiState.update { it.copy(dynamicColor = enabled) }
    }

    fun setReducedEffects(enabled: Boolean) {
        dataStore.setReducedEffectsEnabled(enabled)
        _uiState.update { it.copy(reducedEffects = enabled) }
    }

        private fun reprocessCurrent(debounceMs: Long = 0L) {
        val source = _uiState.value.originalBitmap ?: return
        val preset = _uiState.value.selectedPreset ?: return
        val options = _uiState.value.options

        processJob?.cancel()
        processJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            _uiState.update { it.copy(isProcessing = true, errorMessage = null) }

        processJob?.cancel()
        processJob = viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true, errorMessage = null) }
            try {
                val output = withContext(Dispatchers.Default) {
                    processor.processForPreset(source, preset, options)
                }
                _uiState.update {
                    it.copy(
                        processedBitmap = output.previewBitmap,
                        resizeResult = output.resizeResult,
                        isProcessing = false
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        errorMessage = "Processing error: ${e.localizedMessage ?: "Failed"}"
                    )
                }
            }
        }
    }
}
