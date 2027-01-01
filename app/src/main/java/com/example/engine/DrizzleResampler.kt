package com.example.engine

import android.graphics.Bitmap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Scientifically faithful, zero-hallucination planetary upscaling:
 *
 * 1. **Multi-Frame Sub-Pixel Drizzle** (Fruchter & Hook / Hubble method):
 *    Projects each kept raw video frame's actual pixel values directly onto a finer
 *    output grid (1.5x or 2.0x) shifted by the exact sub-pixel planet centroid.
 *    Because mount drift naturally dithers the planet by fractional pixels across frames,
 *    averaging those shifted drops recovers real sub-pixel detail without inventing fake features.
 *
 * 2. **Lanczos-3 Windowed Sinc Resampling**:
 *    High-accuracy separable 6-tap interpolation for clean enlargement of an already-stacked
 *    image without the mushiness of bilinear filtering or AI hallucination.
 */
object DrizzleResampler {

    /**
     * Thread-safe single-threaded accumulator for multi-frame Drizzle stacking.
     */
    class DrizzleAccumulator(
        val outputSize: Int,
        val scaleFactor: Float,
        private val pixfrac: Float = 0.72f
    ) {
        private val pixelCount = outputSize * outputSize
        private val rAcc = FloatArray(pixelCount)
        private val gAcc = FloatArray(pixelCount)
        private val bAcc = FloatArray(pixelCount)
        private val wAcc = FloatArray(pixelCount)
        private var inputCount = 0

        /**
         * Drops a raw decoded frame directly onto the higher-resolution output grid using its
         * sub-pixel centroid [centerX], [centerY] and sharpness weight [frameWeight].
         */
        fun addFrame(
            source: Bitmap,
            centerX: Float,
            centerY: Float,
            frameWeight: Float
        ) {
            val sw = source.width
            val sh = source.height
            val srcPixels = IntArray(sw * sh)
            source.getPixels(srcPixels, 0, sw, 0, 0, sw, sh)

            val outHalf = (outputSize - 1) * 0.5f
            val invScale = 1f / scaleFactor
            // Input-space half-width that fits inside output canvas (+1 px padding)
            val srcHalf = outHalf * invScale + 1.5f

            val xStart = floor(centerX - srcHalf).toInt().coerceIn(0, sw - 1)
            val xEnd = ceil(centerX + srcHalf).toInt().coerceIn(0, sw - 1)
            val yStart = floor(centerY - srcHalf).toInt().coerceIn(0, sh - 1)
            val yEnd = ceil(centerY + srcHalf).toInt().coerceIn(0, sh - 1)

            // Drop radius in output pixels (pixfrac < 1 shrinks drop for sharper Drizzle PSF)
            val dropHalf = (pixfrac * scaleFactor * 0.5f).coerceIn(0.38f, scaleFactor * 0.65f)
            val weight = frameWeight.coerceAtLeast(0.01f)

            for (sy in yStart..yEnd) {
                val oyCenter = (sy - centerY) * scaleFactor + outHalf
                val oyMin = floor(oyCenter - dropHalf).toInt().coerceAtLeast(0)
                val oyMax = ceil(oyCenter + dropHalf).toInt().coerceAtMost(outputSize - 1)
                if (oyMin > oyMax) continue

                val srcRow = sy * sw
                for (sx in xStart..xEnd) {
                    val oxCenter = (sx - centerX) * scaleFactor + outHalf
                    val oxMin = floor(oxCenter - dropHalf).toInt().coerceAtLeast(0)
                    val oxMax = ceil(oxCenter + dropHalf).toInt().coerceAtMost(outputSize - 1)
                    if (oxMin > oxMax) continue

                    val px = srcPixels[srcRow + sx]
                    val r = ((px shr 16) and 0xFF).toFloat()
                    val g = ((px shr 8) and 0xFF).toFloat()
                    val b = (px and 0xFF).toFloat()

                    val dLeft = oxCenter - dropHalf
                    val dRight = oxCenter + dropHalf
                    val dTop = oyCenter - dropHalf
                    val dBottom = oyCenter + dropHalf

                    for (oy in oyMin..oyMax) {
                        val overlapY = min(dBottom, oy + 0.5f) - max(dTop, oy - 0.5f)
                        if (overlapY <= 0f) continue
                        val dstRow = oy * outputSize
                        for (ox in oxMin..oxMax) {
                            val overlapX = min(dRight, ox + 0.5f) - max(dLeft, ox - 0.5f)
                            if (overlapX <= 0f) continue
                            val areaW = overlapX * overlapY * weight
                            val dstIdx = dstRow + ox
                            rAcc[dstIdx] += r * areaW
                            gAcc[dstIdx] += g * areaW
                            bAcc[dstIdx] += b * areaW
                            wAcc[dstIdx] += areaW
                        }
                    }
                }
            }
            inputCount++
        }

        /**
         * Normalizes accumulated photon weights into the final RGB bitmap.
         * Any sparse output pixel with near-zero coverage (rare with small frame counts)
         * is cleanly filled from its immediate neighbors so no black pinholes appear.
         */
        fun buildBitmap(): Bitmap {
            val out = IntArray(pixelCount)
            val missing = ArrayList<Int>()

            for (i in 0 until pixelCount) {
                val w = wAcc[i]
                if (w > 1e-5f) {
                    val r = (rAcc[i] / w).roundToInt().coerceIn(0, 255)
                    val g = (gAcc[i] / w).roundToInt().coerceIn(0, 255)
                    val b = (bAcc[i] / w).roundToInt().coerceIn(0, 255)
                    out[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                } else {
                    out[i] = 0xFF000000.toInt()
                    missing.add(i)
                }
            }

            // Fill any isolated under-sampled pixels from adjacent covered pixels
            if (missing.isNotEmpty() && inputCount > 0) {
                val copy = out.copyOf()
                for (idx in missing) {
                    val y = idx / outputSize
                    val x = idx % outputSize
                    var sr = 0
                    var sg = 0
                    var sb = 0
                    var cnt = 0
                    for (ny in max(0, y - 1)..min(outputSize - 1, y + 1)) {
                        for (nx in max(0, x - 1)..min(outputSize - 1, x + 1)) {
                            val ni = ny * outputSize + nx
                            if (wAcc[ni] > 1e-5f) {
                                val p = copy[ni]
                                sr += (p shr 16) and 0xFF
                                sg += (p shr 8) and 0xFF
                                sb += p and 0xFF
                                cnt++
                            }
                        }
                    }
                    if (cnt > 0) {
                        out[idx] = (0xFF shl 24) or
                            ((sr / cnt) shl 16) or
                            ((sg / cnt) shl 8) or
                            (sb / cnt)
                    }
                }
            }

            return Bitmap.createBitmap(out, outputSize, outputSize, Bitmap.Config.ARGB_8888)
        }
    }

    /**
     * Separable Lanczos-3 (a = 3) windowed sinc resampler for crisp, accurate upscaling
     * of a stacked planetary image without introducing synthetic/hallucinated detail.
     */
    fun resampleLanczos3(source: Bitmap, scaleFactor: Float, maxSidePx: Int = 960): Bitmap {
        if (scaleFactor <= 1.01f) return source
        val sw = source.width
        val sh = source.height
        val targetW = (sw * scaleFactor).roundToInt().coerceIn(sw, maxSidePx)
        val targetH = (sh * scaleFactor).roundToInt().coerceIn(sh, maxSidePx)
        if (targetW == sw && targetH == sh) return source

        val srcPixels = IntArray(sw * sh)
        source.getPixels(srcPixels, 0, sw, 0, 0, sw, sh)

        val a = 3
        val ratioX = sw.toFloat() / targetW.toFloat()
        val ratioY = sh.toFloat() / targetH.toFloat()

        // Horizontal pass: sw x sh -> targetW x sh
        val tmpR = FloatArray(targetW * sh)
        val tmpG = FloatArray(targetW * sh)
        val tmpB = FloatArray(targetW * sh)

        for (tx in 0 until targetW) {
            val center = (tx + 0.5f) * ratioX - 0.5f
            val start = floor(center - a + 1).toInt().coerceIn(0, sw - 1)
            val end = ceil(center + a).toInt().coerceIn(0, sw - 1)
            val count = end - start + 1
            val weights = FloatArray(count)
            var wSum = 0f
            for (k in 0 until count) {
                val w = lanczosKernel(center - (start + k), a)
                weights[k] = w
                wSum += w
            }
            val invSum = if (abs(wSum) > 1e-6f) 1f / wSum else 1f
            for (k in 0 until count) weights[k] *= invSum

            for (y in 0 until sh) {
                val srcRow = y * sw
                var r = 0f
                var g = 0f
                var b = 0f
                for (k in 0 until count) {
                    val px = srcPixels[srcRow + start + k]
                    val w = weights[k]
                    r += ((px shr 16) and 0xFF) * w
                    g += ((px shr 8) and 0xFF) * w
                    b += (px and 0xFF) * w
                }
                val dstIdx = y * targetW + tx
                tmpR[dstIdx] = r.coerceIn(0f, 255f)
                tmpG[dstIdx] = g.coerceIn(0f, 255f)
                tmpB[dstIdx] = b.coerceIn(0f, 255f)
            }
        }

        // Vertical pass: targetW x sh -> targetW x targetH
        val out = IntArray(targetW * targetH)
        for (ty in 0 until targetH) {
            val center = (ty + 0.5f) * ratioY - 0.5f
            val start = floor(center - a + 1).toInt().coerceIn(0, sh - 1)
            val end = ceil(center + a).toInt().coerceIn(0, sh - 1)
            val count = end - start + 1
            val weights = FloatArray(count)
            var wSum = 0f
            for (k in 0 until count) {
                val w = lanczosKernel(center - (start + k), a)
                weights[k] = w
                wSum += w
            }
            val invSum = if (abs(wSum) > 1e-6f) 1f / wSum else 1f
            for (k in 0 until count) weights[k] *= invSum

            val outRow = ty * targetW
            for (tx in 0 until targetW) {
                var r = 0f
                var g = 0f
                var b = 0f
                for (k in 0 until count) {
                    val srcIdx = (start + k) * targetW + tx
                    val w = weights[k]
                    r += tmpR[srcIdx] * w
                    g += tmpG[srcIdx] * w
                    b += tmpB[srcIdx] * w
                }
                val ri = r.roundToInt().coerceIn(0, 255)
                val gi = g.roundToInt().coerceIn(0, 255)
                val bi = b.roundToInt().coerceIn(0, 255)
                out[outRow + tx] = (0xFF shl 24) or (ri shl 16) or (gi shl 8) or bi
            }
        }

        return Bitmap.createBitmap(out, targetW, targetH, Bitmap.Config.ARGB_8888)
    }

    private fun lanczosKernel(x: Float, a: Int): Float {
        if (abs(x) < 1e-6f) return 1f
        if (abs(x) >= a) return 0f
        val px = PI * x
        val pa = px / a
        return ((sin(px) / px) * (sin(pa) / pa)).toFloat()
    }
}
