package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.example.data.model.ProcessingStage
import com.example.ui.theme.LockedEmerald
import com.example.ui.theme.ReticleCyan
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.SurfaceBorder
import kotlin.math.roundToInt

private val PipelineStages = listOf(
    ProcessingStage.SCANNING to "Track",
    ProcessingStage.RANKING to "Top %",
    ProcessingStage.STACKING to "Stack",
    ProcessingStage.ENHANCING to "Level"
)

@Composable
fun PipelineProgressCard(
    stage: ProcessingStage,
    progress: Float,
    statusText: String,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = 280f),
        label = "pipeline_progress"
    )

    val stageOrder = when (stage) {
        ProcessingStage.IDLE -> -1
        ProcessingStage.LOADING -> 0
        ProcessingStage.SCANNING -> 0
        ProcessingStage.RANKING -> 1
        ProcessingStage.STACKING -> 2
        ProcessingStage.ENHANCING -> 3
        ProcessingStage.COMPLETED -> 4
        ProcessingStage.FAILED, ProcessingStage.CANCELLED -> -1
    }

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        highlightGlow = if (stage == ProcessingStage.COMPLETED) LockedEmerald else ReticleCyan,
        contentPadding = 14.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = statusText,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "${(animatedProgress * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = if (stage == ProcessingStage.COMPLETED) LockedEmerald else ReticleCyan
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(SurfaceBorder.copy(alpha = 0.55f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedProgress.coerceAtLeast(0.02f))
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            if (stage == ProcessingStage.COMPLETED) {
                                listOf(ReticleCyan, LockedEmerald)
                            } else {
                                listOf(ReticleCyan, SolarAmber)
                            }
                        )
                    )
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            PipelineStages.forEachIndexed { idx, (_, shortLabel) ->
                val done = stageOrder > idx
                val active = stageOrder == idx
                val color = when {
                    done -> LockedEmerald
                    active -> ReticleCyan
                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) ReticleCyan.copy(alpha = 0.12f) else color.copy(alpha = 0f))
                ) {
                    if (done) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = LockedEmerald,
                            modifier = Modifier.size(14.dp)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(color)
                        )
                    }
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = color
                    )
                }
            }
        }
    }
}
