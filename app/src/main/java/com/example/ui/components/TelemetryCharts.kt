package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.data.model.FrameMetric
import com.example.data.model.HistogramData
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.HistogramBlue
import com.example.ui.theme.HistogramGreen
import com.example.ui.theme.HistogramRed
import com.example.ui.theme.IrisViolet
import com.example.ui.theme.LockedEmerald
import com.example.ui.theme.MonoFont
import com.example.ui.theme.ReticleCyan
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.StarlightSubtle
import com.example.ui.theme.SurfaceBorder
import kotlin.math.abs
import kotlin.math.max

/**
 * Temporal frame sharpness chart showing every scanned frame, kept top-K% bars,
 * and the sharpness cutoff threshold line.
 */
@Composable
fun SharpnessTimelineChart(
    frames: List<FrameMetric>,
    threshold: Float,
    modifier: Modifier = Modifier
) {
    val maxScore = (frames.maxOfOrNull { it.sharpnessScore } ?: 1f).coerceAtLeast(1f)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
        ) {
            if (frames.isEmpty()) return@Canvas
            val padBottom = 14f
            val padTop = 10f
            val chartH = size.height - padBottom - padTop
            val count = frames.size
            val slotW = size.width / count.toFloat()
            val barW = (slotW * 0.68f).coerceAtLeast(2f)

            // Horizontal guide lines
            for (g in 0..3) {
                val y = padTop + chartH * (g / 3f)
                drawLine(
                    color = SurfaceBorder.copy(alpha = 0.45f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1f
                )
            }

            // Bars for kept vs rejected frames
            frames.forEachIndexed { idx, frame ->
                val norm = (frame.sharpnessScore / maxScore).coerceIn(0.03f, 1f)
                val barH = norm * chartH
                val x = idx * slotW + (slotW - barW) * 0.5f
                val y = padTop + chartH - barH
                drawRoundRect(
                    color = if (frame.kept) ReticleCyan.copy(alpha = 0.85f) else StarlightSubtle.copy(alpha = 0.30f),
                    topLeft = Offset(x, y),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(3f, 3f)
                )
            }

            // Sharpness threshold line
            val threshY = padTop + chartH * (1f - (threshold / maxScore).coerceIn(0f, 1f))
            drawLine(
                color = SolarAmber,
                start = Offset(0f, threshY),
                end = Offset(size.width, threshY),
                strokeWidth = 2.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LegendDot(color = ReticleCyan, label = "Kept")
                LegendDot(color = StarlightSubtle, label = "Dropped")
                LegendDot(color = SolarAmber, label = "Cutoff ${"%.1f".format(threshold)}")
            }
            Text(
                text = "N=${frames.size}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Sorted descending quality graph (classic planetary stacking curve) with shaded top-K% region.
 */
@Composable
fun QualityRankingCurve(
    frames: List<FrameMetric>,
    keepPercent: Int,
    modifier: Modifier = Modifier
) {
    val sorted = frames.sortedByDescending { it.sharpnessScore }
    val maxScore = (sorted.firstOrNull()?.sharpnessScore ?: 1f).coerceAtLeast(1f)
    val minScore = (sorted.lastOrNull()?.sharpnessScore ?: 0f).coerceAtLeast(0f)
    val range = max(1f, maxScore - minScore * 0.6f)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(155.dp)
        ) {
            if (sorted.size < 2) return@Canvas
            val padTop = 10f
            val padBottom = 10f
            val chartH = size.height - padTop - padBottom
            val keepX = size.width * (keepPercent / 100f).coerceIn(0.05f, 1f)

            // Horizontal reference lines
            for (g in 0..3) {
                val y = padTop + chartH * (g / 3f)
                drawLine(
                    color = SurfaceBorder.copy(alpha = 0.45f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1f
                )
            }

            // Highlight top-K% vertical region
            drawRect(
                color = LockedEmerald.copy(alpha = 0.12f),
                topLeft = Offset(0f, padTop),
                size = Size(keepX, chartH)
            )

            val fullPath = Path()
            val fillPath = Path()
            sorted.forEachIndexed { idx, frame ->
                val x = (idx.toFloat() / (sorted.size - 1)) * size.width
                val norm = ((frame.sharpnessScore - minScore * 0.6f) / range).coerceIn(0.02f, 1f)
                val y = padTop + chartH * (1f - norm)
                if (idx == 0) {
                    fullPath.moveTo(x, y)
                    fillPath.moveTo(x, padTop + chartH)
                    fillPath.lineTo(x, y)
                } else {
                    fullPath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(size.width, padTop + chartH)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(IrisViolet.copy(alpha = 0.35f), Color.Transparent)
                )
            )
            drawPath(
                path = fullPath,
                color = IrisViolet,
                style = Stroke(width = 3.5f, cap = StrokeCap.Round)
            )

            // Cutoff line at keepPercent
            drawLine(
                color = LockedEmerald,
                start = Offset(keepX, padTop),
                end = Offset(keepX, padTop + chartH),
                strokeWidth = 2.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Rank 1 (Best)",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                color = LockedEmerald
            )
            Text(
                text = "Top $keepPercent% Stack Gate",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                color = LockedEmerald
            )
            Text(
                text = "Rank ${sorted.size}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * X/Y planetary tracking drift scatter plot centered on frame 0 origin.
 */
@Composable
fun DriftAlignmentChart(
    frames: List<FrameMetric>,
    modifier: Modifier = Modifier
) {
    val maxExtent = frames.maxOfOrNull { max(abs(it.driftX), abs(it.driftY)) }
        ?.coerceAtLeast(8f) ?: 20f

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
        ) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val radius = minOf(size.width, size.height) * 0.42f

            // Concentric drift rings
            for (ring in listOf(0.33f, 0.66f, 1.0f)) {
                drawCircle(
                    color = SurfaceBorder.copy(alpha = 0.65f),
                    radius = radius * ring,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.4f)
                )
            }
            // Axes
            drawLine(
                color = SurfaceBorder.copy(alpha = 0.7f),
                start = Offset(cx - radius, cy),
                end = Offset(cx + radius, cy),
                strokeWidth = 1.4f
            )
            drawLine(
                color = SurfaceBorder.copy(alpha = 0.7f),
                start = Offset(cx, cy - radius),
                end = Offset(cx, cy + radius),
                strokeWidth = 1.4f
            )

            if (frames.isEmpty()) return@Canvas

            val path = Path()
            frames.forEachIndexed { idx, frame ->
                val px = cx + (frame.driftX / maxExtent) * radius
                val py = cy + (frame.driftY / maxExtent) * radius
                if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            drawPath(
                path = path,
                color = ReticleCyan.copy(alpha = 0.35f),
                style = Stroke(width = 2f)
            )

            frames.forEach { frame ->
                val px = cx + (frame.driftX / maxExtent) * radius
                val py = cy + (frame.driftY / maxExtent) * radius
                drawCircle(
                    color = if (frame.kept) LockedEmerald else ErrorCoral.copy(alpha = 0.45f),
                    radius = if (frame.kept) 6.5f else 4f,
                    center = Offset(px, py)
                )
            }

            // Locked center crosshair
            drawCircle(color = SolarAmber, radius = 4f, center = Offset(cx, cy))
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LegendDot(color = LockedEmerald, label = "Aligned & Kept")
                LegendDot(color = ErrorCoral, label = "Discarded")
            }
            Text(
                text = "±${"%.1f".format(maxExtent)} px scale",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Output RGB + Auto-Contrast low/high clip markers histogram.
 */
@Composable
fun RgbHistogramChart(
    histogram: HistogramData,
    modifier: Modifier = Modifier
) {
    // Use log-ish compression so faint planetary peaks alongside dark sky bin stay visible
    fun scaledMax(arr: IntArray): Float {
        var m = 1f
        for (i in 4..253) {
            if (arr[i] > m) m = arr[i].toFloat()
        }
        return m
    }

    val peak = maxOf(scaledMax(histogram.red), scaledMax(histogram.green), scaledMax(histogram.blue))

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(155.dp)
        ) {
            val chartH = size.height - 12f
            val stepX = size.width / 255f

            fun drawChannel(values: IntArray, color: Color) {
                val strokePath = Path()
                val fillPath = Path()
                for (i in 0..255) {
                    val v = (values[i].toFloat() / peak).coerceIn(0f, 1f)
                    val x = i * stepX
                    val y = chartH * (1f - v)
                    if (i == 0) {
                        strokePath.moveTo(x, y)
                        fillPath.moveTo(x, chartH)
                        fillPath.lineTo(x, y)
                    } else {
                        strokePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                }
                fillPath.lineTo(size.width, chartH)
                fillPath.close()
                drawPath(fillPath, color = color.copy(alpha = 0.16f))
                drawPath(strokePath, color = color.copy(alpha = 0.9f), style = Stroke(width = 2.2f))
            }

            drawChannel(histogram.red, HistogramRed)
            drawChannel(histogram.green, HistogramGreen)
            drawChannel(histogram.blue, HistogramBlue)

            // Auto-contrast clip lines
            val lowX = histogram.lowClipBin * stepX
            val highX = histogram.highClipBin * stepX
            drawLine(
                color = SolarAmber,
                start = Offset(lowX, 0f),
                end = Offset(lowX, chartH),
                strokeWidth = 2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            )
            drawLine(
                color = SolarAmber,
                start = Offset(highX, 0f),
                end = Offset(highX, chartH),
                strokeWidth = 2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LegendDot(color = HistogramRed, label = "R")
                LegendDot(color = HistogramGreen, label = "G")
                LegendDot(color = HistogramBlue, label = "B")
            }
            Text(
                text = "Auto-Level [${histogram.lowClipBin}–${histogram.highClipBin}]",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                color = SolarAmber
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
