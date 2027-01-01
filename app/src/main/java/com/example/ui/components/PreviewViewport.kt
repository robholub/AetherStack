package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.FilterCenterFocus
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.LivePreviewSnapshot
import com.example.data.model.PlanetDetection
import com.example.data.model.PreviewMode
import com.example.ui.theme.LockedEmerald
import com.example.ui.theme.MonoFont
import com.example.ui.theme.ObservatorySlate
import com.example.ui.theme.ReticleCyan
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.VoidBlack

@Composable
fun PreviewViewport(
    isProcessing: Boolean,
    previewMode: PreviewMode,
    livePreview: LivePreviewSnapshot?,
    rawReferenceBitmap: Bitmap?,
    rawStackBitmap: Bitmap?,
    processedBitmap: Bitmap?,
    modifier: Modifier = Modifier,
    enforceAspectRatio: Boolean = true
) {
    var splitFraction by remember { mutableFloatStateOf(0.5f) }
    val previewDesc = stringResource(R.string.content_desc_live_preview)

    val sizedModifier = if (enforceAspectRatio) {
        modifier
            .fillMaxWidth()
            .aspectRatio(1.1f)
    } else {
        modifier
    }

    val bezelShape = RoundedCornerShape(24.dp)
    val rimBrush = Brush.verticalGradient(
        colors = listOf(
            if (isProcessing) ReticleCyan.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.28f),
            if (isProcessing) ReticleCyan.copy(alpha = 0.35f) else SurfaceBorder.copy(alpha = 0.65f),
            Color.Black.copy(alpha = 0.90f)
        )
    )

    Surface(
        modifier = sizedModifier
            .shadow(
                elevation = 14.dp,
                shape = bezelShape,
                ambientColor = Color.Black,
                spotColor = if (isProcessing) ReticleCyan.copy(alpha = 0.50f) else Color.Black
            )
            .semantics { contentDescription = previewDesc },
        shape = bezelShape,
        color = Color(0xFF101829),
        border = BorderStroke(width = 1.5.dp, brush = rimBrush)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(VoidBlack)
        ) {
            when {
                isProcessing && livePreview != null -> {
                    if (previewMode == PreviewMode.CROPPED && livePreview.croppedFrameBitmap != null) {
                        CroppedPreviewImage(
                            bitmap = livePreview.croppedFrameBitmap,
                            sharpness = livePreview.runningSharpness,
                            best = livePreview.runningBestSharpness
                        )
                    } else if (livePreview.fullFrameBitmap != null) {
                        TrackingOverlayView(
                            bitmap = livePreview.fullFrameBitmap,
                            detection = livePreview.detection,
                            frameIndex = livePreview.frameIndex,
                            totalFrames = livePreview.totalFrames,
                            sharpness = livePreview.runningSharpness
                        )
                    }
                }

                processedBitmap != null -> {
                    when (previewMode) {
                        PreviewMode.COMPARE -> {
                            val beforeBmp = rawReferenceBitmap ?: rawStackBitmap ?: processedBitmap
                            BeforeAfterSlider(
                                beforeBitmap = beforeBmp,
                                afterBitmap = processedBitmap,
                                splitFraction = splitFraction,
                                onSplitChange = { splitFraction = it }
                            )
                        }

                        PreviewMode.CROPPED -> {
                            val cropBmp = rawStackBitmap ?: processedBitmap
                            Image(
                                bitmap = cropBmp.asImageBitmap(),
                                contentDescription = stringResource(R.string.content_desc_stacked_result),
                                contentScale = ContentScale.Fit,
                                filterQuality = FilterQuality.Medium,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(14.dp)
                            )
                            OverlayTag(
                                text = "RAW STACK",
                                color = SolarAmber,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(12.dp)
                            )
                        }

                        PreviewMode.RAW_TRACKING -> {
                            val bmp = rawReferenceBitmap ?: processedBitmap
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = stringResource(R.string.content_desc_live_preview),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(14.dp)
                            )
                            OverlayTag(
                                text = "BEST SINGLE FRAME",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(12.dp)
                            )
                        }

                        PreviewMode.STACKED -> {
                            Image(
                                bitmap = processedBitmap.asImageBitmap(),
                                contentDescription = stringResource(R.string.content_desc_stacked_result),
                                contentScale = ContentScale.Fit,
                                filterQuality = FilterQuality.High,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(12.dp)
                            )
                            OverlayTag(
                                text = "FINAL STACK • PNG",
                                color = LockedEmerald,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(12.dp)
                            )
                        }
                    }
                }

                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FilterCenterFocus,
                            contentDescription = null,
                            tint = ReticleCyan.copy(alpha = 0.6f),
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Optical Viewport Standby",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackingOverlayView(
    bitmap: Bitmap,
    detection: PlanetDetection?,
    frameIndex: Int,
    totalFrames: Int,
    sharpness: Float
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = stringResource(R.string.content_desc_live_preview),
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )

        if (detection != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val bmpW = bitmap.width.toFloat().coerceAtLeast(1f)
                val bmpH = bitmap.height.toFloat().coerceAtLeast(1f)
                val scale = minOf(size.width / bmpW, size.height / bmpH)
                val offsetX = (size.width - bmpW * scale) / 2f
                val offsetY = (size.height - bmpH * scale) / 2f

                val left = offsetX + detection.boxLeft * scale
                val top = offsetY + detection.boxTop * scale
                val boxW = (detection.boxRight - detection.boxLeft) * scale
                val boxH = (detection.boxBottom - detection.boxTop) * scale
                val cx = offsetX + detection.centerX * scale
                val cy = offsetY + detection.centerY * scale

                // Subtle bounding frame
                drawRect(
                    color = ReticleCyan.copy(alpha = 0.25f),
                    topLeft = Offset(left, top),
                    size = Size(boxW, boxH),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f)
                )

                // Crisp corner brackets
                val bracket = minOf(boxW, boxH) * 0.2f
                val strokeW = 4f
                val c = ReticleCyan
                // Top-left
                drawLine(c, Offset(left, top), Offset(left + bracket, top), strokeW, StrokeCap.Round)
                drawLine(c, Offset(left, top), Offset(left, top + bracket), strokeW, StrokeCap.Round)
                // Top-right
                drawLine(c, Offset(left + boxW, top), Offset(left + boxW - bracket, top), strokeW, StrokeCap.Round)
                drawLine(c, Offset(left + boxW, top), Offset(left + boxW, top + bracket), strokeW, StrokeCap.Round)
                // Bottom-left
                drawLine(c, Offset(left, top + boxH), Offset(left + bracket, top + boxH), strokeW, StrokeCap.Round)
                drawLine(c, Offset(left, top + boxH), Offset(left, top + boxH - bracket), strokeW, StrokeCap.Round)
                // Bottom-right
                drawLine(c, Offset(left + boxW, top + boxH), Offset(left + boxW - bracket, top + boxH), strokeW, StrokeCap.Round)
                drawLine(c, Offset(left + boxW, top + boxH), Offset(left + boxW, top + boxH - bracket), strokeW, StrokeCap.Round)

                // Sub-pixel centroid crosshair
                val arm = 18f
                drawLine(SolarAmber, Offset(cx - arm, cy), Offset(cx + arm, cy), 2.5f)
                drawLine(SolarAmber, Offset(cx, cy - arm), Offset(cx, cy + arm), 2.5f)
                drawCircle(SolarAmber, radius = 4f, center = Offset(cx, cy))
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            OverlayTag(text = "LIVE LOCK • $frameIndex/$totalFrames", color = ReticleCyan)
            OverlayTag(text = "Q ${"%.1f".format(sharpness)}", color = SolarAmber)
        }

        if (detection != null) {
            OverlayTag(
                text = "XY ${"%.1f".format(detection.centerX)}, ${"%.1f".format(detection.centerY)}  CONF ${(detection.confidence * 100).toInt()}%",
                color = LockedEmerald,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(12.dp)
            )
        }
    }
}

@Composable
private fun CroppedPreviewImage(
    bitmap: Bitmap,
    sharpness: Float,
    best: Float
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = stringResource(R.string.content_desc_live_preview),
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp)
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = ReticleCyan.copy(alpha = 0.25f),
                radius = size.minDimension * 0.36f,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            OverlayTag(text = "ALIGNED CROP", color = ReticleCyan)
            OverlayTag(text = "BEST ${"%.1f".format(best)} • NOW ${"%.1f".format(sharpness)}", color = SolarAmber)
        }
    }
}

@Composable
private fun BeforeAfterSlider(
    beforeBitmap: Bitmap,
    afterBitmap: Bitmap,
    splitFraction: Float,
    onSplitChange: (Float) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val f = (change.position.x / size.width.toFloat().coerceAtLeast(1f))
                        .coerceIn(0.05f, 0.95f)
                    onSplitChange(f)
                }
            }
    ) {
        // Left side: Before (single frame)
        Image(
            bitmap = beforeBitmap.asImageBitmap(),
            contentDescription = "Single raw frame before stacking",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
        )

        // Right side clipped: After (stacked + auto-contrast)
        Image(
            bitmap = afterBitmap.asImageBitmap(),
            contentDescription = "Stacked and processed planet image",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
                .drawWithContent {
                    clipRect(left = size.width * splitFraction, top = 0f, right = size.width, bottom = size.height) {
                        this@drawWithContent.drawContent()
                    }
                }
        )

        // Divider line + handle
        Canvas(modifier = Modifier.fillMaxSize()) {
            val x = size.width * splitFraction
            drawLine(
                color = Color.White.copy(alpha = 0.85f),
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = 3f
            )
            drawCircle(color = ObservatorySlate, radius = 26f, center = Offset(x, size.height * 0.5f))
            drawCircle(
                color = ReticleCyan,
                radius = 26f,
                center = Offset(x, size.height * 0.5f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            OverlayTag(text = "SINGLE FRAME", color = SolarAmber)
            OverlayTag(text = "STACK + LEVEL", color = LockedEmerald)
        }

        OverlayTag(
            text = "Drag to compare",
            color = ReticleCyan,
            icon = Icons.Rounded.Compare,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(12.dp)
        )
    }
}

@Composable
private fun OverlayTag(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = VoidBlack.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                color = color,
                maxLines = 1
            )
        }
    }
}
