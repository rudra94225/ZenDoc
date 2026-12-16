@file:OptIn(ExperimentalMaterial3Api::class)

package com.zendoc.studio.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.zendoc.studio.engine.FormPreset
import com.zendoc.studio.engine.PresetType
import com.zendoc.studio.engine.ResizeStatus
import com.zendoc.studio.ui.ZenUiState
import com.zendoc.studio.ui.components.BeforeAfterSlider
import java.util.Locale
import java.util.UUID

@Composable
fun EditorScreen(
    state: ZenUiState,
    onBack: () -> Unit,
    onChangeImage: () -> Unit,
    onSelectPreset: (FormPreset) -> Unit,
    onRotate90: () -> Unit,
    onUpdateDop: (Boolean, String, String) -> Unit,
    onUpdateSignature: (Float, Boolean, Boolean) -> Unit,
    onAddCustomPreset: (FormPreset) -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var showPresetSheet by remember { mutableStateOf(false) }
    var showCustomDialog by remember { mutableStateOf(false) }

    val preset = state.selectedPreset

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = preset?.label ?: "Editor",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        if (preset != null) {
                            Text(
                                text = "${preset.width}×${preset.height} px • ${preset.minKb}–${preset.maxKb} KB • ${preset.requiredDpi ?: 200} DPI",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onRotate90) {
                        Icon(Icons.Rounded.RotateRight, contentDescription = "Rotate 90 degrees")
                    }
                    IconButton(onClick = onChangeImage) {
                        Icon(Icons.Rounded.Image, contentDescription = "Pick another image")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 3.dp,
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                    contentAlignment = Alignment.Center
                ) {
                    val btnPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                    Row(
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { showPresetSheet = true },
                            contentPadding = btnPadding,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Preset", maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onShare()
                            },
                            enabled = state.resizeResult != null && !state.isProcessing,
                            contentPadding = btnPadding,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Share", maxLines = 1, softWrap = false)
                        }
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onSave()
                            },
                            enabled = state.resizeResult != null && !state.isProcessing,
                            contentPadding = btnPadding,
                            modifier = Modifier.weight(1.1f)
                        ) {
                            Icon(Icons.Rounded.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Save", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Before / After Preview Box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val before = state.originalBitmap
                    val after = state.processedBitmap
                    if (before != null && after != null) {
                        BeforeAfterSlider(
                            beforeBitmap = before,
                            afterBitmap = after,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (state.isProcessing) {
                        CircularProgressIndicator()
                    } else {
                        Text(
                            text = "Select an image to preview",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (state.isProcessing && before != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Black.copy(alpha = 0.7f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Text("Optimizing...", color = Color.White, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                // Live KB Meter & Badges
                val result = state.resizeResult
                if (result != null && preset != null) {
                    KbMeterCard(
                        sizeKb = result.sizeKb,
                        minKb = preset.minKb,
                        maxKb = preset.maxKb,
                        qualityUsed = result.qualityUsed,
                        dpi = result.dpiApplied,
                        status = result.status
                    )
                }

                // Saved Confirmation / Error banner
                if (state.savedMessage != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = state.savedMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                if (state.errorMessage != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = state.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // Mode-specific controls
                if (preset?.type == PresetType.PHOTO) {
                    PhotoControlsCard(
                        addDop = state.options.addDopStrip,
                        name = state.options.candidateName,
                        date = state.options.photoDate,
                        onUpdate = onUpdateDop
                    )
                } else if (preset?.type == PresetType.SIGNATURE) {
                    SignatureControlsCard(
                        inkStrength = state.options.inkStrength,
                        autoCrop = state.options.autoCropSignature,
                        safePadding = state.options.allowSafeMinKbPadding,
                        onUpdate = onUpdateSignature
                    )
                }

                // Preset Source & Verification Note
                if (preset != null && preset.sourceNote.isNotBlank()) {
                    Text(
                        text = "Spec note (verified ${preset.lastVerified.ifBlank { "custom" }}): ${preset.sourceNote}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showPresetSheet) {
        PresetPickerSheet(
            presets = state.presets,
            selectedId = preset?.id,
            onDismiss = { showPresetSheet = false },
            onSelect = {
                onSelectPreset(it)
                showPresetSheet = false
            },
            onDeleteCustom = onDeleteCustomPreset,
            onOpenCreateCustom = {
                showPresetSheet = false
                showCustomDialog = true
            }
        )
    }

    if (showCustomDialog) {
        CreateCustomPresetDialog(
            defaultType = preset?.type ?: state.activeMode,
            onDismiss = { showCustomDialog = false },
            onCreate = {
                onAddCustomPreset(it)
                showCustomDialog = false
            }
        )
    }
}

@Composable
private fun KbMeterCard(
    sizeKb: Double,
    minKb: Int,
    maxKb: Int,
    qualityUsed: Int,
    dpi: Int?,
    status: ResizeStatus
) {
    val isOk = status == ResizeStatus.IN_RANGE || status == ResizeStatus.PADDED_TO_MIN_KB
    val statusText = when (status) {
        ResizeStatus.IN_RANGE -> "In Target Range ✓"
        ResizeStatus.PADDED_TO_MIN_KB -> "In Range (Safe Min-KB Padded) ✓"
        ResizeStatus.BELOW_MIN_FIXED_DIMENSIONS -> "Below Min KB (Enable Safe Padding for fixed px)"
        ResizeStatus.ABOVE_MAX_EVEN_AT_MIN_QUALITY -> "Above Max KB even at min quality"
    }
    val progress = (sizeKb / maxKb.coerceAtLeast(1)).toFloat().coerceIn(0f, 1f)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (isOk) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = if (isOk) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f KB", sizeKb),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "Target $minKb–$maxKb KB",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                color = if (isOk) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = if (isOk) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
                Text(
                    text = "Quality $qualityUsed • ${dpi ?: "-"} DPI • EXIF & GPS Stripped",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PhotoControlsCard(
    addDop: Boolean,
    name: String,
    date: String,
    onUpdate: (Boolean, String, String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Name + Date of Photo (DOP) Strip",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Adds a crisp white bottom strip for SSC / NEET / Railways forms",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = addDop,
                    onCheckedChange = { onUpdate(it, name, date) }
                )
            }

            if (addDop) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { onUpdate(true, it, date) },
                    label = { Text("Candidate Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = date,
                    onValueChange = { onUpdate(true, name, it) },
                    label = { Text("Date of Photo (e.g. 16-12-2026)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun SignatureControlsCard(
    inkStrength: Float,
    autoCrop: Boolean,
    safePadding: Boolean,
    onUpdate: (Float, Boolean, Boolean) -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Signature Shadow Cleaner",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Ink Threshold", style = MaterialTheme.typography.labelMedium)
                    Text(
                        text = "${(inkStrength * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = inkStrength,
                    onValueChange = { onUpdate(it, autoCrop, safePadding) },
                    valueRange = 0.05f..0.32f
                )
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Auto-Crop to Ink Bounds", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Removes excess blank paper around signature",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = autoCrop,
                    onCheckedChange = { onUpdate(inkStrength, it, safePadding) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Safe Min-KB Padding", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Ensures crisp B&W signatures meet strict 10-20 KB floors without changing px",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = safePadding,
                    onCheckedChange = { onUpdate(inkStrength, autoCrop, it) }
                )
            }
        }
    }
}

@Composable
private fun PresetPickerSheet(
    presets: List<FormPreset>,
    selectedId: String?,
    onDismiss: () -> Unit,
    onSelect: (FormPreset) -> Unit,
    onDeleteCustom: (String) -> Unit,
    onOpenCreateCustom: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(presets, query) {
        if (query.isBlank()) presets
        else presets.filter {
            it.label.contains(query, ignoreCase = true) ||
                it.examTag.contains(query, ignoreCase = true)
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Select Form Preset",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                FilledTonalButton(onClick = onOpenCreateCustom) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Custom")
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                placeholder = { Text("Search UPSC, SSC, NEET, PAN...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            LazyColumn(
                modifier = Modifier.height(360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.id }) { preset ->
                    val isSelected = preset.id == selectedId
                    Card(
                        onClick = { onSelect(preset) },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${preset.width}×${preset.height} px • ${preset.minKb}–${preset.maxKb} KB • ${preset.requiredDpi ?: 200} DPI",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (preset.isCustom) {
                                IconButton(onClick = { onDeleteCustom(preset.id) }) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete custom preset"
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun CreateCustomPresetDialog(
    defaultType: PresetType,
    onDismiss: () -> Unit,
    onCreate: (FormPreset) -> Unit
) {
    var label by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(defaultType) }
    var widthStr by remember { mutableStateOf(if (defaultType == PresetType.PHOTO) "276" else "315") }
    var heightStr by remember { mutableStateOf(if (defaultType == PresetType.PHOTO) "354" else "157") }
    var minKbStr by remember { mutableStateOf("20") }
    var maxKbStr by remember { mutableStateOf("50") }
    var dpiStr by remember { mutableStateOf("200") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Custom Preset") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = type == PresetType.PHOTO,
                        onClick = { type = PresetType.PHOTO },
                        label = { Text("Photo") }
                    )
                    FilterChip(
                        selected = type == PresetType.SIGNATURE,
                        onClick = { type = PresetType.SIGNATURE },
                        label = { Text("Signature") }
                    )
                }
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Preset Name (e.g. State PSC Photo)") },
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = widthStr,
                        onValueChange = { widthStr = it.filter(Char::isDigit) },
                        label = { Text("Width px") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = heightStr,
                        onValueChange = { heightStr = it.filter(Char::isDigit) },
                        label = { Text("Height px") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = minKbStr,
                        onValueChange = { minKbStr = it.filter(Char::isDigit) },
                        label = { Text("Min KB") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = maxKbStr,
                        onValueChange = { maxKbStr = it.filter(Char::isDigit) },
                        label = { Text("Max KB") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                OutlinedTextField(
                    value = dpiStr,
                    onValueChange = { dpiStr = it.filter(Char::isDigit) },
                    label = { Text("DPI (optional, e.g. 200 or 300)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val w = widthStr.toIntOrNull()?.coerceIn(40, 4000) ?: 300
                    val h = heightStr.toIntOrNull()?.coerceIn(40, 4000) ?: 400
                    val minKb = minKbStr.toIntOrNull()?.coerceIn(1, 5000) ?: 10
                    val maxKb = maxKbStr.toIntOrNull()?.coerceIn(minKb, 10000) ?: maxOf(minKb, 50)
                    val dpi = dpiStr.toIntOrNull()?.coerceIn(72, 1200)
                    onCreate(
                        FormPreset(
                            id = "custom-${UUID.randomUUID()}",
                            label = label.ifBlank { "Custom ${type.name.lowercase().replaceFirstChar(Char::uppercase)}" },
                            examTag = "CUSTOM",
                            type = type,
                            width = w,
                            height = h,
                            minKb = minKb,
                            maxKb = maxKb,
                            requiredDpi = dpi,
                            supportsDopStrip = type == PresetType.PHOTO,
                            lastVerified = "User custom",
                            sourceNote = "Created locally by you.",
                            isCustom = true
                        )
                    )
                }
            ) {
                Text("Save Preset")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
