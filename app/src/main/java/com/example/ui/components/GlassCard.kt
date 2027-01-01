package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.IrisViolet
import com.example.ui.theme.MonoFont
import com.example.ui.theme.ObservatorySlate
import com.example.ui.theme.ReticleCyan
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.VoidBlack

/**
 * Rich multi-layered deep-space backdrop giving foreground cards true atmospheric depth.
 */
@Composable
fun ObservatoryBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0A1120),
                        VoidBlack,
                        Color(0xFF04070E)
                    )
                )
            )
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(ReticleCyan.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(size.width * 0.88f, size.height * 0.06f),
                        radius = size.maxDimension * 0.56f
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(IrisViolet.copy(alpha = 0.12f), Color.Transparent),
                        center = Offset(size.width * 0.08f, size.height * 0.42f),
                        radius = size.maxDimension * 0.52f
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(SolarAmber.copy(alpha = 0.08f), Color.Transparent),
                        center = Offset(size.width * 0.92f, size.height * 0.86f),
                        radius = size.maxDimension * 0.46f
                    )
                )
            }
    ) {
        content()
    }
}

/**
 * Sculpted 3D optical-instrument card featuring ambient drop shadow, directional
 * top-to-bottom surface shading, bright top specular rim highlight, and soft lens sheen.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    borderColor: Color = SurfaceBorder.copy(alpha = 0.85f),
    highlightGlow: Color? = null,
    contentPadding: Dp = 16.dp,
    elevation: Dp = 10.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val topFace = highlightGlow?.let {
        Color.LerpSafe(Color(0xFF1F2E4C), it, 0.16f)
    } ?: Color(0xFF1F2D49)
    val midFace = Color(0xFF131D32)
    val bottomFace = Color(0xFF0A101E)

    val bgBrush = Brush.verticalGradient(
        colors = listOf(topFace, midFace, bottomFace)
    )

    val rimBrush = Brush.verticalGradient(
        colors = listOf(
            (highlightGlow ?: Color.White).copy(alpha = 0.42f),
            borderColor.copy(alpha = 0.55f),
            Color.Black.copy(alpha = 0.85f)
        )
    )

    Surface(
        modifier = modifier.shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = Color.Black,
            spotColor = (highlightGlow ?: Color(0xFF000000)).copy(alpha = 0.42f)
        ),
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(1.2.dp, rimBrush),
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .background(bgBrush)
                .drawBehind {
                    // Subtle overhead specular sheen across the upper bevel
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.08f),
                                Color.Transparent
                            ),
                            startY = 0f,
                            endY = size.height * 0.28f
                        )
                    )
                    // Recessed dark inner shadow line along the bottom lip
                    drawLine(
                        color = Color.Black.copy(alpha = 0.55f),
                        start = Offset(12f, size.height - 1f),
                        end = Offset(size.width - 12f, size.height - 1f),
                        strokeWidth = 3f
                    )
                }
                .padding(contentPadding),
            content = content
        )
    }
}

/**
 * Raised 3D tactile action button with luminous gradient face, top specular highlight,
 * darker physical base lip, and ambient shadow so key CTAs feel genuinely pressable.
 */
@Composable
fun RaisedActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accentColor: Color = ReticleCyan,
    contentColor: Color = VoidBlack,
    enabled: Boolean = true,
    loading: Boolean = false,
    height: Dp = 52.dp
) {
    val shape = RoundedCornerShape(16.dp)
    val baseLipColor = if (enabled) Color.LerpSafe(accentColor, Color.Black, 0.42f) else Color(0xFF1A2233)
    val faceBrush = if (enabled) {
        Brush.verticalGradient(
            colors = listOf(
                Color.LerpSafe(accentColor, Color.White, 0.26f),
                accentColor,
                Color.LerpSafe(accentColor, Color.Black, 0.14f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(Color(0xFF283246), Color(0xFF1E2636))
        )
    }

    val effectiveContentColor = if (enabled) contentColor else Color(0xFF7B89A3)

    Box(
        modifier = modifier
            .height(height)
            .shadow(
                elevation = if (enabled) 10.dp else 0.dp,
                shape = shape,
                ambientColor = Color.Black,
                spotColor = if (enabled) accentColor.copy(alpha = 0.55f) else Color.Black
            )
            .clip(shape)
            .background(baseLipColor)
            .clickable(enabled = enabled && !loading, onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 3.dp)
                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 14.dp, bottomEnd = 14.dp))
                .background(faceBrush)
                .drawBehind {
                    if (enabled) {
                        drawLine(
                            color = Color.White.copy(alpha = 0.45f),
                            start = Offset(20f, 1.5f),
                            end = Offset(size.width - 20f, 1.5f),
                            strokeWidth = 2f
                        )
                    }
                }
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = effectiveContentColor
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                } else if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = effectiveContentColor,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    color = effectiveContentColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Raised dark anodized secondary button with subtle top bevel highlight and crisp single-line label.
 */
@Composable
fun RaisedSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accentColor: Color = ReticleCyan,
    enabled: Boolean = true,
    height: Dp = 48.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp)
) {
    val shape = RoundedCornerShape(14.dp)
    val baseColor = Color(0xFF0A0F1A)
    val topGrad = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF22314E),
            Color(0xFF152036),
            Color(0xFF0F1728)
        )
    )
    val rimBrush = Brush.verticalGradient(
        colors = listOf(
            accentColor.copy(alpha = if (enabled) 0.52f else 0.16f),
            SurfaceBorder.copy(alpha = 0.5f),
            Color.Black.copy(alpha = 0.85f)
        )
    )
    val tint = if (enabled) accentColor else Color(0xFF6B7A96)

    Box(
        modifier = modifier
            .height(height)
            .shadow(
                elevation = if (enabled) 6.dp else 0.dp,
                shape = shape,
                ambientColor = Color.Black,
                spotColor = accentColor.copy(alpha = 0.25f)
            )
            .clip(shape)
            .background(baseColor)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 2.5.dp),
            shape = shape,
            color = Color.Transparent,
            border = BorderStroke(1.dp, rimBrush)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(topGrad)
                    .padding(contentPadding),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (icon != null) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(18.dp)
                        )
                        if (text.isNotEmpty()) {
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                    }
                    if (text.isNotEmpty()) {
                        Text(
                            text = text,
                            style = MaterialTheme.typography.labelLarge,
                            color = tint,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * 3D clickable navigation/action banner with weight-safe layout so labels never squish or break awkwardly.
 */
@Composable
fun RaisedActionBanner(
    title: String,
    subtitle: String,
    actionLabel: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(18.dp)
    val rimBrush = Brush.verticalGradient(
        colors = listOf(
            accent.copy(alpha = 0.55f),
            accent.copy(alpha = 0.22f),
            Color.Black.copy(alpha = 0.85f)
        )
    )
    val faceBrush = Brush.horizontalGradient(
        colors = listOf(
            Color.LerpSafe(Color(0xFF1A253D), accent, 0.14f),
            Color(0xFF121A2C),
            Color(0xFF0E1525)
        )
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 8.dp,
                shape = shape,
                ambientColor = Color.Black,
                spotColor = accent.copy(alpha = 0.30f)
            )
            .clip(shape)
            .background(Color(0xFF080D17))
            .clickable(onClick = onClick)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 2.5.dp),
            shape = shape,
            color = Color.Transparent,
            border = BorderStroke(1.1.dp, rimBrush)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(faceBrush)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .shadow(4.dp, RoundedCornerShape(12.dp), spotColor = accent.copy(alpha = 0.5f))
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(accent.copy(alpha = 0.28f), accent.copy(alpha = 0.12f))
                            )
                        )
                        .drawBehind {
                            drawRoundRect(
                                color = accent.copy(alpha = 0.55f),
                                cornerRadius = CornerRadius(12.dp.toPx()),
                                style = Stroke(width = 1.dp.toPx())
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                        color = accent.copy(alpha = 0.92f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun TelemetryPill(
    label: String,
    value: String,
    accent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(14.dp)
    val rimBrush = Brush.verticalGradient(
        colors = listOf(
            accent.copy(alpha = 0.50f),
            SurfaceBorder.copy(alpha = 0.55f),
            Color.Black.copy(alpha = 0.85f)
        )
    )
    Surface(
        modifier = modifier.shadow(
            elevation = 6.dp,
            shape = shape,
            ambientColor = Color.Black,
            spotColor = accent.copy(alpha = 0.25f)
        ),
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, rimBrush)
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF1B2842),
                            ObservatorySlate,
                            Color(0xFF0A101D)
                        )
                    )
                )
                .drawBehind {
                    // Glowing top instrument indicator bar
                    drawLine(
                        color = accent.copy(alpha = 0.85f),
                        start = Offset(10.dp.toPx(), 1.5f),
                        end = Offset(size.width * 0.45f, 1.5f),
                        strokeWidth = 2.dp.toPx()
                    )
                }
                .padding(horizontal = 10.dp, vertical = 9.dp)
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.size(3.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFont),
                color = accent,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun StatusBadge(
    text: String,
    color: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.shadow(4.dp, CircleShape, spotColor = color.copy(alpha = 0.35f)),
        shape = CircleShape,
        color = Color.Transparent,
        border = BorderStroke(
            1.dp,
            Brush.verticalGradient(
                listOf(color.copy(alpha = 0.65f), color.copy(alpha = 0.25f))
            )
        )
    ) {
        Row(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        listOf(color.copy(alpha = 0.24f), color.copy(alpha = 0.10f))
                    )
                )
                .padding(horizontal = 10.dp, vertical = 4.dp),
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
                style = MaterialTheme.typography.labelSmall,
                color = color,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

private fun Color.Companion.LerpSafe(start: Color, stop: Color, fraction: Float): Color {
    val t = fraction.coerceIn(0f, 1f)
    return Color(
        red = start.red + (stop.red - start.red) * t,
        green = start.green + (stop.green - start.green) * t,
        blue = start.blue + (stop.blue - start.blue) * t,
        alpha = start.alpha + (stop.alpha - start.alpha) * t
    )
}
