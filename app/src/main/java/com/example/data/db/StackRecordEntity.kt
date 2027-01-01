package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.StackRecordSummary

@Entity(tableName = "stack_records")
data class StackRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val sourceFormat: String,
    val createdAtMs: Long,
    val pngPath: String,
    val rawPath: String,
    val width: Int,
    val height: Int,
    val fileSizeBytes: Long,
    val scannedFrames: Int,
    val keptFrames: Int,
    val keepPercent: Int,
    val peakSharpness: Float,
    val sharpnessThreshold: Float,
    val meanDriftPx: Float,
    val maxDriftPx: Float,
    val processingTimeMs: Long,
    val autoContrast: Boolean,
    val stackMode: String,
    val telemetryPayload: String
)

fun StackRecordEntity.toSummary(): StackRecordSummary = StackRecordSummary(
    id = id,
    title = title,
    sourceFormat = sourceFormat,
    createdAtMs = createdAtMs,
    pngPath = pngPath,
    rawPath = rawPath,
    width = width,
    height = height,
    fileSizeBytes = fileSizeBytes,
    scannedFrames = scannedFrames,
    keptFrames = keptFrames,
    keepPercent = keepPercent,
    peakSharpness = peakSharpness,
    sharpnessThreshold = sharpnessThreshold,
    meanDriftPx = meanDriftPx,
    maxDriftPx = maxDriftPx,
    processingTimeMs = processingTimeMs,
    autoContrast = autoContrast,
    stackMode = stackMode,
    telemetryPayload = telemetryPayload
)
