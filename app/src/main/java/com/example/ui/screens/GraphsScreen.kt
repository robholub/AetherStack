package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.FilterCenterFocus
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.StackTelemetry
import com.example.ui.components.DriftAlignmentChart
import com.example.ui.components.GlassCard
import com.example.ui.components.QualityRankingCurve
import com.example.ui.components.RaisedActionButton
import com.example.ui.components.RgbHistogramChart
import com.example.ui.components.SharpnessTimelineChart
import com.example.ui.components.StatusBadge
import com.example.ui.components.TelemetryPill
import com.example.ui.theme.IrisViolet
import com.example.ui.theme.LockedEmerald
import com.example.ui.theme.MonoFont
import com.example.ui.theme.ReticleCyan
import com.example.ui.theme.SolarAmber

@Composable
fun GraphsScreen(
    telemetry: StackTelemetry?,
    onGoToStudio: () -> Unit,
    modifier: Modifier = Modifier
) {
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
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Alignment & Graphs",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = telemetry?.sourceName ?: "Quality, drift & luminance telemetry",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (telemetry != null) {
                        Spacer(modifier = Modifier.width(12.dp))
                        StatusBadge(
                            text = "TOP ${telemetry.keepPercent}%",
                            color = LockedEmerald
                        )
                    }
                }
            }

            if (telemetry == null || telemetry.frames.isEmpty()) {
                item {
                    GlassCard(
                        highlightGlow = IrisViolet,
                        contentPadding = 28.dp
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoGraph,
                                contentDescription = null,
                                tint = IrisViolet,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.graphs_empty_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.graphs_empty_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            RaisedActionButton(
                                text = "Open Studio",
                                onClick = onGoToStudio,
                                modifier = Modifier
                                    .widthIn(min = 180.dp)
                                    .testTag("graphs_go_studio_button")
                            )
                        }
                    }
                }
            } else {
                // Summary Strip
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TelemetryPill(
                            label = "Peak Q",
                            value = "%.1f".format(telemetry.peakSharpness),
                            accent = SolarAmber,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryPill(
                            label = "Mean Drift",
                            value = "${"%.1f".format(telemetry.meanDriftPx)}px",
                            accent = ReticleCyan,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryPill(
                            label = "Max Drift",
                            value = "${"%.1f".format(telemetry.maxDriftPx)}px",
                            accent = IrisViolet,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryPill(
                            label = "Q Boost",
                            value = "+${telemetry.qualityImprovementPct}%",
                            accent = LockedEmerald,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Frame-by-frame Sharpness Timeline
                item {
                    GlassCard(highlightGlow = ReticleCyan, contentPadding = 16.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = ReticleCyan, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Frame Sharpness Timeline",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "${telemetry.keptFrames} kept",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                                color = ReticleCyan
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        SharpnessTimelineChart(
                            frames = telemetry.frames,
                            threshold = telemetry.sharpnessThreshold
                        )
                    }
                }

                // Sorted Quality Ranking Curve
                item {
                    GlassCard(highlightGlow = IrisViolet, contentPadding = 16.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.ShowChart, contentDescription = null, tint = IrisViolet, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Sorted Quality Curve",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Ranks every scanned frame from sharpest seeing pocket to worst turbulence.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        QualityRankingCurve(
                            frames = telemetry.frames,
                            keepPercent = telemetry.keepPercent
                        )
                    }
                }

                // X/Y Drift Alignment Reticle Plot
                item {
                    GlassCard(highlightGlow = LockedEmerald, contentPadding = 16.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.FilterCenterFocus, contentDescription = null, tint = LockedEmerald, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Planet Tracking Drift (X/Y)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Centroid trajectory cancelled by bilinear sub-pixel alignment before stacking.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        DriftAlignmentChart(frames = telemetry.frames)
                    }
                }

                // Output RGB Histogram
                val histogram = telemetry.histogram
                if (histogram != null) {
                    item {
                        GlassCard(highlightGlow = SolarAmber, contentPadding = 16.dp) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Palette, contentDescription = null, tint = SolarAmber, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "RGB & Auto-Contrast Histogram",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Output channel distribution with black/white percentile stretch markers.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            RgbHistogramChart(histogram = histogram)
                        }
                    }
                }
            }
        }
    }
}
