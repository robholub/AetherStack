package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import com.example.data.model.FrameMetric
import com.example.data.model.LivePreviewSnapshot
import com.example.data.model.LuckyImagingResult
import com.example.data.model.PlanetDetection
import com.example.data.model.ProcessingConfig
import com.example.data.model.ProcessingStage
import com.example.data.model.StackMode
import com.example.data.model.StackTelemetry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Memory-safe two-pass offline lucky-imaging engine mirroring desktop workflows
 * (like eise.app / AutoStakkert):
 *
 * Pass 1 — Scan & Score: Decodes EVERY frame (or optional preview cap), detects the
 *   planet centroid & bounding box, scores sharpness via Laplacian variance + Sobel
 *   gradient + RMS contrast, stores only lightweight metadata, and recycles each bitmap.
 * Rank   — Sorts all scanned frames by sharpness and selects the top K% (default 25%).
 * Pass 2 — Stream-Stack: Re-decodes only the kept top-K% frames in ascending index order,
 *   aligns each sub-pixel crop on its tracked centroid, and accumulates directly into
 *   RGB float buffers (so even multi-thousand-frame videos stay within low RAM).
 * Enhance — Applies automated histogram contrast stretch, planet-masked RGB auto-balance,
 *   gamma, saturation, and multi-scale wavelet/unsharp sharpening.
 */
class LuckyImagingEngine(private val context: Context) {

    data class ProgressUpdate(
        val stage: ProcessingStage,
        val progress: Float,
        val statusText: String,
        val livePreview: LivePreviewSnapshot? = null
    )

    private data class DecodedFrame(
        val bitmap: Bitmap,
        val timestampMs: Long
    )

    private data class VideoMetadata(
        val durationMs: Long,
        val sourceWidth: Int,
        val sourceHeight: Int,
        val totalFrames: Int,
        val hasExactFrameCount: Boolean,
        val targetDecodeW: Int,
        val targetDecodeH: Int
    )

    suspend fun processVideoUri(
        uri: Uri,
        config: ProcessingConfig,
        onProgress: (ProgressUpdate) -> Unit
    ): LuckyImagingResult = withContext(Dispatchers.Default) {
        val startMs = System.currentTimeMillis()
        val displayName = queryDisplayName(uri)
        val formatLabel = detectFormatLabel(displayName, uri)

        onProgress(ProgressUpdate(ProcessingStage.LOADING, 0.03f, "Opening $formatLabel stream…"))

        var tempFile: File? = null
        val retriever = MediaMetadataRetriever()
        try {
            val dataSourcePath: String? = try {
                retriever.setDataSource(context, uri)
                null
            } catch (_: Throwable) {
                // SAF providers for .mts/.m2ts sometimes need a local seekable file
                val copied = copyToTempCache(uri, formatLabel.lowercase())
                tempFile = copied
                retriever.setDataSource(copied.absolutePath)
                copied.absolutePath
            }

            val meta = inspectVideoMetadata(retriever, uri, dataSourcePath)
            val totalToScan = if (config.scanAllFrames) {
                meta.totalFrames.coerceAtLeast(1)
            } else {
                min(meta.totalFrames.coerceAtLeast(1), config.maxFramesToScan.coerceAtLeast(16))
            }

            // When scanning all frames with exact frame count on API 28+, decode sequentially by index
            val useIndexedAccess = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                meta.hasExactFrameCount &&
                totalToScan == meta.totalFrames

            val frameProvider: suspend (index: Int) -> DecodedFrame? = { idx ->
                val timeUs = if (totalToScan <= 1) 0L else (meta.durationMs * 1000L * idx) / (totalToScan - 1)
                val frame: Bitmap? = if (useIndexedAccess && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val raw = runCatching { retriever.getFrameAtIndex(idx) }.getOrNull()
                    if (raw != null) {
                        val scaled = scaleIfNeeded(raw, meta.targetDecodeW, meta.targetDecodeH)
                        if (scaled !== raw) raw.recycle()
                        scaled
                    } else {
                        decodeFrameAtTime(retriever, timeUs, meta.targetDecodeW, meta.targetDecodeH)
                    }
                } else {
                    decodeFrameAtTime(retriever, timeUs, meta.targetDecodeW, meta.targetDecodeH)
                }
                frame?.let { DecodedFrame(it, timeUs / 1000L) }
            }

            runTwoPassPipeline(
                sourceName = displayName,
                formatLabel = formatLabel,
                sourceWidth = meta.sourceWidth,
                sourceHeight = meta.sourceHeight,
                durationMs = meta.durationMs,
                totalFrames = totalToScan,
                config = config,
                startMs = startMs,
                isDemo = false,
                frameProvider = frameProvider,
                onProgress = onProgress
            )
        } finally {
            runCatching { retriever.release() }
            tempFile?.delete()
        }
    }

    suspend fun processDemo(
        target: SyntheticDemoGenerator.DemoTarget = SyntheticDemoGenerator.DemoTarget.JUPITER,
        config: ProcessingConfig,
        onProgress: (ProgressUpdate) -> Unit
    ): LuckyImagingResult = withContext(Dispatchers.Default) {
        val startMs = System.currentTimeMillis()
        onProgress(ProgressUpdate(ProcessingStage.LOADING, 0.04f, "Synthesizing ${target.label}…"))
        val demoFrameCount = if (config.scanAllFrames) 64 else config.maxFramesToScan.coerceIn(24, 64)
        val sequence = SyntheticDemoGenerator.createSequence(
            target = target,
            frameCount = demoFrameCount
        )
        runTwoPassPipeline(
            sourceName = target.fileName,
            formatLabel = "MP4 DEMO",
            sourceWidth = sequence.width,
            sourceHeight = sequence.height,
            durationMs = sequence.durationMs,
            totalFrames = sequence.frameCount,
            config = config,
            startMs = startMs,
            isDemo = true,
            frameProvider = { idx ->
                DecodedFrame(sequence.frameAt(idx), idx * 40L)
            },
            onProgress = onProgress
        )
    }

    private suspend fun runTwoPassPipeline(
        sourceName: String,
        formatLabel: String,
        sourceWidth: Int,
        sourceHeight: Int,
        durationMs: Long,
        totalFrames: Int,
        config: ProcessingConfig,
        startMs: Long,
        isDemo: Boolean,
        frameProvider: suspend (index: Int) -> DecodedFrame?,
        onProgress: (ProgressUpdate) -> Unit
    ): LuckyImagingResult {
        data class Pass1Entry(
            val index: Int,
            val timestampMs: Long,
            val detection: PlanetDetection,
            val score: FrameQualityScorer.QualityBreakdown
        )

        val entries = ArrayList<Pass1Entry>(min(totalFrames, 512))
        var prevCenter: Pair<Float, Float>? = null
        var lockedCropSize: Int? = null
        var bestSharpness = 0f

        // Throttle live UI preview bitmap updates so scanning thousands of frames stays fast
        val previewStride = when {
            totalFrames <= 80 -> 1
            totalFrames <= 250 -> 2
            totalFrames <= 800 -> 5
            else -> 12
        }

        // ── PASS 1: Scan EVERY frame, track centroid, score sharpness, recycle immediately ──
        for (i in 0 until totalFrames) {
            currentCoroutineContext().ensureActive()

            val decoded = frameProvider(i) ?: continue
            val rawFrame = decoded.bitmap
            val detection = PlanetDetector.detect(
                bitmap = rawFrame,
                previousCenter = prevCenter,
                cropMarginFactor = config.cropMarginFactor,
                minCropSizePx = config.minCropSizePx
            )
            prevCenter = detection.centerX to detection.centerY

            val cropSize = lockedCropSize ?: run {
                val side = max(
                    config.minCropSizePx,
                    max(detection.boxRight - detection.boxLeft, detection.boxBottom - detection.boxTop)
                ).coerceIn(128, min(rawFrame.width, rawFrame.height)).coerceAtMost(320)
                lockedCropSize = side
                side
            }

            val alignedCrop = PlanetDetector.extractAlignedCrop(
                source = rawFrame,
                centerX = detection.centerX,
                centerY = detection.centerY,
                outputSize = cropSize
            )

            val quality = FrameQualityScorer.score(alignedCrop)
            if (quality.compositeScore > bestSharpness) {
                bestSharpness = quality.compositeScore
            }

            entries.add(
                Pass1Entry(
                    index = i,
                    timestampMs = decoded.timestampMs,
                    detection = detection,
                    score = quality
                )
            )

            val emitPreview = (i % previewStride == 0) || i == totalFrames - 1
            if (emitPreview) {
                val fullCopy = rawFrame.copy(Bitmap.Config.ARGB_8888, false)
                val cropCopy = alignedCrop.copy(Bitmap.Config.ARGB_8888, false)
                val scanFraction = (i + 1).toFloat() / totalFrames.coerceAtLeast(1)
                onProgress(
                    ProgressUpdate(
                        stage = ProcessingStage.SCANNING,
                        progress = 0.06f + scanFraction * 0.48f,
                        statusText = "Scanning frame ${i + 1}/$totalFrames • Q=${"%.1f".format(quality.compositeScore)}",
                        livePreview = LivePreviewSnapshot(
                            frameIndex = i + 1,
                            totalFrames = totalFrames,
                            fullFrameBitmap = fullCopy,
                            croppedFrameBitmap = cropCopy,
                            detection = detection,
                            runningSharpness = quality.compositeScore,
                            runningBestSharpness = bestSharpness
                        )
                    )
                )
                if (isDemo) delay(16L)
            }

            alignedCrop.recycle()
            rawFrame.recycle()
        }

        if (entries.isEmpty()) {
            throw IllegalStateException("Could not decode any video frames from this $formatLabel file.")
        }

        currentCoroutineContext().ensureActive()

        // ── RANK: Select Top K% (default 25%) sharpest frames ──
        onProgress(
            ProgressUpdate(
                stage = ProcessingStage.RANKING,
                progress = 0.56f,
                statusText = "Ranking ${entries.size} frames • keeping top ${config.keepTopPercent}%…"
            )
        )

        val sortedByScore = entries.sortedByDescending { it.score.compositeScore }
        val keepCount = max(
            1,
            ((entries.size * config.keepTopPercent) / 100f).roundToInt()
        ).coerceAtMost(entries.size)

        val keptEntries = sortedByScore.take(keepCount)
        val keptSet = keptEntries.map { it.index }.toHashSet()
        val bestFrameIndex = keptEntries.first().index
        val thresholdScore = keptEntries.last().score.compositeScore
        val medianScore = sortedByScore[sortedByScore.size / 2].score.compositeScore

        val refX = entries.first().detection.centerX
        val refY = entries.first().detection.centerY

        val weightRawMap = HashMap<Int, Float>(keepCount)
        var weightTotal = 0f
        for (e in keptEntries) {
            val w = 1f + (e.score.compositeScore - thresholdScore).coerceAtLeast(0f) * 0.08f
            weightRawMap[e.index] = w
            weightTotal += w
        }

        val metrics = entries.map { e ->
            val dx = e.detection.centerX - refX
            val dy = e.detection.centerY - refY
            val isKept = e.index in keptSet
            val w = if (isKept && weightTotal > 0f) (weightRawMap[e.index] ?: 0f) / weightTotal else 0f
            FrameMetric(
                index = e.index,
                timestampMs = e.timestampMs,
                centerX = e.detection.centerX,
                centerY = e.detection.centerY,
                driftX = dx,
                driftY = dy,
                sharpnessScore = e.score.compositeScore,
                laplacianVar = e.score.laplacianVariance,
                sobelEnergy = e.score.sobelEnergy,
                contrastRms = e.score.contrastRms,
                radiusPx = e.detection.radiusPx,
                kept = isKept,
                weight = w
            )
        }

        val drifts = metrics.map { hypot(it.driftX, it.driftY) }
        val meanDrift = if (drifts.isNotEmpty()) drifts.average().toFloat() else 0f
        val maxDrift = drifts.maxOrNull() ?: 0f

        // ── PASS 2: Stream-stack ONLY the kept top-K% frames (tiny constant RAM footprint!) ──
        val baseOutSize = lockedCropSize ?: 180
        val keptOrdered = entries.filter { it.index in keptSet } // ascending frame order for fast decoding
        val useDrizzle = config.upscaleMode.isDrizzle && keptOrdered.size >= 2
        val actualDrizzleSize = if (useDrizzle) {
            (baseOutSize * config.upscaleMode.scaleFactor).roundToInt().coerceIn(baseOutSize, 768)
        } else {
            baseOutSize
        }
        val actualDrizzleScale = actualDrizzleSize.toFloat() / baseOutSize.toFloat()
        val drizzleAccumulator = if (useDrizzle) {
            DrizzleResampler.DrizzleAccumulator(
                outputSize = actualDrizzleSize,
                scaleFactor = actualDrizzleScale,
                pixfrac = if (actualDrizzleScale >= 1.7f) 0.70f else 0.78f
            )
        } else null

        val useTrueMedian = !useDrizzle && config.stackMode == StackMode.MEDIAN && keptOrdered.size <= 35
        val pixelCount = baseOutSize * baseOutSize

        val rAcc = if (!useDrizzle && !useTrueMedian) FloatArray(pixelCount) else null
        val gAcc = if (!useDrizzle && !useTrueMedian) FloatArray(pixelCount) else null
        val bAcc = if (!useDrizzle && !useTrueMedian) FloatArray(pixelCount) else null
        val rowBuf = if (!useDrizzle && !useTrueMedian) IntArray(pixelCount) else null
        val medianFrames = if (useTrueMedian) ArrayList<IntArray>(keptOrdered.size) else null
        var weightSum = 0f
        var stackedCount = 0
        var bestReferenceBitmap: Bitmap? = null

        keptOrdered.forEachIndexed { pos, entry ->
            currentCoroutineContext().ensureActive()

            val decoded = frameProvider(entry.index) ?: return@forEachIndexed
            val w = if (config.stackMode == StackMode.WEIGHTED_MEAN) {
                weightRawMap[entry.index] ?: 1f
            } else {
                1f
            }

            if (drizzleAccumulator != null) {
                // Feed raw un-interpolated frame directly into sub-pixel Drizzle grid
                drizzleAccumulator.addFrame(
                    source = decoded.bitmap,
                    centerX = entry.detection.centerX,
                    centerY = entry.detection.centerY,
                    frameWeight = w
                )
                if (entry.index == bestFrameIndex && bestReferenceBitmap == null) {
                    val refCrop = PlanetDetector.extractAlignedCrop(
                        source = decoded.bitmap,
                        centerX = entry.detection.centerX,
                        centerY = entry.detection.centerY,
                        outputSize = baseOutSize
                    )
                    bestReferenceBitmap = DrizzleResampler.resampleLanczos3(
                        refCrop,
                        scaleFactor = actualDrizzleScale,
                        maxSidePx = actualDrizzleSize
                    ).also { if (it !== refCrop) refCrop.recycle() }
                }
                decoded.bitmap.recycle()
            } else {
                val alignedCrop = PlanetDetector.extractAlignedCrop(
                    source = decoded.bitmap,
                    centerX = entry.detection.centerX,
                    centerY = entry.detection.centerY,
                    outputSize = baseOutSize
                )
                decoded.bitmap.recycle()

                if (entry.index == bestFrameIndex && bestReferenceBitmap == null) {
                    bestReferenceBitmap = alignedCrop.copy(Bitmap.Config.ARGB_8888, false)
                }

                if (useTrueMedian && medianFrames != null) {
                    val px = IntArray(pixelCount)
                    alignedCrop.getPixels(px, 0, baseOutSize, 0, 0, baseOutSize, baseOutSize)
                    medianFrames.add(px)
                } else if (rAcc != null && gAcc != null && bAcc != null && rowBuf != null) {
                    weightSum += w
                    alignedCrop.getPixels(rowBuf, 0, baseOutSize, 0, 0, baseOutSize, baseOutSize)
                    for (i in 0 until pixelCount) {
                        val px = rowBuf[i]
                        rAcc[i] += ((px shr 16) and 0xFF) * w
                        gAcc[i] += ((px shr 8) and 0xFF) * w
                        bAcc[i] += (px and 0xFF) * w
                    }
                }
                alignedCrop.recycle()
            }

            stackedCount++

            if (pos % max(1, keptOrdered.size / 20) == 0 || pos == keptOrdered.lastIndex) {
                val stackFrac = (pos + 1).toFloat() / keptOrdered.size.coerceAtLeast(1)
                val modeDesc = if (useDrizzle) config.upscaleMode.label else config.stackMode.label
                onProgress(
                    ProgressUpdate(
                        stage = ProcessingStage.STACKING,
                        progress = 0.58f + stackFrac * 0.30f,
                        statusText = "Stacking frame ${pos + 1}/${keptOrdered.size} ($modeDesc)…"
                    )
                )
            }
        }

        val stackedNativeOrDrizzle: Bitmap = if (drizzleAccumulator != null) {
            drizzleAccumulator.buildBitmap()
        } else {
            val outPixels = IntArray(pixelCount)
            if (useTrueMedian && medianFrames != null && medianFrames.isNotEmpty()) {
                val n = medianFrames.size
                val rVals = IntArray(n)
                val gVals = IntArray(n)
                val bVals = IntArray(n)
                val mid = n / 2
                for (i in 0 until pixelCount) {
                    for (f in 0 until n) {
                        val px = medianFrames[f][i]
                        rVals[f] = (px shr 16) and 0xFF
                        gVals[f] = (px shr 8) and 0xFF
                        bVals[f] = px and 0xFF
                    }
                    rVals.sort()
                    gVals.sort()
                    bVals.sort()
                    outPixels[i] = (0xFF shl 24) or (rVals[mid] shl 16) or (gVals[mid] shl 8) or bVals[mid]
                }
            } else if (rAcc != null && gAcc != null && bAcc != null) {
                val invW = 1f / max(0.0001f, weightSum)
                for (i in 0 until pixelCount) {
                    val r = (rAcc[i] * invW).roundToInt().coerceIn(0, 255)
                    val g = (gAcc[i] * invW).roundToInt().coerceIn(0, 255)
                    val b = (bAcc[i] * invW).roundToInt().coerceIn(0, 255)
                    outPixels[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
            Bitmap.createBitmap(outPixels, baseOutSize, baseOutSize, Bitmap.Config.ARGB_8888)
        }

        val appliedUpscale = when {
            useDrizzle -> config.upscaleMode
            config.upscaleMode == com.example.data.model.UpscaleMode.LANCZOS_2 -> com.example.data.model.UpscaleMode.LANCZOS_2
            else -> com.example.data.model.UpscaleMode.NONE
        }

        val rawStackBitmap = if (appliedUpscale == com.example.data.model.UpscaleMode.LANCZOS_2) {
            DrizzleResampler.resampleLanczos3(stackedNativeOrDrizzle, 2.0f, maxSidePx = 768)
                .also { if (it !== stackedNativeOrDrizzle) stackedNativeOrDrizzle.recycle() }
        } else {
            stackedNativeOrDrizzle
        }

        val referenceBitmap = bestReferenceBitmap?.let { ref ->
            if (appliedUpscale == com.example.data.model.UpscaleMode.LANCZOS_2 && ref.width != rawStackBitmap.width) {
                DrizzleResampler.resampleLanczos3(ref, 2.0f, maxSidePx = rawStackBitmap.width)
                    .also { if (it !== ref) ref.recycle() }
            } else ref
        } ?: rawStackBitmap.copy(Bitmap.Config.ARGB_8888, false)

        val outSize = rawStackBitmap.width

        currentCoroutineContext().ensureActive()

        // ── ENHANCE: Automated contrast stretch, RGB auto-balance, gamma & sharpening ──
        onProgress(
            ProgressUpdate(
                stage = ProcessingStage.ENHANCING,
                progress = 0.92f,
                statusText = if (config.autoContrast) {
                    "Applying auto-contrast & sharpening…"
                } else {
                    "Applying sharpening & tone curve…"
                }
            )
        )

        val processed = ImageProcessor.process(rawStackBitmap, config)
        val elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)

        val telemetry = StackTelemetry(
            sourceName = sourceName,
            formatLabel = formatLabel,
            sourceWidth = sourceWidth,
            sourceHeight = sourceHeight,
            cropWidth = outSize,
            cropHeight = outSize,
            durationMs = durationMs,
            scannedFrames = entries.size,
            keptFrames = stackedCount,
            keepPercent = config.keepTopPercent,
            sharpnessThreshold = thresholdScore,
            peakSharpness = bestSharpness,
            medianSharpness = medianScore,
            meanDriftPx = meanDrift,
            maxDriftPx = maxDrift,
            processingTimeMs = elapsedMs,
            estimatedPngBytes = PngExporter.estimateUncompressedPngBytes(outSize, outSize),
            frames = metrics,
            histogram = processed.histogram,
            appliedUpscale = appliedUpscale
        )

        onProgress(
            ProgressUpdate(
                stage = ProcessingStage.COMPLETED,
                progress = 1f,
                statusText = "Stacked $stackedCount/${entries.size} frames • ${outSize}×${outSize} (${appliedUpscale.shortLabel})"
            )
        )

        return LuckyImagingResult(
            rawReferenceBitmap = referenceBitmap,
            rawStackBitmap = rawStackBitmap,
            processedBitmap = processed.bitmap,
            telemetry = telemetry
        )
    }

    private fun inspectVideoMetadata(
        retriever: MediaMetadataRetriever,
        uri: Uri,
        filePath: String?
    ): VideoMetadata {
        val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull()?.coerceAtLeast(100L) ?: 2000L
        val sourceWidth = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
            ?.toIntOrNull() ?: 640
        val sourceHeight = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
            ?.toIntOrNull() ?: 480

        val exactFrameCount = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)
                ?.toIntOrNull()?.takeIf { it > 0 }
        } else null

        val estimatedFps = queryVideoFrameRate(uri, filePath) ?: 30f
        val estimatedTotal = exactFrameCount
            ?: ((durationMs / 1000f) * estimatedFps).roundToInt().coerceAtLeast(1)

        // Cap decoded tracking resolution to keep full-video scans fast on handheld CPUs
        val decodeMaxSide = 640
        val aspect = sourceWidth.toFloat() / max(1, sourceHeight)
        val targetW = if (sourceWidth >= sourceHeight) min(sourceWidth, decodeMaxSide) else (min(sourceHeight, decodeMaxSide) * aspect).roundToInt()
        val targetH = if (sourceHeight > sourceWidth) min(sourceHeight, decodeMaxSide) else (min(sourceWidth, decodeMaxSide) / aspect).roundToInt()

        return VideoMetadata(
            durationMs = durationMs,
            sourceWidth = sourceWidth,
            sourceHeight = sourceHeight,
            totalFrames = estimatedTotal,
            hasExactFrameCount = exactFrameCount != null,
            targetDecodeW = targetW.coerceAtLeast(160),
            targetDecodeH = targetH.coerceAtLeast(160)
        )
    }

    private fun queryVideoFrameRate(uri: Uri, filePath: String?): Float? {
        val extractor = MediaExtractor()
        return try {
            if (filePath != null) {
                extractor.setDataSource(filePath)
            } else {
                extractor.setDataSource(context, uri, null)
            }
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/")) {
                    if (format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                        return runCatching { format.getInteger(MediaFormat.KEY_FRAME_RATE).toFloat() }
                            .getOrElse { runCatching { format.getFloat(MediaFormat.KEY_FRAME_RATE) }.getOrNull() }
                            ?.takeIf { it in 1f..240f }
                    }
                }
            }
            null
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun decodeFrameAtTime(
        retriever: MediaMetadataRetriever,
        timeUs: Long,
        targetW: Int,
        targetH: Int
    ): Bitmap? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            retriever.getScaledFrameAtTime(
                timeUs,
                MediaMetadataRetriever.OPTION_CLOSEST,
                targetW,
                targetH
            )
        } else {
            val raw = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST) ?: return null
            val scaled = scaleIfNeeded(raw, targetW, targetH)
            if (scaled !== raw) raw.recycle()
            scaled
        }
    }

    private fun scaleIfNeeded(bitmap: Bitmap, targetW: Int, targetH: Int): Bitmap {
        if (bitmap.width <= targetW && bitmap.height <= targetH) return bitmap
        val scale = min(targetW.toFloat() / bitmap.width, targetH.toFloat() / bitmap.height)
        val nw = (bitmap.width * scale).roundToInt().coerceAtLeast(16)
        val nh = (bitmap.height * scale).roundToInt().coerceAtLeast(16)
        return Bitmap.createScaledBitmap(bitmap, nw, nh, true)
    }

    fun reprocessStack(rawStack: Bitmap, config: ProcessingConfig): ImageProcessor.ProcessedOutput {
        return ImageProcessor.process(rawStack, config)
    }

    fun queryDisplayName(uri: Uri): String {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val name = cursor.getString(0)
                        if (!name.isNullOrBlank()) return name
                    }
                }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "planetary_video.mp4"
    }

    fun detectFormatLabel(displayName: String, uri: Uri): String {
        val ext = displayName.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "mts" -> "MTS"
            "m2ts" -> "M2TS"
            "mp4", "m4v" -> "MP4"
            "mov" -> "MOV"
            "mkv" -> "MKV"
            "avi" -> "AVI"
            else -> {
                val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
                when {
                    mime.contains("mp2t") || mime.contains("mpeg-tts") -> "MTS"
                    mime.contains("mp4") -> "MP4"
                    mime.contains("quicktime") -> "MOV"
                    else -> "VIDEO"
                }
            }
        }
    }

    private fun copyToTempCache(uri: Uri, ext: String): File {
        val safeExt = ext.replace(Regex("[^a-z0-9]"), "").ifBlank { "mp4" }
        val file = File.createTempFile("aether_src_", ".$safeExt", context.cacheDir)
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(file).use { output ->
                input.copyTo(output, bufferSize = 64 * 1024)
            }
        } ?: throw IllegalStateException("Cannot read selected video file.")
        return file
    }
}
