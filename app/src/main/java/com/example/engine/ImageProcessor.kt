package com.example.engine

import android.graphics.Bitmap
import com.example.data.model.HistogramData
import com.example.data.model.ProcessingConfig
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Post-stack planetary image processor providing:
 * - Automated percentile histogram contrast stretch (black/white point leveling)
 * - Planet-masked RGB white balance
 * - Gamma & saturation adjustment
 * - Multi-scale unsharp mask / wavelet-like sharpening
 * - Before/After RGB + Luminance histograms for telemetry graphs
 */
object ImageProcessor {

    data class ProcessedOutput(
        val bitmap: Bitmap,
        val histogram: HistogramData
    )

    fun process(rawStack: Bitmap, config: ProcessingConfig): ProcessedOutput {
        val w = rawStack.width
        val h = rawStack.height
        val size = w * h
        val src = IntArray(size)
        rawStack.getPixels(src, 0, w, 0, 0, w, h)

        val rf = FloatArray(size)
        val gf = FloatArray(size)
        val bf = FloatArray(size)
        val lumaBeforeHist = IntArray(256)

        for (i in 0 until size) {
            val px = src[i]
            val r = (px shr 16) and 0xFF
            val g = (px shr 8) and 0xFF
            val b = px and 0xFF
            rf[i] = r.toFloat()
            gf[i] = g.toFloat()
            bf[i] = b.toFloat()
            val y = (0.299f * r + 0.587f * g + 0.114f * b).roundToInt().coerceIn(0, 255)
            lumaBeforeHist[y]++
        }

        // 1. Optional planet-masked RGB auto-balance (ignores deep sky background)
        if (config.rgbAutoBalance) {
            var rSum = 0.0
            var gSum = 0.0
            var bSum = 0.0
            var count = 0
            for (i in 0 until size) {
                val lum = 0.299f * rf[i] + 0.587f * gf[i] + 0.114f * bf[i]
                if (lum > 34f) {
                    rSum += rf[i]
                    gSum += gf[i]
                    bSum += bf[i]
                    count++
                }
            }
            if (count > 32) {
                val rAvg = (rSum / count).toFloat()
                val gAvg = (gSum / count).toFloat()
                val bAvg = (bSum / count).toFloat()
                val target = (rAvg + gAvg + bAvg) / 3f
                // Blend 45% toward neutral to preserve natural planetary hues (e.g. Mars/Jupiter)
                val strength = 0.45f
                val rGain = (1f + strength * ((target / max(1f, rAvg)) - 1f)).coerceIn(0.75f, 1.35f)
                val gGain = (1f + strength * ((target / max(1f, gAvg)) - 1f)).coerceIn(0.75f, 1.35f)
                val bGain = (1f + strength * ((target / max(1f, bAvg)) - 1f)).coerceIn(0.75f, 1.35f)
                for (i in 0 until size) {
                    rf[i] = (rf[i] * rGain).coerceIn(0f, 255f)
                    gf[i] = (gf[i] * gGain).coerceIn(0f, 255f)
                    bf[i] = (bf[i] * bGain).coerceIn(0f, 255f)
                }
            }
        }

        // 2. Automated contrast adjustment via percentile histogram stretch
        var lowClip = 0
        var highClip = 255
        if (config.autoContrast) {
            val lumaHist = IntArray(256)
            for (i in 0 until size) {
                val y = (0.299f * rf[i] + 0.587f * gf[i] + 0.114f * bf[i]).roundToInt().coerceIn(0, 255)
                lumaHist[y]++
            }
            // Compute clip points relative to non-zero planetary signal if sky dominates
            val skyPixels = lumaHist[0] + lumaHist[1] + lumaHist[2] + lumaHist[3]
            val activeTotal = (size - skyPixels).coerceAtLeast(size / 8)
            val lowTarget = (size * (config.clipLowPercent / 100f)).roundToInt().coerceAtLeast(1)
            val highTarget = (activeTotal * ((100f - config.clipHighPercent) / 100f)).roundToInt().coerceAtLeast(4)

            var acc = 0
            for (bin in 0..255) {
                acc += lumaHist[bin]
                if (acc >= lowTarget) {
                    lowClip = bin
                    break
                }
            }
            acc = 0
            for (bin in 255 downTo 0) {
                acc += lumaHist[bin]
                if (acc >= highTarget) {
                    highClip = bin
                    break
                }
            }

            // Cap aggressive black clipping so faint rings stay intact
            lowClip = lowClip.coerceIn(0, 65)
            highClip = highClip.coerceIn(max(lowClip + 40, 120), 255)

            val scale = 255f / max(1, highClip - lowClip)
            for (i in 0 until size) {
                rf[i] = ((rf[i] - lowClip) * scale).coerceIn(0f, 255f)
                gf[i] = ((gf[i] - lowClip) * scale).coerceIn(0f, 255f)
                bf[i] = ((bf[i] - lowClip) * scale).coerceIn(0f, 255f)
            }
        }

        // 3. Gamma LUT
        val invGamma = 1f / config.gamma.coerceIn(0.4f, 2.5f)
        val gammaLut = FloatArray(256) { v ->
            ((v / 255f).pow(invGamma) * 255f).coerceIn(0f, 255f)
        }
        for (i in 0 until size) {
            rf[i] = gammaLut[rf[i].roundToInt().coerceIn(0, 255)]
            gf[i] = gammaLut[gf[i].roundToInt().coerceIn(0, 255)]
            bf[i] = gammaLut[bf[i].roundToInt().coerceIn(0, 255)]
        }

        // 4. Multi-scale planetary sharpening (fine wavelet + medium detail layer)
        if (config.sharpenAmount > 0.01f) {
            val s = config.sharpenAmount.coerceIn(0f, 1.5f)
            val blurR1 = boxBlur3x3(rf, w, h)
            val blurG1 = boxBlur3x3(gf, w, h)
            val blurB1 = boxBlur3x3(bf, w, h)

            val blurR2 = boxBlur3x3(blurR1, w, h)
            val blurG2 = boxBlur3x3(blurG1, w, h)
            val blurB2 = boxBlur3x3(blurB1, w, h)

            val fineWeight = s * 0.95f
            val midWeight = s * 0.40f

            for (i in 0 until size) {
                // Softly suppress sharpening in ultra-dark sky pixels to keep background silky clean
                val lum = 0.299f * rf[i] + 0.587f * gf[i] + 0.114f * bf[i]
                val mask = ((lum - 10f) / 38f).coerceIn(0f, 1f)

                val fineR = rf[i] - blurR1[i]
                val fineG = gf[i] - blurG1[i]
                val fineB = bf[i] - blurB1[i]

                val midR = blurR1[i] - blurR2[i]
                val midG = blurG1[i] - blurG2[i]
                val midB = blurB1[i] - blurB2[i]

                rf[i] = (rf[i] + mask * (fineR * fineWeight + midR * midWeight)).coerceIn(0f, 255f)
                gf[i] = (gf[i] + mask * (fineG * fineWeight + midG * midWeight)).coerceIn(0f, 255f)
                bf[i] = (bf[i] + mask * (fineB * fineWeight + midB * midWeight)).coerceIn(0f, 255f)
            }
        }

        // 5. Saturation & build final pixels + output histograms
        val sat = config.saturation.coerceIn(0f, 2f)
        val out = IntArray(size)
        val rHist = IntArray(256)
        val gHist = IntArray(256)
        val bHist = IntArray(256)
        val lumaAfterHist = IntArray(256)

        for (i in 0 until size) {
            val l = 0.299f * rf[i] + 0.587f * gf[i] + 0.114f * bf[i]
            val r = (l + (rf[i] - l) * sat).roundToInt().coerceIn(0, 255)
            val g = (l + (gf[i] - l) * sat).roundToInt().coerceIn(0, 255)
            val b = (l + (bf[i] - l) * sat).roundToInt().coerceIn(0, 255)
            val y = (0.299f * r + 0.587f * g + 0.114f * b).roundToInt().coerceIn(0, 255)
            rHist[r]++
            gHist[g]++
            bHist[b]++
            lumaAfterHist[y]++
            out[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }

        val resultBitmap = Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
        return ProcessedOutput(
            bitmap = resultBitmap,
            histogram = HistogramData(
                red = rHist,
                green = gHist,
                blue = bHist,
                lumaBefore = lumaBeforeHist,
                lumaAfter = lumaAfterHist,
                lowClipBin = lowClip,
                highClipBin = highClip
            )
        )
    }

    private fun boxBlur3x3(src: FloatArray, w: Int, h: Int): FloatArray {
        val dst = FloatArray(w * h)
        for (y in 0 until h) {
            val y0 = max(0, y - 1)
            val y1 = y
            val y2 = min(h - 1, y + 1)
            val row0 = y0 * w
            val row1 = y1 * w
            val row2 = y2 * w
            for (x in 0 until w) {
                val x0 = max(0, x - 1)
                val x1 = x
                val x2 = min(w - 1, x + 1)
                // Weighted 1-2-1 Gaussian approximation
                val sum =
                    src[row0 + x0] + 2f * src[row0 + x1] + src[row0 + x2] +
                        2f * src[row1 + x0] + 4f * src[row1 + x1] + 2f * src[row1 + x2] +
                        src[row2 + x0] + 2f * src[row2 + x1] + src[row2 + x2]
                dst[row1 + x] = sum / 16f
            }
        }
        return dst
    }
}
