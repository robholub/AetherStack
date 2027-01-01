package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.example.data.db.StackRecordDao
import com.example.data.db.StackRecordEntity
import com.example.data.db.toSummary
import com.example.data.model.LuckyImagingResult
import com.example.data.model.ProcessingConfig
import com.example.data.model.StackRecordSummary
import com.example.data.model.TelemetrySerializer
import com.example.engine.PngExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

class StackRepository(
    private val context: Context,
    private val dao: StackRecordDao
) {
    private val stacksDir: File by lazy {
        File(context.filesDir, "stacks").apply { mkdirs() }
    }

    val allRecords: Flow<List<StackRecordSummary>> = dao.observeAll()
        .map { list -> list.map { it.toSummary() } }

    suspend fun saveResult(
        result: LuckyImagingResult,
        config: ProcessingConfig
    ): StackRecordSummary = withContext(Dispatchers.IO) {
        val stamp = System.currentTimeMillis()
        val base = result.telemetry.sourceName
            .substringBeforeLast('.')
            .replace(Regex("[^a-zA-Z0-9_-]"), "_")
            .ifBlank { "planet" }

        val pngFile = File(stacksDir, "${base}_${stamp}.png")
        val rawFile = File(stacksDir, "${base}_${stamp}_raw.png")

        val pngSize = PngExporter.saveToFile(result.processedBitmap, pngFile, config.uncompressedPng)
        PngExporter.saveToFile(result.rawStackBitmap, rawFile, uncompressed = false)

        val entity = StackRecordEntity(
            title = result.telemetry.sourceName,
            sourceFormat = result.telemetry.formatLabel,
            createdAtMs = stamp,
            pngPath = pngFile.absolutePath,
            rawPath = rawFile.absolutePath,
            width = result.processedBitmap.width,
            height = result.processedBitmap.height,
            fileSizeBytes = pngSize,
            scannedFrames = result.telemetry.scannedFrames,
            keptFrames = result.telemetry.keptFrames,
            keepPercent = result.telemetry.keepPercent,
            peakSharpness = result.telemetry.peakSharpness,
            sharpnessThreshold = result.telemetry.sharpnessThreshold,
            meanDriftPx = result.telemetry.meanDriftPx,
            maxDriftPx = result.telemetry.maxDriftPx,
            processingTimeMs = result.telemetry.processingTimeMs,
            autoContrast = config.autoContrast,
            stackMode = config.stackMode.label,
            telemetryPayload = TelemetrySerializer.encodeFrames(result.telemetry.frames)
        )
        val id = dao.insert(entity)
        entity.copy(id = id).toSummary()
    }

    suspend fun updateProcessedImage(
        recordId: Long,
        processedBitmap: Bitmap,
        uncompressedPng: Boolean,
        autoContrast: Boolean
    ): Long = withContext(Dispatchers.IO) {
        val existing = dao.getById(recordId) ?: return@withContext 0L
        val pngFile = File(existing.pngPath)
        val newSize = PngExporter.saveToFile(processedBitmap, pngFile, uncompressedPng)
        dao.insert(existing.copy(fileSizeBytes = newSize, autoContrast = autoContrast))
        newSize
    }

    suspend fun loadBitmap(path: String): Bitmap? = withContext(Dispatchers.IO) {
        val f = File(path)
        if (!f.exists()) return@withContext null
        BitmapFactory.decodeFile(f.absolutePath)
    }

    suspend fun deleteRecord(record: StackRecordSummary) = withContext(Dispatchers.IO) {
        File(record.pngPath).delete()
        File(record.rawPath).delete()
        dao.deleteById(record.id)
    }
}
