package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.OfflineBolt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideoFile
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.PreviewMode
import com.example.data.model.ProcessingConfig
import com.example.data.model.ProcessingStage
import com.example.data.model.StackMode
import com.example.engine.SyntheticDemoGenerator
import com.example.ui.components.GlassCard
import com.example.ui.components.PipelineProgressCard
import com.example.ui.components.PreviewViewport
import com.example.ui.components.RaisedActionBanner
import com.example.ui.components.RaisedActionButton
import com.example.ui.components.RaisedSecondaryButton
import com.example.ui.components.StatusBadge
import com.example.ui.components.TelemetryPill
import com.example.ui.theme.ErrorCoral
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

@Composable
fun StudioScreen(
    state: StudioUiState,
    onPickVideo: () -> Unit,
    onRunDemo: (SyntheticDemoGenerator.DemoTarget) -> Unit,
    onStartStack: () -> Unit,
    onCancelStack: () -> Unit,
    onSelectPreviewMode: (PreviewMode) -> Unit,
    onUpdateConfig: ((ProcessingConfig) -> ProcessingConfig, Boolean) -> Unit,
    onResetEnhancements: () -> Unit,
    onExportGallery: () -> Unit,
    onSaveAsPng: () -> Unit,
    onSharePng: () -> Unit,
    onOpenEdit: () -> Unit,
    onOpenGraphs: () -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasMedia = state.isProcessing || state.processedBitmap != null || state.selectedUri != null || state.selectedName != null

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Brand Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusBadge(
                                text = "OFFLINE",
                                color = LockedEmerald,
                                icon = Icons.Rounded.OfflineBolt
                            )
                        }
                        Text(
                            text = stringResource(R.string.studio_tagline),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (hasMedia) {
                        IconButton(
                            onClick = onPickVideo,
                            modifier = Modifier.testTag("studio_pick_video_icon")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = stringResource(R.string.action_import_video),
                                tint = ReticleCyan,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }

            // Empty First-Light Hero Experience
            if (!hasMedia) {
                item {
                    HeroOnboardingCard(
                        onPickVideo = onPickVideo,
                        onRunDemo = onRunDemo
                    )
                }

                item {
                    PipelineOverviewCard()
                }
            } else {
                // Active Video Header Chip
                item {
                    GlassCard(contentPadding = 12.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = ReticleCyan.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, ReticleCyan.copy(alpha = 0.35f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VideoFile,
                                        contentDescription = null,
                                        tint = ReticleCyan,
                                        modifier = Modifier
                                            .padding(8.dp)
                                            .size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = state.selectedName ?: "Planetary Capture",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                    val scanTag = if (state.config.scanAllFrames) "All Frames" else "Cap ${state.config.maxFramesToScan}"
                                    Text(
                                        text = "${state.selectedFormat ?: "VIDEO"} • $scanTag • Top ${state.config.keepTopPercent}%",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (state.isProcessing) {
                                TextButton(
                                    onClick = onCancelStack,
                                    modifier = Modifier.testTag("studio_cancel_button")
                                ) {
                                    Text(stringResource(R.string.action_cancel), color = ErrorCoral)
                                }
                            } else {
                                TextButton(
                                    onClick = onStartStack,
                                    modifier = Modifier.testTag("studio_restack_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = stringResource(R.string.content_desc_reprocess),
                                        tint = ReticleCyan,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Re-Stack", color = ReticleCyan)
                                }
                            }
                        }
                    }
                }

                // Error Banner
                item {
                    AnimatedVisibility(visible = state.errorMessage != null) {
                        GlassCard(
                            borderColor = ErrorCoral.copy(alpha = 0.55f),
                            highlightGlow = ErrorCoral,
                            contentPadding = 12.dp
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = state.errorMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ErrorCoral,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = onClearError) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.content_desc_close),
                                        tint = ErrorCoral,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Live Preview / Result Viewport
                item {
                    PreviewViewport(
                        isProcessing = state.isProcessing,
                        previewMode = state.previewMode,
                        livePreview = state.livePreview,
                        rawReferenceBitmap = state.rawReferenceBitmap,
                        rawStackBitmap = state.rawStackBitmap,
                        processedBitmap = state.processedBitmap
                    )
                }

                // Preview Mode Switcher (horizontally scrollable, zero wrapping)
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val modes = if (state.isProcessing) {
                            listOf(PreviewMode.RAW_TRACKING to "Live Track", PreviewMode.CROPPED to "Crop")
                        } else {
                            listOf(
                                PreviewMode.STACKED to "Stacked",
                                PreviewMode.COMPARE to "Compare",
                                PreviewMode.CROPPED to "Raw Stack",
                                PreviewMode.RAW_TRACKING to "Best 1x"
                            )
                        }
                        modes.forEach { (mode, label) ->
                            val selected = state.previewMode == mode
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
                                modifier = Modifier.testTag("preview_mode_${mode.name.lowercase()}")
                            )
                        }
                    }
                }

                // Pipeline Progress Bar
                if (state.isProcessing || state.stage == ProcessingStage.COMPLETED) {
                    item {
                        PipelineProgressCard(
                            stage = state.stage,
                            progress = state.progress,
                            statusText = state.statusText
                        )
                    }
                }

                // Telemetry Summary Pills + Graphs Shortcut
                val telemetry = state.telemetry
                if (telemetry != null && !state.isProcessing) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TelemetryPill(
                                label = "Stacked",
                                value = "${telemetry.keptFrames}/${telemetry.scannedFrames}",
                                accent = LockedEmerald,
                                modifier = Modifier.weight(1f)
                            )
                            TelemetryPill(
                                label = "SNR Gain",
                                value = "+${"%.1f".format(telemetry.snrGainDb)}dB",
                                accent = ReticleCyan,
                                modifier = Modifier.weight(1f)
                            )
                            TelemetryPill(
                                label = "Peak Q",
                                value = "%.0f".format(telemetry.peakSharpness),
                                accent = SolarAmber,
                                modifier = Modifier.weight(1f)
                            )
                            TelemetryPill(
                                label = "PNG",
                                value = formatBytes(state.lastSavedFileSizeBytes ?: telemetry.estimatedPngBytes),
                                accent = IrisViolet,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Export Action Block (spacious 2-row 3D buttons — zero squishing)
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            RaisedActionButton(
                                text = if (state.config.uncompressedPng) "Export Uncompressed PNG" else stringResource(R.string.action_export_png),
                                icon = Icons.Rounded.Download,
                                accentColor = ReticleCyan,
                                contentColor = VoidBlack,
                                enabled = !state.isExporting,
                                loading = state.isExporting,
                                onClick = onExportGallery,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("export_png_button")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                RaisedSecondaryButton(
                                    text = "Save As…",
                                    icon = Icons.Rounded.SaveAlt,
                                    accentColor = ReticleCyan,
                                    onClick = onSaveAsPng,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("save_as_png_button")
                                )

                                RaisedSecondaryButton(
                                    text = stringResource(R.string.action_share),
                                    icon = Icons.Rounded.Share,
                                    accentColor = LockedEmerald,
                                    onClick = onSharePng,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("share_png_button")
                                )
                            }
                        }
                    }

                    // Quick Jump to Live Image Editor & Alignment Graphs
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            RaisedActionBanner(
                                title = "Edit & Auto-Contrast",
                                subtitle = "Pinned preview • Levels & sharpen",
                                actionLabel = "Adjust",
                                icon = Icons.Rounded.Tune,
                                accent = SolarAmber,
                                onClick = onOpenEdit,
                                modifier = Modifier.testTag("open_edit_banner")
                            )

                            RaisedActionBanner(
                                title = "Alignment & Sharpness Graphs",
                                subtitle = "Drift ${"%.1f".format(telemetry.meanDriftPx)}px • Top ${telemetry.keepPercent}%",
                                actionLabel = "Inspect",
                                icon = Icons.Rounded.GraphicEq,
                                accent = IrisViolet,
                                onClick = onOpenGraphs,
                                modifier = Modifier.testTag("open_graphs_banner")
                            )
                        }
                    }
                }
            }

            // Lucky Imaging Stacking Parameters
            item {
                StackingParametersCard(
                    config = state.config,
                    enabled = !state.isProcessing,
                    onUpdateConfig = onUpdateConfig
                )
            }
        }
    }
}

@Composable
private fun HeroOnboardingCard(
    onPickVideo: () -> Unit,
    onRunDemo: (SyntheticDemoGenerator.DemoTarget) -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_observatory_hero)
    } else null

    val heroShape = RoundedCornerShape(26.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 16.dp,
                shape = heroShape,
                ambientColor = Color.Black,
                spotColor = ReticleCyan.copy(alpha = 0.35f)
            ),
        shape = heroShape,
        border = BorderStroke(
            1.3.dp,
            Brush.verticalGradient(
                listOf(
                    ReticleCyan.copy(alpha = 0.55f),
                    SurfaceBorder.copy(alpha = 0.55f),
                    Color.Black.copy(alpha = 0.85f)
                )
            )
        ),
        color = VoidBlack
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            ) {
                AsyncImage(
                    model = R.drawable.img_observatory_hero,
                    contentDescription = stringResource(R.string.content_desc_hero_banner),
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    VoidBlack.copy(alpha = 0.90f),
                                    VoidBlack.copy(alpha = 0.55f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                        .fillMaxWidth(0.76f)
                ) {
                    Text(
                        text = stringResource(R.string.studio_empty_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.supported_formats),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                        color = ReticleCyan
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF17233B), ObservatorySlate, Color(0xFF0A101D))
                        )
                    )
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.studio_empty_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                RaisedActionButton(
                    text = stringResource(R.string.action_import_video),
                    icon = Icons.Rounded.FolderOpen,
                    accentColor = ReticleCyan,
                    contentColor = VoidBlack,
                    onClick = onPickVideo,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hero_import_video_button")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RaisedSecondaryButton(
                        text = "Jupiter Demo",
                        icon = Icons.Rounded.PlayArrow,
                        accentColor = SolarAmber,
                        onClick = { onRunDemo(SyntheticDemoGenerator.DemoTarget.JUPITER) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("demo_jupiter_button")
                    )
                    RaisedSecondaryButton(
                        text = "Saturn Demo",
                        icon = Icons.Rounded.PlayArrow,
                        accentColor = IrisViolet,
                        onClick = { onRunDemo(SyntheticDemoGenerator.DemoTarget.SATURN) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("demo_saturn_button")
                    )
                }
            }
        }
    }
}

@Composable
private fun PipelineOverviewCard() {
    GlassCard(contentPadding = 16.dp) {
        Text(
            text = "Lucky Imaging Pipeline",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(10.dp))
        val steps = listOf(
            "01" to "Locate & crop the planetary disk in every MP4/MTS frame",
            "02" to "Sub-pixel centroid tracking cancels mount drift & wobble",
            "03" to "Rank sharpness via Laplacian variance + Sobel gradient",
            "04" to "Stack top 25% clearest frames & auto-level contrast",
            "05" to "Export true uncompressed RGB PNG directly on-device"
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            steps.forEach { (num, desc) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(ReticleCyan.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = num,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                            color = ReticleCyan
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = desc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun AutoContrastControlsCard(
    config: ProcessingConfig,
    enabled: Boolean,
    onUpdateConfig: ((ProcessingConfig) -> ProcessingConfig, Boolean) -> Unit,
    onReset: () -> Unit
) {
    GlassCard(contentPadding = 16.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = SolarAmber, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Contrast & Wavelet Finish",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            TextButton(onClick = onReset, enabled = enabled) {
                Text("Reset", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        ToggleSettingRow(
            label = "Automated Contrast Stretch",
            subtitle = "Histogram black/white point leveling",
            checked = config.autoContrast,
            enabled = enabled,
            testTag = "toggle_auto_contrast",
            onCheckedChange = { checked ->
                onUpdateConfig({ it.copy(autoContrast = checked) }, true)
            }
        )

        ToggleSettingRow(
            label = "Planet RGB Auto-Balance",
            subtitle = "Neutralize atmospheric color cast",
            checked = config.rgbAutoBalance,
            enabled = enabled,
            testTag = "toggle_rgb_balance",
            onCheckedChange = { checked ->
                onUpdateConfig({ it.copy(rgbAutoBalance = checked) }, true)
            }
        )

        Spacer(modifier = Modifier.height(8.dp))

        LabeledSlider(
            label = "Wavelet Sharpen",
            valueLabel = "${(config.sharpenAmount * 100).roundToInt()}%",
            value = config.sharpenAmount,
            valueRange = 0f..1.4f,
            enabled = enabled,
            accent = ReticleCyan,
            onValueChange = { v -> onUpdateConfig({ it.copy(sharpenAmount = v) }, false) },
            onValueChangeFinished = { onUpdateConfig({ it }, true) }
        )

        LabeledSlider(
            label = "Gamma",
            valueLabel = "%.2f".format(config.gamma),
            value = config.gamma,
            valueRange = 0.6f..1.8f,
            enabled = enabled,
            accent = SolarAmber,
            onValueChange = { v -> onUpdateConfig({ it.copy(gamma = v) }, false) },
            onValueChangeFinished = { onUpdateConfig({ it }, true) }
        )

        LabeledSlider(
            label = "Color Saturation",
            valueLabel = "${(config.saturation * 100).roundToInt()}%",
            value = config.saturation,
            valueRange = 0.5f..1.8f,
            enabled = enabled,
            accent = IrisViolet,
            onValueChange = { v -> onUpdateConfig({ it.copy(saturation = v) }, false) },
            onValueChangeFinished = { onUpdateConfig({ it }, true) }
        )
    }
}

@Composable
private fun StackingParametersCard(
    config: ProcessingConfig,
    enabled: Boolean,
    onUpdateConfig: ((ProcessingConfig) -> ProcessingConfig, Boolean) -> Unit
) {
    GlassCard(contentPadding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Tune, contentDescription = null, tint = ReticleCyan, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Stacking & Export Engine",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        LabeledSlider(
            label = "Keep Top Sharpest Frames",
            valueLabel = "Top ${config.keepTopPercent}%",
            value = config.keepTopPercent.toFloat(),
            valueRange = 10f..75f,
            steps = 12,
            enabled = enabled,
            accent = LockedEmerald,
            onValueChange = { v ->
                val snapped = (v / 5f).roundToInt() * 5
                onUpdateConfig({ it.copy(keepTopPercent = snapped.coerceIn(10, 75)) }, false)
            },
            onValueChangeFinished = {}
        )

        ToggleSettingRow(
            label = "Scan All Frames",
            subtitle = "Two-pass memory-safe scan of the entire video",
            checked = config.scanAllFrames,
            enabled = enabled,
            testTag = "toggle_scan_all_frames",
            onCheckedChange = { checked ->
                onUpdateConfig({ it.copy(scanAllFrames = checked) }, false)
            }
        )

        if (!config.scanAllFrames) {
            LabeledSlider(
                label = "Frame Cap (Fast Preview)",
                valueLabel = "${config.maxFramesToScan} frames",
                value = config.maxFramesToScan.toFloat(),
                valueRange = 60f..1200f,
                steps = 18,
                enabled = enabled,
                accent = ReticleCyan,
                onValueChange = { v ->
                    val snapped = (v / 60f).roundToInt() * 60
                    onUpdateConfig({ it.copy(maxFramesToScan = snapped.coerceIn(60, 1200)) }, false)
                },
                onValueChangeFinished = {}
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Stacking Algorithm",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StackMode.entries.forEach { mode ->
                val selected = config.stackMode == mode
                FilterChip(
                    selected = selected,
                    enabled = enabled,
                    onClick = { onUpdateConfig({ it.copy(stackMode = mode) }, false) },
                    label = {
                        Text(text = mode.label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ReticleCyan.copy(alpha = 0.2f),
                        selectedLabelColor = ReticleCyan
                    ),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Accuracy-First Upscale",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = config.upscaleMode.description + " • No AI hallucination",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(6.dp))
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
                        selectedLabelColor = IrisViolet
                    ),
                    modifier = Modifier.testTag("studio_upscale_${mode.name.lowercase()}")
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        ToggleSettingRow(
            label = "Uncompressed PNG Export",
            subtitle = "Zero-compression zlib stored RGB PNG",
            checked = config.uncompressedPng,
            enabled = enabled,
            testTag = "toggle_uncompressed_png",
            onCheckedChange = { checked ->
                onUpdateConfig({ it.copy(uncompressedPng = checked) }, true)
            }
        )
    }
}

@Composable
private fun ToggleSettingRow(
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
            .padding(vertical = 4.dp),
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
private fun LabeledSlider(
    label: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    accent: Color,
    steps: Int = 0,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont),
                color = accent
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
            steps = steps,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = SurfaceBorder
            )
        )
    }
}

fun formatBytes(bytes: Long): String {
    return when {
        bytes >= 1_000_000L -> "${"%.2f".format(bytes / 1_048_576.0)}MB"
        bytes >= 1_000L -> "${bytes / 1024L}KB"
        else -> "${bytes}B"
    }
}
