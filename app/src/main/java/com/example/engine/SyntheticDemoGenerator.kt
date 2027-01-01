package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Generates realistic synthetic planetary seeing frames (Jupiter or Saturn) with
 * atmospheric blur fluctuations, mount tracking drift, and photon noise so users can
 * immediately test the full lucky-imaging pipeline offline without an existing video.
 * Frames pass through the exact same PlanetDetector, FrameQualityScorer, stacking,
 * and ImageProcessor code paths as real MP4/MTS video files.
 */
object SyntheticDemoGenerator {

    enum class DemoTarget(val fileName: String, val label: String) {
        JUPITER("jupiter_seeing_demo.mp4", "Jupiter Demo"),
        SATURN("saturn_rings_demo.mp4", "Saturn Demo")
    }

    data class DemoSequence(
        val target: DemoTarget,
        val width: Int,
        val height: Int,
        val frameCount: Int,
        val durationMs: Long,
        val frameAt: (index: Int) -> Bitmap
    )

    fun createSequence(target: DemoTarget = DemoTarget.JUPITER, frameCount: Int = 48): DemoSequence {
        val width = 480
        val height = 360
        val basePlanet = renderSharpPlanetTemplate(target, 210)
        val rng = Random(4207L + target.ordinal * 913L)

        // Precompute realistic seeing curve: sharp lucid pockets mixed with turbulent blurs
        val blurRadii = IntArray(frameCount) { idx ->
            val phase = idx.toDouble() / frameCount * PI * 6.0
            val wave = 0.5 + 0.5 * sin(phase)
            val luckyPocket = if ((idx % 11) in 1..3) -1.2 else 0.0
            val gust = if ((idx % 13) == 7) 2.2 else 0.0
            (0.4 + wave * 2.8 + luckyPocket + gust + rng.nextDouble(-0.4, 0.7))
                .roundToInt()
                .coerceIn(0, 5)
        }

        // Precompute realistic drifting mount trajectory (periodic error + wind jitter)
        val driftXs = FloatArray(frameCount) { idx ->
            val t = idx.toFloat() / frameCount
            (sin(t * 2f * PI.toFloat()) * 26f +
                sin(t * 7.5f * PI.toFloat()) * 6f +
                rng.nextFloat() * 4f - 2f)
        }
        val driftYs = FloatArray(frameCount) { idx ->
            val t = idx.toFloat() / frameCount
            (cos(t * 1.6f * PI.toFloat()) * 19f +
                sin(t * 9.0f * PI.toFloat()) * 5f +
                rng.nextFloat() * 4f - 2f)
        }

        // Occasional passing cloud dimming
        val hazeAlpha = FloatArray(frameCount) { idx ->
            if (idx in 18..20 || idx == 35) 0.76f else (0.94f + rng.nextFloat() * 0.06f)
        }

        return DemoSequence(
            target = target,
            width = width,
            height = height,
            frameCount = frameCount,
            durationMs = frameCount * 40L,
            frameAt = { idx ->
                val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(out)
                canvas.drawColor(Color.rgb(4, 6, 12))

                val blur = blurRadii[idx]
                val planetFrame = if (blur > 0) softBlur(basePlanet, blur) else basePlanet

                val cx = width * 0.5f + driftXs[idx]
                val cy = height * 0.5f + driftYs[idx]
                val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply {
                    alpha = (hazeAlpha[idx] * 255f).roundToInt().coerceIn(120, 255)
                }
                canvas.drawBitmap(
                    planetFrame,
                    cx - planetFrame.width * 0.5f,
                    cy - planetFrame.height * 0.5f,
                    paint
                )

                // Inject realistic camera sensor shot noise (demonstrates real stacking SNR gain)
                addSensorNoise(out, seed = idx * 31337L + 17L, amplitude = 11 + blur * 2)
                out
            }
        )
    }

    private fun renderSharpPlanetTemplate(target: DemoTarget, size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.TRANSPARENT)

        val cx = size * 0.5f
        val cy = size * 0.5f

        if (target == DemoTarget.JUPITER) {
            val radius = size * 0.31f
            val disc = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val dCanvas = Canvas(disc)
            val px = IntArray(size * size)
            for (y in 0 until size) {
                for (x in 0 until size) {
                    val nx = (x - cx) / radius
                    val ny = (y - cy) / radius
                    val r2 = nx * nx + ny * ny
                    if (r2 > 1.0f) continue
                    val nz = kotlin.math.sqrt((1f - r2).coerceAtLeast(0f))
                    // Subtle limb darkening
                    val limb = (0.34f + 0.66f * Math.pow(nz.toDouble(), 0.52).toFloat())
                        .coerceIn(0f, 1f)

                    // Rich zonal cloud bands + turbulence swirls
                    val swirl = sin(nx * 5.2f + ny * 9.0f) * 0.035f +
                        cos(nx * 11.0f - ny * 16.0f) * 0.018f
                    val lat = ny + swirl

                    var r = 178f
                    var g = 152f
                    var b = 122f

                    val bandA = sin(lat * 17.5f)
                    val bandB = cos(lat * 31.0f)
                    if (bandA > 0.2f) {
                        // Warm ochre belt
                        r = 166f + bandB * 18f
                        g = 112f + bandB * 14f
                        b = 76f + bandB * 10f
                    } else if (bandA < -0.25f) {
                        // Cream equatorial zone
                        r = 212f + bandB * 12f
                        g = 196f + bandB * 12f
                        b = 168f + bandB * 14f
                    }

                    // Polar darkening
                    val pole = kotlin.math.abs(ny)
                    if (pole > 0.62f) {
                        val pMix = ((pole - 0.62f) / 0.38f).coerceIn(0f, 1f)
                        r = r * (1f - 0.32f * pMix) + 88f * pMix
                        g = g * (1f - 0.30f * pMix) + 86f * pMix
                        b = b * (1f - 0.22f * pMix) + 92f * pMix
                    }

                    // Great Red Spot
                    val grsDx = (nx - 0.28f) / 0.24f
                    val grsDy = (ny - 0.30f) / 0.13f
                    val grsD = grsDx * grsDx + grsDy * grsDy
                    if (grsD < 1.0f) {
                        val gWeight = (1f - grsD).coerceIn(0f, 1f)
                        r = r * (1f - gWeight) + (196f + sin(grsD * 12f) * 14f) * gWeight
                        g = g * (1f - gWeight) + 88f * gWeight
                        b = b * (1f - gWeight) + 58f * gWeight
                    }

                    val ri = (r * limb * 0.88f).roundToInt().coerceIn(0, 255)
                    val gi = (g * limb * 0.88f).roundToInt().coerceIn(0, 255)
                    val bi = (b * limb * 0.88f).roundToInt().coerceIn(0, 255)
                    px[y * size + x] = (0xFF shl 24) or (ri shl 16) or (gi shl 8) or bi
                }
            }
            disc.setPixels(px, 0, size, 0, 0, size, size)
            dCanvas.drawCircle(cx + radius * 1.48f, cy - radius * 0.28f, 2.3f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(218, 206, 178)
            })
            dCanvas.drawCircle(cx - radius * 1.38f, cy + radius * 0.42f, 1.9f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(185, 198, 214)
            })
            canvas.drawBitmap(disc, 0f, 0f, null)
        } else {
            // Saturn with crisp tilted rings & Cassini division
            val radius = size * 0.21f
            canvas.save()
            canvas.rotate(-18f, cx, cy)
            val backRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = radius * 0.42f
                color = Color.rgb(184, 168, 134)
            }
            val outerRect = RectF(cx - radius * 2.05f, cy - radius * 0.62f, cx + radius * 2.05f, cy + radius * 0.62f)
            canvas.drawArc(outerRect, 180f, 180f, false, backRingPaint)

            // Cassini gap
            val cassiniPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = radius * 0.08f
                color = Color.rgb(16, 18, 28)
            }
            val gapRect = RectF(cx - radius * 1.95f, cy - radius * 0.59f, cx + radius * 1.95f, cy + radius * 0.59f)
            canvas.drawArc(gapRect, 180f, 180f, false, cassiniPaint)

            // Planet globe
            val globePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx - radius * 0.22f,
                    cy - radius * 0.26f,
                    radius * 1.25f,
                    intArrayOf(
                        Color.rgb(218, 198, 152),
                        Color.rgb(176, 154, 114),
                        Color.rgb(98, 84, 62)
                    ),
                    floatArrayOf(0f, 0.68f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(cx, cy, radius, globePaint)

            // Front half of rings
            val innerRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = radius * 0.44f
                color = Color.rgb(198, 182, 146)
            }
            canvas.drawArc(outerRect, 0f, 180f, false, innerRingPaint)
            canvas.drawArc(gapRect, 0f, 180f, false, cassiniPaint)
            canvas.restore()
        }
        return bmp
    }

    private fun softBlur(src: Bitmap, radius: Int): Bitmap {
        val w = src.width
        val h = src.height
        var buf = IntArray(w * h)
        src.getPixels(buf, 0, w, 0, 0, w, h)
        val tmp = IntArray(w * h)
        val r = radius.coerceIn(1, 5)
        val div = r * 2 + 1

        repeat(2) {
            // Horizontal pass
            for (y in 0 until h) {
                val row = y * w
                for (x in 0 until w) {
                    var sr = 0; var sg = 0; var sb = 0; var sa = 0
                    for (k in -r..r) {
                        val px = buf[row + (x + k).coerceIn(0, w - 1)]
                        sa += (px ushr 24) and 0xFF
                        sr += (px shr 16) and 0xFF
                        sg += (px shr 8) and 0xFF
                        sb += px and 0xFF
                    }
                    tmp[row + x] = ((sa / div) shl 24) or
                        ((sr / div) shl 16) or
                        ((sg / div) shl 8) or
                        (sb / div)
                }
            }
            // Vertical pass
            for (y in 0 until h) {
                for (x in 0 until w) {
                    var sr = 0; var sg = 0; var sb = 0; var sa = 0
                    for (k in -r..r) {
                        val px = tmp[(y + k).coerceIn(0, h - 1) * w + x]
                        sa += (px ushr 24) and 0xFF
                        sr += (px shr 16) and 0xFF
                        sg += (px shr 8) and 0xFF
                        sb += px and 0xFF
                    }
                    buf[y * w + x] = ((sa / div) shl 24) or
                        ((sr / div) shl 16) or
                        ((sg / div) shl 8) or
                        (sb / div)
                }
            }
        }
        return Bitmap.createBitmap(buf, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun addSensorNoise(bitmap: Bitmap, seed: Long, amplitude: Int) {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val rng = Random(seed)
        val range = max(2, amplitude)
        for (i in pixels.indices) {
            val px = pixels[i]
            val n = rng.nextInt(-range, range + 1)
            val nr = ((px shr 16) and 0xFF) + n + rng.nextInt(-3, 4)
            val ng = ((px shr 8) and 0xFF) + n + rng.nextInt(-3, 4)
            val nb = (px and 0xFF) + n + rng.nextInt(-3, 4)
            pixels[i] = (0xFF shl 24) or
                (nr.coerceIn(0, 255) shl 16) or
                (ng.coerceIn(0, 255) shl 8) or
                nb.coerceIn(0, 255)
        }
        bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
    }
}
