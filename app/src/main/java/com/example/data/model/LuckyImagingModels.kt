package com.example.data.model

import android.graphics.Bitmap
import android.net.Uri
import kotlin.math.roundToInt

enum class ProcessingStage(val label: String) {
    IDLE("Ready"),
    LOADING("Opening Video"),
    SCANNING("Detecting & Tracking"),
    RANKING("Ranking Top Frames"),
    STACKING("Stacking Sharp Frames"),
    ENHANCING("Auto-Contrast & Sharpen"),
    COMPLETED("Complete"),
    FAILED("Error"),
    CANCELLED("Cancelled")
}

enum class StackMode(val label: String, val description: String) {
    WEIGHTED_MEAN("Weighted", "Sharpness-weighted average"),
    MEAN("Average", "Uniform mean stack"),
    MEDIAN("Median", "Rejects cosmic rays & noise")
}

enum class UpscaleMode(
    val label: String,
    val shortLabel: String,
    val scaleFactor: Float,
    val isDrizzle: Boolean,
    val description: String
) {
    NONE("1× Native", "1×", 1.0f, false, "Original sensor pixel grid"),
    DRIZZLE_1_5("1.5× Drizzle", "1.5× Drz", 1.5f, true, "Sub-pixel multi-frame recovery"),
    DRIZZLE_2("2× Drizzle", "2× Drz", 2.0f, true, "Hubble-style sub-pixel grid"),
    LANCZOS_2("2× Lanczos", "2× Lnz", 2.0f, false, "Crisp windowed-sinc resample")
}

enum class PreviewMode(val label: String) {
    STACKED("Stacked"),
    COMPARE("Before / After"),
    RAW_TRACKING("Live Track"),
    CROPPED("Aligned Crop")
}

enum class PlanetPreset(val label: String) {
    AUTO("Auto"),
    JUPITER("Jupiter"),
    SATURN("Saturn"),
    MARS("Mars"),
    MOON("Lunar")
}

enum class BatchItemStatus(val label: String) {
    QUEUED("Queued"),
    PROCESSING("Processing"),
    DONE("Done"),
    FAILED("Failed"),
    CANCELLED("Cancelled")
}

data class ProcessingConfig(
    val keepTopPercent: Int = 25,
    val scanAllFrames: Boolean = true,
    val maxFramesToScan: Int = 300,
    val cropMarginFactor: Float = 1.65f,
    val minCropSizePx: Int = 180,
    val stackMode: StackMode = StackMode.WEIGHTED_MEAN,
    val autoContrast: Boolean = true,
    val clipLowPercent: Float = 0.6f,
    val clipHighPercent: Float = 99.6f,
    val sharpenAmount: Float = 0.55f,
    val gamma: Float = 1.08f,
    val saturation: Float = 1.12f,
    val rgbAutoBalance: Boolean = true,
    val uncompressedPng: Boolean = true,
    val upscaleMode: UpscaleMode = UpscaleMode.NONE,
    val preset: PlanetPreset = PlanetPreset.AUTO
)

data class PlanetDetection(
    val centerX: Float,
    val centerY: Float,
    val boxLeft: Int,
    val boxTop: Int,
    val boxRight: Int,
    val boxBottom: Int,
    val radiusPx: Float,
    val confidence: Float,
    val brightnessMean: Float
)

data class FrameMetric(
    val index: Int,
    val timestampMs: Long,
    val centerX: Float,
    val centerY: Float,
    val driftX: Float,
    val driftY: Float,
    val sharpnessScore: Float,
    val laplacianVar: Float,
    val sobelEnergy: Float,
    val contrastRms: Float,
    val radiusPx: Float,
    val kept: Boolean = false,
    val weight: Float = 0f
)

data class HistogramData(
    val red: IntArray,
    val green: IntArray,
    val blue: IntArray,
    val lumaBefore: IntArray,
    val lumaAfter: IntArray,
    val lowClipBin: Int,
    val highClipBin: Int
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is HistogramData) return false
        return lowClipBin == other.lowClipBin &&
            highClipBin == other.highClipBin &&
            red.contentEquals(other.red) &&
            green.contentEquals(other.green) &&
            blue.contentEquals(other.blue) &&
            lumaBefore.contentEquals(other.lumaBefore) &&
            lumaAfter.contentEquals(other.lumaAfter)
    }

    override fun hashCode(): Int {
        var result = red.contentHashCode()
        result = 31 * result + green.contentHashCode()
        result = 31 * result + blue.contentHashCode()
        result = 31 * result + lumaBefore.contentHashCode()
        result = 31 * result + lumaAfter.contentHashCode()
        result = 31 * result + lowClipBin
        result = 31 * result + highClipBin
        return result
    }
}

data class StackTelemetry(
    val sourceName: String,
    val formatLabel: String,
    val sourceWidth: Int,
    val sourceHeight: Int,
    val cropWidth: Int,
    val cropHeight: Int,
    val durationMs: Long,
    val scannedFrames: Int,
    val keptFrames: Int,
    val keepPercent: Int,
    val sharpnessThreshold: Float,
    val peakSharpness: Float,
    val medianSharpness: Float,
    val meanDriftPx: Float,
    val maxDriftPx: Float,
    val processingTimeMs: Long,
    val estimatedPngBytes: Long,
    val frames: List<FrameMetric>,
    val histogram: HistogramData?,
    val appliedUpscale: UpscaleMode = UpscaleMode.NONE
) {
    val snrGainDb: Float
        get() = if (keptFrames > 0) {
            (10.0 * kotlin.math.log10(keptFrames.toDouble())).toFloat()
        } else 0f

    val qualityImprovementPct: Int
        get() {
            if (frames.isEmpty() || medianSharpness <= 0.001f) return 0
            val keptMean = frames.filter { it.kept }.map { it.sharpnessScore }.average().toFloat()
            val allMean = frames.map { it.sharpnessScore }.average().toFloat()
            if (allMean <= 0.001f) return 0
            return (((keptMean - allMean) / allMean) * 100f).roundToInt().coerceAtLeast(0)
        }
}

data class LuckyImagingResult(
    val rawReferenceBitmap: Bitmap,
    val rawStackBitmap: Bitmap,
    val processedBitmap: Bitmap,
    val telemetry: StackTelemetry
)

data class LivePreviewSnapshot(
    val frameIndex: Int,
    val totalFrames: Int,
    val fullFrameBitmap: Bitmap?,
    val croppedFrameBitmap: Bitmap?,
    val detection: PlanetDetection?,
    val runningSharpness: Float,
    val runningBestSharpness: Float
)

data class BatchQueueItem(
    val id: String,
    val uri: Uri?,
    val displayName: String,
    val formatLabel: String,
    val isDemo: Boolean = false,
    val status: BatchItemStatus = BatchItemStatus.QUEUED,
    val progress: Float = 0f,
    val stageLabel: String = "Waiting",
    val errorMessage: String? = null,
    val savedRecordId: Long? = null,
    val resultSummary: String? = null
)

data class StackRecordSummary(
    val id: Long,
    val title: String,
    val sourceFormat: String,
    val createdAtMs: Long,
    val pngPath: String,
    val rawPath: String,
    val width: Int,
    val height: Int,
    val fileSizeBytes: Long,
    val scannedFrames: Int,
    val keptFrames: Int,
    val keepPercent: Int,
    val peakSharpness: Float,
    val sharpnessThreshold: Float,
    val meanDriftPx: Float,
    val maxDriftPx: Float,
    val processingTimeMs: Long,
    val autoContrast: Boolean,
    val stackMode: String,
    val telemetryPayload: String
)

object TelemetrySerializer {
    fun encodeFrames(frames: List<FrameMetric>): String {
        val sb = StringBuilder()
        for (f in frames) {
            if (sb.isNotEmpty()) sb.append(';')
            sb.append(f.index).append(',')
                .append(f.timestampMs).append(',')
                .append(f.centerX).append(',')
                .append(f.centerY).append(',')
                .append(f.driftX).append(',')
                .append(f.driftY).append(',')
                .append(f.sharpnessScore).append(',')
                .append(f.laplacianVar).append(',')
                .append(f.sobelEnergy).append(',')
                .append(f.contrastRms).append(',')
                .append(f.radiusPx).append(',')
                .append(if (f.kept) 1 else 0).append(',')
                .append(f.weight)
        }
        return sb.toString()
    }

    fun decodeFrames(payload: String): List<FrameMetric> {
        if (payload.isBlank()) return emptyList()
        return payload.split(';').mapNotNull { entry ->
            val p = entry.split(',')
            if (p.size < 13) return@mapNotNull null
            runCatching {
                FrameMetric(
                    index = p[0].toInt(),
                    timestampMs = p[1].toLong(),
                    centerX = p[2].toFloat(),
                    centerY = p[3].toFloat(),
                    driftX = p[4].toFloat(),
                    driftY = p[5].toFloat(),
                    sharpnessScore = p[6].toFloat(),
                    laplacianVar = p[7].toFloat(),
                    sobelEnergy = p[8].toFloat(),
                    contrastRms = p[9].toFloat(),
                    radiusPx = p[10].toFloat(),
                    kept = p[11].toInt() == 1,
                    weight = p[12].toFloat()
                )
            }.getOrNull()
        }
    }
}
