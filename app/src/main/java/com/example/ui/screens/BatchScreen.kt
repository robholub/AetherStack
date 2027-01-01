package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.BatchItemStatus
import com.example.data.model.BatchQueueItem
import com.example.ui.components.GlassCard
import com.example.ui.components.RaisedActionButton
import com.example.ui.components.RaisedSecondaryButton
import com.example.ui.components.StatusBadge
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.IrisViolet
import com.example.ui.theme.LockedEmerald
import com.example.ui.theme.MonoFont
import com.example.ui.theme.ReticleCyan
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.VoidBlack
import com.example.viewmodel.BatchUiState
import kotlin.math.roundToInt

@Composable
fun BatchScreen(
    state: BatchUiState,
    keepTopPercent: Int,
    onAddVideos: () -> Unit,
    onAddDemoPair: () -> Unit,
    onRunQueue: () -> Unit,
    onCancelQueue: () -> Unit,
    onRemoveItem: (String) -> Unit,
    onClearDone: () -> Unit,
    onToggleAutoExport: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val queuedCount = state.items.count { it.status == BatchItemStatus.QUEUED || it.status == BatchItemStatus.FAILED }
    val doneCount = state.items.count { it.status == BatchItemStatus.DONE }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Batch Queue",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Sequential Top-$keepTopPercent% stacking for MP4 & MTS",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (state.items.isNotEmpty()) {
                        StatusBadge(
                            text = "$doneCount/${state.items.size}",
                            color = if (doneCount == state.items.size) LockedEmerald else ReticleCyan
                        )
                    }
                }
            }

            // Batch Actions Bar
            item {
                GlassCard(contentPadding = 14.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RaisedActionButton(
                            text = stringResource(R.string.action_add_batch),
                            icon = Icons.Rounded.Add,
                            accentColor = ReticleCyan,
                            contentColor = VoidBlack,
                            height = 48.dp,
                            onClick = onAddVideos,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("batch_add_videos_button")
                        )

                        if (state.isRunning) {
                            RaisedActionButton(
                                text = stringResource(R.string.action_cancel),
                                icon = Icons.Rounded.Stop,
                                accentColor = ErrorCoral,
                                contentColor = VoidBlack,
                                height = 48.dp,
                                onClick = onCancelQueue,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("batch_cancel_button")
                            )
                        } else {
                            RaisedActionButton(
                                text = stringResource(R.string.action_process_all),
                                icon = Icons.Rounded.PlayArrow,
                                accentColor = LockedEmerald,
                                contentColor = VoidBlack,
                                enabled = queuedCount > 0,
                                height = 48.dp,
                                onClick = onRunQueue,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("batch_run_button")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto-export PNGs to Gallery",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Saves uncompressed output to Pictures/AetherStack",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.autoExportToGallery,
                            onCheckedChange = onToggleAutoExport,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = VoidBlack,
                                checkedTrackColor = LockedEmerald
                            ),
                            modifier = Modifier.testTag("batch_auto_export_switch")
                        )
                    }

                    if (doneCount > 0 && !state.isRunning) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = onClearDone,
                                modifier = Modifier.testTag("batch_clear_done_button")
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.action_clear_done), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            if (state.items.isEmpty()) {
                item {
                    val previewPainter = if (LocalInspectionMode.current) {
                        painterResource(R.drawable.img_batch_empty)
                    } else null

                    GlassCard(highlightGlow = IrisViolet, contentPadding = 20.dp) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            AsyncImage(
                                model = R.drawable.img_batch_empty,
                                contentDescription = stringResource(R.string.content_desc_batch_empty),
                                placeholder = previewPainter,
                                error = previewPainter,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth(0.75f)
                                    .aspectRatio(4f / 3f)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = stringResource(R.string.batch_empty_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.batch_empty_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            RaisedSecondaryButton(
                                text = "Queue Demo Captures",
                                icon = Icons.Rounded.PlaylistAdd,
                                accentColor = SolarAmber,
                                onClick = onAddDemoPair,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("batch_add_demo_pair_button")
                            )
                        }
                    }
                }
            } else {
                items(state.items, key = { it.id }) { item ->
                    BatchQueueItemCard(
                        item = item,
                        onRemove = { onRemoveItem(item.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun BatchQueueItemCard(
    item: BatchQueueItem,
    onRemove: () -> Unit
) {
    val accent = when (item.status) {
        BatchItemStatus.QUEUED -> IrisViolet
        BatchItemStatus.PROCESSING -> ReticleCyan
        BatchItemStatus.DONE -> LockedEmerald
        BatchItemStatus.FAILED -> ErrorCoral
        BatchItemStatus.CANCELLED -> SolarAmber
    }
    val statusIcon = when (item.status) {
        BatchItemStatus.QUEUED -> Icons.Rounded.Schedule
        BatchItemStatus.PROCESSING -> Icons.Rounded.VideoLibrary
        BatchItemStatus.DONE -> Icons.Rounded.CheckCircle
        BatchItemStatus.FAILED -> Icons.Rounded.ErrorOutline
        BatchItemStatus.CANCELLED -> Icons.Rounded.Close
    }

    GlassCard(
        highlightGlow = if (item.status == BatchItemStatus.PROCESSING) ReticleCyan else null,
        borderColor = if (item.status == BatchItemStatus.PROCESSING) ReticleCyan.copy(alpha = 0.6f) else SurfaceBorder,
        contentPadding = 14.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = statusIcon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = item.formatLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                        color = ReticleCyan
                    )
                    Text(
                        text = item.resultSummary ?: item.errorMessage ?: item.stageLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (item.status == BatchItemStatus.FAILED) ErrorCoral else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            if (item.status != BatchItemStatus.PROCESSING) {
                IconButton(onClick = onRemove) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.content_desc_delete),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            } else {
                Text(
                    text = "${(item.progress * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont),
                    color = ReticleCyan
                )
            }
        }

        if (item.status == BatchItemStatus.PROCESSING) {
            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { item.progress.coerceIn(0f, 1f) },
                color = ReticleCyan,
                trackColor = SurfaceBorder,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
            )
        }
    }
}
