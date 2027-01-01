package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.PreviewMode
import com.example.data.model.ProcessingConfig
import com.example.ui.components.GlassCard
import com.example.ui.components.PreviewViewport
import com.example.ui.components.RaisedActionButton
import com.example.ui.components.RaisedSecondaryButton
import com.example.ui.components.StatusBadge
import com.example.ui.theme.IrisViolet
import com.example.ui.theme.LockedEmerald
import com.example.ui.theme.MonoFont
import com.example.ui.theme.ObservatorySlate
import com.example.ui.theme.ReticleCyan
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.VoidBlack
import com.example.viewmodel.StudioUiState
import kotlin.math.roundToInt

private data class EditPreset(
    val label: String,
    val autoContrast: Boolean,
    val rgbBalance: Boolean,
    val sharpen: Float,
    val gamma: Float,
    val saturation: Float,
    val clipLow: Float,
    val clipHigh: Float
)

private val EDIT_PRESETS = listOf(
    EditPreset("Balanced", true, true, 0.55f, 1.08f, 1.12f, 0.6f, 99.6f),
    EditPreset("Crisp Detail", true, true, 0.95f, 1.04f, 1.16f, 0.8f, 99.5f),
    EditPreset("Soft Rings", true, true, 0.35f, 1.16f, 1.05f, 0.2f, 99.8f),
    EditPreset("High Contrast", true, true, 0.72f, 0.98f, 1.24f, 1.4f, 99.2f),
    EditPreset("Natural Raw", false, false, 0.0f, 1.00f, 1.00f, 0.0f, 100.0f)
)

/**
 * Dedicated image editing tab that keeps the stacked planetary image pinned in view
 * at the top (or side-by-side on tablets) while all adjustment controls scroll beneath it.
 */
@Composable
fun EditScreen(
    state: StudioUiState,
    onUpdateConfig: ((ProcessingConfig) -> ProcessingConfig, Boolean) -> Unit,
    onResetEnhancements: () -> Unit,
    onExportGallery: () -> Unit,
    onSaveAsPng: () -> Unit,
    onSharePng: () -> Unit,
    onRestackForDrizzle: () -> Unit,
    onGoToStudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    var editPreviewMode by remember { mutableStateOf(PreviewMode.STACKED) }
    val hasImage = state.processedBitmap != null && state.rawStackBitmap != null

    if (!hasImage) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            GlassCard(
                highlightGlow = SolarAmber,
                contentPadding = 28.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = SolarAmber,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.edit_empty_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.edit_empty_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = onGoToStudio,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ReticleCyan,
                            contentColor = VoidBlack
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("edit_go_studio_button")
                    ) {
                        Text("Open Studio")
                    }
                }
            }
        }
        return
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 720.dp

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                PinnedEditorPreview(
                    state = state,
                    previewMode = editPreviewMode,
                    onSelectPreviewMode = { editPreviewMode = it },
                    onReset = onResetEnhancements,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                EditorControlsList(
                    state = state,
                    onUpdateConfig = onUpdateConfig,
                    onExportGallery = onExportGallery,
                    onSaveAsPng = onSaveAsPng,
                    onSharePng = onSharePng,
                    onRestackForDrizzle = onRestackForDrizzle,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                // Pinned non-scrolling image preview occupying the upper portion of the screen
                PinnedEditorPreview(
                    state = state,
                    previewMode = editPreviewMode,
                    onSelectPreviewMode = { editPreviewMode = it },
                    onReset = onResetEnhancements,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.45f)
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp)
                )

                // Hairline separator between pinned preview and scrollable controls
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .height(1.dp)
                        .background(SurfaceBorder.copy(alpha = 0.7f))
                )

                // Scrollable controls beneath — image stays visible at all times!
                EditorControlsList(
                    state = state,
                    onUpdateConfig = onUpdateConfig,
                    onExportGallery = onExportGallery,
                    onSaveAsPng = onSaveAsPng,
                    onSharePng = onSharePng,
                    onRestackForDrizzle = onRestackForDrizzle,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(0.55f)
                )
            }
        }
    }
}

@Composable
private fun PinnedEditorPreview(
    state: StudioUiState,
    previewMode: PreviewMode,
    onSelectPreviewMode: (PreviewMode) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Live Image Editor",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                val sizeLabel = formatBytes(
                    state.lastSavedFileSizeBytes ?: state.telemetry?.estimatedPngBytes ?: 0L
                )
                val clipLabel = state.telemetry?.histogram?.let {
                    " • Lvl [${it.lowClipBin}–${it.highClipBin}]"
                }.orEmpty()
                Text(
                    text = "${state.telemetry?.cropWidth ?: 0}×${state.telemetry?.cropHeight ?: 0} • $sizeLabel$clipLabel",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                    color = ReticleCyan,
                    maxLines = 1
                )
            }

            IconButton(
                onClick = onReset,
                enabled = !state.isProcessing,
                modifier = Modifier.testTag("edit_reset_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Restore,
                    contentDescription = "Reset edits",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        // Constrained pinned viewport filling available height cleanly
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            PreviewViewport(
                isProcessing = state.isProcessing,
                previewMode = previewMode,
                livePreview = state.livePreview,
                rawReferenceBitmap = state.rawReferenceBitmap,
                rawStackBitmap = state.rawStackBitmap,
                processedBitmap = state.processedBitmap,
                enforceAspectRatio = false,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Compact view mode chips pinned right below the image (zero wrapping)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val modes = listOf(
                PreviewMode.STACKED to "Final",
                PreviewMode.COMPARE to "Compare",
                PreviewMode.CROPPED to "Raw Stack"
            )
            modes.forEach { (mode, label) ->
                val selected = previewMode == mode
                FilterChip(
                    selected = selected,
                    onClick = { onSelectPreviewMode(mode) },
                    label = {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ReticleCyan.copy(alpha = 0.22f),
                        selectedLabelColor = ReticleCyan,
                        containerColor = ObservatorySlate
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = SurfaceBorder,
                        selectedBorderColor = ReticleCyan.copy(alpha = 0.65f)
                    ),
                    modifier = Modifier.testTag("edit_mode_${mode.name.lowercase()}")
                )
            }
        }
    }
}

@Composable
private fun EditorControlsList(
    state: StudioUiState,
    onUpdateConfig: ((ProcessingConfig) -> ProcessingConfig, Boolean) -> Unit,
    onExportGallery: () -> Unit,
    onSaveAsPng: () -> Unit,
    onSharePng: () -> Unit,
    onRestackForDrizzle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val config = state.config
    val enabled = !state.isProcessing

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Quick Look Presets
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Quick Looks",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (state.isProcessing) {
                        StatusBadge(text = "STACKING", color = SolarAmber)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EDIT_PRESETS.forEach { preset ->
                        Surface(
                            onClick = {
                                if (enabled) {
                                    onUpdateConfig(
                                        {
                                            it.copy(
                                                autoContrast = preset.autoContrast,
                                                rgbAutoBalance = preset.rgbBalance,
                                                sharpenAmount = preset.sharpen,
                                                gamma = preset.gamma,
                                                saturation = preset.saturation,
                                                clipLowPercent = preset.clipLow,
                                                clipHighPercent = preset.clipHigh
                                            )
                                        },
                                        true
                                    )
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = ObservatorySlate,
                            border = BorderStroke(1.dp, SurfaceBorder),
                            modifier = Modifier.testTag("edit_preset_${preset.label.lowercase().replace(' ', '_')}")
                        ) {
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }
        }

        // Automated Contrast & White Balance
        item {
            GlassCard(contentPadding = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = SolarAmber, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Auto-Contrast & Balance",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))

                EditToggleRow(
                    label = "Automated Contrast Stretch",
                    subtitle = "Histogram black & white point leveling",
                    checked = config.autoContrast,
                    enabled = enabled,
                    testTag = "edit_toggle_auto_contrast",
                    onCheckedChange = { checked ->
                        onUpdateConfig({ it.copy(autoContrast = checked) }, true)
                    }
                )

                AnimatedVisibility(visible = config.autoContrast) {
                    Column(modifier = Modifier.padding(top = 4.dp)) {
                        EditSliderRow(
                            label = "Black Point Clip",
                            valueLabel = "%.1f%%".format(config.clipLowPercent),
                            value = config.clipLowPercent,
                            valueRange = 0f..5.0f,
                            enabled = enabled,
                            accent = SolarAmber,
                            onValueChange = { v -> onUpdateConfig({ it.copy(clipLowPercent = v) }, true) }
                        )
                        EditSliderRow(
                            label = "White Point Clip",
                            valueLabel = "%.1f%%".format(config.clipHighPercent),
                            value = config.clipHighPercent,
                            valueRange = 95.0f..100.0f,
                            enabled = enabled,
                            accent = SolarAmber,
                            onValueChange = { v -> onUpdateConfig({ it.copy(clipHighPercent = v) }, true) }
                        )
                    }
                }

                EditToggleRow(
                    label = "Planet RGB Auto-Balance",
                    subtitle = "Neutralize atmospheric color cast",
                    checked = config.rgbAutoBalance,
                    enabled = enabled,
                    testTag = "edit_toggle_rgb_balance",
                    onCheckedChange = { checked ->
                        onUpdateConfig({ it.copy(rgbAutoBalance = checked) }, true)
                    }
                )
            }
        }

        // Detail, Tone & Color
        item {
            GlassCard(contentPadding = 14.dp) {
                Text(
                    text = "Detail & Tone",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))

                EditSliderRow(
                    label = "Wavelet Sharpen",
                    valueLabel = "${(config.sharpenAmount * 100).roundToInt()}%",
                    value = config.sharpenAmount,
                    valueRange = 0f..1.4f,
                    enabled = enabled,
                    accent = ReticleCyan,
                    onValueChange = { v -> onUpdateConfig({ it.copy(sharpenAmount = v) }, true) }
                )

                EditSliderRow(
                    label = "Gamma",
                    valueLabel = "%.2f".format(config.gamma),
                    value = config.gamma,
                    valueRange = 0.6f..1.8f,
                    enabled = enabled,
                    accent = SolarAmber,
                    onValueChange = { v -> onUpdateConfig({ it.copy(gamma = v) }, true) }
                )

                EditSliderRow(
                    label = "Color Saturation",
                    valueLabel = "${(config.saturation * 100).roundToInt()}%",
                    value = config.saturation,
                    valueRange = 0.5f..1.8f,
                    enabled = enabled,
                    accent = IrisViolet,
                    onValueChange = { v -> onUpdateConfig({ it.copy(saturation = v) }, true) }
                )
            }
        }

        // Scientifically Faithful Upscaling (Drizzle / Lanczos-3)
        item {
            val applied = state.telemetry?.appliedUpscale ?: com.example.data.model.UpscaleMode.NONE
            val needsDrizzleRestack = config.upscaleMode.isDrizzle && applied != config.upscaleMode
            val canRestackSource = state.selectedUri != null || state.selectedFormat == "MP4 DEMO"
            GlassCard(
                highlightGlow = if (needsDrizzleRestack) IrisViolet else null,
                contentPadding = 14.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Upscale (Real Data Only)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    StatusBadge(
                        text = "NOW ${applied.shortLabel}",
                        color = if (applied.isDrizzle) LockedEmerald else ReticleCyan
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = config.upscaleMode.description + " • Zero AI hallucination",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    com.example.data.model.UpscaleMode.entries.forEach { mode ->
                        val selected = config.upscaleMode == mode
                        FilterChip(
                            selected = selected,
                            enabled = enabled,
                            onClick = { onUpdateConfig({ it.copy(upscaleMode = mode) }, true) },
                            label = {
                                Text(
                                    text = mode.shortLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = IrisViolet.copy(alpha = 0.24f),
                                selectedLabelColor = IrisViolet,
                                containerColor = ObservatorySlate
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = SurfaceBorder,
                                selectedBorderColor = IrisViolet.copy(alpha = 0.65f)
                            ),
                            modifier = Modifier.testTag("edit_upscale_${mode.name.lowercase()}")
                        )
                    }
                }
                if (needsDrizzleRestack && canRestackSource) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Previewing via Lanczos-3. Re-stack raw frames for true sub-pixel Drizzle detail.",
                        style = MaterialTheme.typography.bodySmall,
                        color = IrisViolet
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    RaisedSecondaryButton(
                        text = "Re-Stack w/ ${config.upscaleMode.label}",
                        accentColor = IrisViolet,
                        enabled = enabled,
                        onClick = onRestackForDrizzle,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_restack_drizzle_button")
                    )
                }
            }
        }

        // Export Format & Spacious 3D Export Buttons (zero squishing!)
        item {
            GlassCard(contentPadding = 14.dp) {
                EditToggleRow(
                    label = "Uncompressed PNG Export",
                    subtitle = "Zero-compression zlib stored RGB PNG",
                    checked = config.uncompressedPng,
                    enabled = enabled,
                    testTag = "edit_toggle_uncompressed_png",
                    onCheckedChange = { checked ->
                        onUpdateConfig({ it.copy(uncompressedPng = checked) }, true)
                    }
                )
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    RaisedActionButton(
                        text = if (config.uncompressedPng) "Export Uncompressed PNG" else stringResource(R.string.action_export_png),
                        icon = Icons.Rounded.Download,
                        accentColor = ReticleCyan,
                        contentColor = VoidBlack,
                        enabled = !state.isExporting && !state.isProcessing,
                        loading = state.isExporting,
                        onClick = onExportGallery,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_export_png_button")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RaisedSecondaryButton(
                            text = "Save As…",
                            icon = Icons.Rounded.SaveAlt,
                            accentColor = ReticleCyan,
                            enabled = !state.isProcessing,
                            onClick = onSaveAsPng,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("edit_save_as_button")
                        )

                        RaisedSecondaryButton(
                            text = stringResource(R.string.action_share),
                            icon = Icons.Rounded.Share,
                            accentColor = LockedEmerald,
                            enabled = !state.isProcessing,
                            onClick = onSharePng,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("edit_share_button")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditToggleRow(
    label: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = VoidBlack,
                checkedTrackColor = ReticleCyan
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun EditSliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    accent: Color,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont),
                color = accent
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = SurfaceBorder
            )
        )
    }
}
