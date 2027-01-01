package com.example.engine

import android.graphics.Bitmap
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Evaluates planetary frame sharpness using a composite of Laplacian variance
 * (fine surface/ring detail), Sobel gradient energy (limb & edge crispness),
 * and RMS contrast (atmospheric transparency).
 */
object FrameQualityScorer {

    data class QualityBreakdown(
        val compositeScore: Float,
        val laplacianVariance: Float,
        val sobelEnergy: Float,
        val contrastRms: Float
    )

    fun score(bitmap: Bitmap): QualityBreakdown {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 4 || h < 4) {
            return QualityBreakdown(0f, 0f, 0f, 0f)
        }

        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, 1.coerceAtLeast(h))

        val luma = FloatArray(w * h)
        var sum = 0.0
        for (i in pixels.indices) {
            val px = pixels[i]
            val r = (px shr 16) and 0xFF
            val g = (px shr 8) and 0xFF
            val b = px and 0xFF
            val l = 0.299f * r + 0.587f * g + 0.114f * b
            luma[i] = l
            sum += l
        }

        val mean = (sum / luma.size).toFloat()
        var varSum = 0.0
        for (i in luma.indices) {
            val d = luma[i] - mean
            varSum += d * d
        }
        val contrastRms = sqrt(varSum / max(1, luma.size)).toFloat()

        // Evaluate inner region to avoid border artifacts
        var lapSum = 0.0
        var lapSqSum = 0.0
        var sobelSum = 0.0
        var activeCount = 0

        for (y in 1 until h - 1) {
            val row = y * w
            val rowUp = (y - 1) * w
            val rowDn = (y + 1) * w
            for (x in 1 until w - 1) {
                val c = luma[row + x]
                // Focus scoring primarily on planet & bright halo (still counts faint ring edges)
                val up = luma[rowUp + x]
                val dn = luma[rowDn + x]
                val lt = luma[row + x - 1]
                val rt = luma[row + x + 1]

                val lap = -4f * c + up + dn + lt + rt
                lapSum += lap
                lapSqSum += lap * lap

                val ul = luma[rowUp + x - 1]
                val ur = luma[rowUp + x + 1]
                val dl = luma[rowDn + x - 1]
                val dr = luma[rowDn + x + 1]

                val gx = -ul - 2f * lt - dl + ur + 2f * rt + dr
                val gy = -ul - 2f * up - ur + dl + 2f * dn + dr
                sobelSum += gx * gx + gy * gy
                activeCount++
            }
        }

        val n = max(1, activeCount).toDouble()
        val lapMean = lapSum / n
        val laplacianVariance = (lapSqSum / n - lapMean * lapMean).coerceAtLeast(0.0).toFloat()
        val sobelEnergy = sqrt(sobelSum / n).toFloat()

        // Normalize into an intuitive lucky-imaging sharpness score
        val composite = (
            laplacianVariance * 0.42f +
                sobelEnergy * 1.15f +
                contrastRms * 0.35f
            ).coerceAtLeast(0f)

        return QualityBreakdown(
            compositeScore = composite,
            laplacianVariance = laplacianVariance,
            sobelEnergy = sobelEnergy,
            contrastRms = contrastRms
        )
    }
}
