package com.example.engine

import android.graphics.Bitmap
import com.example.data.model.PlanetDetection
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Detects a bright planetary body against a dark sky background, computes its
 * intensity-weighted centroid for sub-pixel tracking, and extracts a centered square crop.
 */
object PlanetDetector {

    fun detect(
        bitmap: Bitmap,
        previousCenter: Pair<Float, Float>? = null,
        cropMarginFactor: Float = 1.65f,
        minCropSizePx: Int = 180
    ): PlanetDetection {
        val w = bitmap.width
        val h = bitmap.height
        val stride = max(1, min(w, h) / 220)
        val sw = (w + stride - 1) / stride
        val sh = (h + stride - 1) / stride

        val rowPixels = IntArray(w)
        val lumaGrid = FloatArray(sw * sh)
        var maxLuma = 0f
        var sumLuma = 0.0

        var idx = 0
        for (sy in 0 until sh) {
            val y = min(h - 1, sy * stride)
            bitmap.getPixels(rowPixels, 0, w, 0, y, w, 1)
            for (sx in 0 until sw) {
                val x = min(w - 1, sx * stride)
                val px = rowPixels[x]
                val r = (px shr 16) and 0xFF
                val g = (px shr 8) and 0xFF
                val b = px and 0xFF
                val l = 0.299f * r + 0.587f * g + 0.114f * b
                lumaGrid[idx++] = l
                sumLuma += l
                if (l > maxLuma) maxLuma = l
            }
        }

        val meanLuma = (sumLuma / max(1, lumaGrid.size)).toFloat()
        // Adaptive threshold well above sky floor, sensitive to faint rings & limbs
        val threshold = (meanLuma + (maxLuma - meanLuma) * 0.22f).coerceIn(14f, 180f)

        // Optional local tracking gate when previous frame had a confident lock
        val gateRadiusSq = if (previousCenter != null) {
            val r = min(w, h) * 0.30f
            r * r
        } else {
            Float.MAX_VALUE
        }

        var weightSum = 0.0
        var cxSum = 0.0
        var cySum = 0.0
        var countAbove = 0
        var minX = w
        var maxX = 0
        var minY = h
        var maxY = 0
        var brightSum = 0.0

        for (pass in 0..1) {
            weightSum = 0.0
            cxSum = 0.0
            cySum = 0.0
            countAbove = 0
            minX = w
            maxX = 0
            minY = h
            maxY = 0
            brightSum = 0.0

            val useGate = pass == 0 && previousCenter != null
            var i = 0
            for (sy in 0 until sh) {
                val y = min(h - 1, sy * stride)
                for (sx in 0 until sw) {
                    val x = min(w - 1, sx * stride)
                    val l = lumaGrid[i++]
                    if (l >= threshold) {
                        if (useGate && previousCenter != null) {
                            val dx = x - previousCenter.first
                            val dy = y - previousCenter.second
                            if (dx * dx + dy * dy > gateRadiusSq) continue
                        }
                        val weight = (l - threshold + 1f).toDouble()
                        weightSum += weight
                        cxSum += x * weight
                        cySum += y * weight
                        brightSum += l
                        countAbove++
                        if (x < minX) minX = x
                        if (x > maxX) maxX = x
                        if (y < minY) minY = y
                        if (y > maxY) maxY = y
                    }
                }
            }
            if (countAbove >= 8 || !useGate) break
        }

        if (countAbove < 6 || weightSum <= 0.0) {
            // Fallback to frame center if image is uniformly bright or very faint
            val cx = w / 2f
            val cy = h / 2f
            val side = min(min(w, h), max(minCropSizePx, (min(w, h) * 0.6f).roundToInt()))
            val half = side / 2
            return PlanetDetection(
                centerX = cx,
                centerY = cy,
                boxLeft = (cx - half).roundToInt().coerceIn(0, w - 1),
                boxTop = (cy - half).roundToInt().coerceIn(0, h - 1),
                boxRight = (cx + half).roundToInt().coerceIn(1, w),
                boxBottom = (cy + half).roundToInt().coerceIn(1, h),
                radiusPx = side * 0.3f,
                confidence = 0.25f,
                brightnessMean = meanLuma
            )
        }

        val cx = (cxSum / weightSum).toFloat().coerceIn(0f, w - 1f)
        val cy = (cySum / weightSum).toFloat().coerceIn(0f, h - 1f)
        val spanW = max(1, maxX - minX)
        val spanH = max(1, maxY - minY)
        val estimatedRadius = max(spanW, spanH) * 0.5f
        val areaRadius = sqrt((countAbove * stride * stride) / Math.PI).toFloat()
        val planetRadius = max(estimatedRadius, areaRadius).coerceAtLeast(16f)

        val desiredSide = ceil(planetRadius * 2f * cropMarginFactor).toInt()
            .coerceIn(minCropSizePx.coerceAtMost(min(w, h)), min(w, h))
        val half = desiredSide / 2

        val boxLeft = (cx - half).roundToInt().coerceIn(0, (w - desiredSide).coerceAtLeast(0))
        val boxTop = (cy - half).roundToInt().coerceIn(0, (h - desiredSide).coerceAtLeast(0))
        val boxRight = (boxLeft + desiredSide).coerceAtMost(w)
        val boxBottom = (boxTop + desiredSide).coerceAtMost(h)

        val contrastRatio = ((maxLuma - meanLuma) / 255f).coerceIn(0f, 1f)
        val sizeFactor = (countAbove.toFloat() / 60f).coerceIn(0f, 1f)
        val confidence = (0.35f + 0.45f * contrastRatio + 0.20f * sizeFactor).coerceIn(0f, 1f)

        return PlanetDetection(
            centerX = cx,
            centerY = cy,
            boxLeft = boxLeft,
            boxTop = boxTop,
            boxRight = boxRight,
            boxBottom = boxBottom,
            radiusPx = planetRadius,
            confidence = confidence,
            brightnessMean = (brightSum / max(1, countAbove)).toFloat()
        )
    }

    /**
     * Extracts a centered crop aligned precisely on [centerX], [centerY] using bilinear sampling
     * so sub-pixel tracking drift is cancelled before frame stacking.
     */
    fun extractAlignedCrop(
        source: Bitmap,
        centerX: Float,
        centerY: Float,
        outputSize: Int
    ): Bitmap {
        val sw = source.width
        val sh = source.height
        val srcPixels = IntArray(sw * sh)
        source.getPixels(srcPixels, 0, sw, 0, 0, sw, sh)

        val dst = IntArray(outputSize * outputSize)
        val half = (outputSize - 1) * 0.5f

        var dstIdx = 0
        for (dy in 0 until outputSize) {
            val sy = centerY - half + dy
            val y0 = sy.toInt().coerceIn(0, sh - 1)
            val y1 = (y0 + 1).coerceAtMost(sh - 1)
            val fy = (sy - y0).coerceIn(0f, 1f)
            val ify = 1f - fy

            for (dx in 0 until outputSize) {
                val sx = centerX - half + dx
                if (sx < 0f || sx >= sw - 1f || sy < 0f || sy >= sh - 1f) {
                    dst[dstIdx++] = 0xFF000000.toInt()
                    continue
                }
                val x0 = sx.toInt()
                val x1 = x0 + 1
                val fx = sx - x0
                val ifx = 1f - fx

                val p00 = srcPixels[y0 * sw + x0]
                val p10 = srcPixels[y0 * sw + x1]
                val p01 = srcPixels[y1 * sw + x0]
                val p11 = srcPixels[y1 * sw + x1]

                val w00 = ifx * ify
                val w10 = fx * ify
                val w01 = ifx * fy
                val w11 = fx * fy

                val r = (((p00 shr 16) and 0xFF) * w00 +
                    ((p10 shr 16) and 0xFF) * w10 +
                    ((p01 shr 16) and 0xFF) * w01 +
                    ((p11 shr 16) and 0xFF) * w11).roundToInt().coerceIn(0, 255)
                val g = (((p00 shr 8) and 0xFF) * w00 +
                    ((p10 shr 8) and 0xFF) * w10 +
                    ((p01 shr 8) and 0xFF) * w01 +
                    ((p11 shr 8) and 0xFF) * w11).roundToInt().coerceIn(0, 255)
                val b = ((p00 and 0xFF) * w00 +
                    (p10 and 0xFF) * w10 +
                    (p01 and 0xFF) * w01 +
                    (p11 and 0xFF) * w11).roundToInt().coerceIn(0, 255)

                dst[dstIdx++] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return Bitmap.createBitmap(dst, outputSize, outputSize, Bitmap.Config.ARGB_8888)
    }
}
