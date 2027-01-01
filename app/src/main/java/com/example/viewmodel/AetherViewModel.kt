package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.db.AetherDatabase
import com.example.data.model.BatchItemStatus
import com.example.data.model.BatchQueueItem
import com.example.data.model.HistogramData
import com.example.data.model.LivePreviewSnapshot
import com.example.data.model.PreviewMode
import com.example.data.model.ProcessingConfig
import com.example.data.model.ProcessingStage
import com.example.data.model.StackMode
import com.example.data.model.StackRecordSummary
import com.example.data.model.StackTelemetry
import com.example.data.model.TelemetrySerializer
import com.example.data.prefs.SettingsDataStore
import com.example.data.repository.StackRepository
import com.example.engine.ImageProcessor
import com.example.engine.LuckyImagingEngine
import com.example.engine.PngExporter
import com.example.engine.SyntheticDemoGenerator
import com.example.service.ProcessingCoordinator
import com.example.service.StackProcessingService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class StudioUiState(
    val config: ProcessingConfig = ProcessingConfig(),
    val selectedUri: Uri? = null,
    val selectedName: String? = null,
    val selectedFormat: String? = null,
    val stage: ProcessingStage = ProcessingStage.IDLE,
    val progress: Float = 0f,
    val statusText: String = "Ready for planetary video",
    val previewMode: PreviewMode = PreviewMode.RAW_TRACKING,
    val livePreview: LivePreviewSnapshot? = null,
    val rawReferenceBitmap: Bitmap? = null,
    val rawStackBitmap: Bitmap? = null,
    val processedBitmap: Bitmap? = null,
    val telemetry: StackTelemetry? = null,
    val activeRecordId: Long? = null,
    val lastSavedFileSizeBytes: Long? = null,
    val isExporting: Boolean = false,
    val errorMessage: String? = null
) {
    val isProcessing: Boolean
        get() = stage == ProcessingStage.LOADING ||
            stage == ProcessingStage.SCANNING ||
            stage == ProcessingStage.RANKING ||
            stage == ProcessingStage.STACKING ||
            stage == ProcessingStage.ENHANCING
}

data class BatchUiState(
    val items: List<BatchQueueItem> = emptyList(),
    val isRunning: Boolean = false,
    val activeItemId: String? = null,
    val autoExportToGallery: Boolean = false
)

class AetherViewModel(application: Application) : AndroidViewModel(application) {

    private val engine = LuckyImagingEngine(application)
    private val settingsDataStore = SettingsDataStore(application)
    private val repository = StackRepository(
        application,
        AetherDatabase.getInstance(application).stackRecordDao()
    )

    val studioState: StateFlow<StudioUiState> = ProcessingCoordinator.studioState
    val batchState: StateFlow<BatchUiState> = ProcessingCoordinator.batchState
    val messages: SharedFlow<String> = ProcessingCoordinator.messages

    val archiveRecords: StateFlow<List<StackRecordSummary>> = repository.allRecords
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private var reprocessJob: Job? = null

    init {
        viewModelScope.launch {
            settingsDataStore.configFlow.collect { savedConfig ->
                if (!ProcessingCoordinator.studioState.value.isProcessing) {
                    ProcessingCoordinator.updateStudio { it.copy(config = savedConfig) }
                }
            }
        }
    }

    fun selectVideo(uri: Uri) {
        ProcessingCoordinator.activeDemoTarget = null
        runCatching {
            getApplication<Application>().contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val name = engine.queryDisplayName(uri)
        val format = engine.detectFormatLabel(name, uri)
        ProcessingCoordinator.updateStudio {
            it.copy(
                selectedUri = uri,
                selectedName = name,
                selectedFormat = format,
                errorMessage = null,
                statusText = "Loaded $name ($format)"
            )
        }
        startStudioProcessing()
    }

    fun runDemo(target: SyntheticDemoGenerator.DemoTarget = SyntheticDemoGenerator.DemoTarget.JUPITER) {
        ProcessingCoordinator.activeDemoTarget = target
        ProcessingCoordinator.updateStudio {
            it.copy(
                selectedUri = null,
                selectedName = target.fileName,
                selectedFormat = "MP4 DEMO",
                errorMessage = null
            )
        }
        startStudioProcessing()
    }

    fun startStudioProcessing() {
        val state = studioState.value
        val uri = state.selectedUri
        val demo = ProcessingCoordinator.activeDemoTarget
        if (uri == null && demo == null) {
            ProcessingCoordinator.emitMessage("Select an MP4 or MTS video first.")
            return
        }

        StackProcessingService.startStudio(
            context = getApplication(),
            request = ProcessingCoordinator.StudioRequest(
                uri = uri,
                demoTarget = demo,
                config = state.config
            )
        )
    }

    fun cancelStudioProcessing() {
        StackProcessingService.cancelStudio(getApplication())
    }

    fun setPreviewMode(mode: PreviewMode) {
        ProcessingCoordinator.updateStudio { it.copy(previewMode = mode) }
    }

    fun updateConfig(transform: (ProcessingConfig) -> ProcessingConfig, reEnhanceNow: Boolean = false) {
        val next = transform(studioState.value.config)
        ProcessingCoordinator.updateStudio { it.copy(config = next) }
        viewModelScope.launch {
            settingsDataStore.saveConfig(next)
        }
        if (reEnhanceNow && studioState.value.rawStackBitmap != null && !studioState.value.isProcessing) {
            reEnhanceCurrentStack(next)
        }
    }

    fun resetEnhancements() {
        updateConfig(
            transform = {
                it.copy(
                    autoContrast = true,
                    rgbAutoBalance = true,
                    gamma = 1.08f,
                    sharpenAmount = 0.55f,
                    saturation = 1.12f,
                    clipLowPercent = 0.6f,
                    clipHighPercent = 99.6f
                )
            },
            reEnhanceNow = true
        )
    }

    fun cycleStackMode(mode: StackMode) {
        updateConfig({ it.copy(stackMode = mode) }, reEnhanceNow = false)
    }

    private fun reEnhanceCurrentStack(config: ProcessingConfig) {
        val rawStack = studioState.value.rawStackBitmap ?: return
        reprocessJob?.cancel()
        reprocessJob = viewModelScope.launch {
            val appliedUpscale = studioState.value.telemetry?.appliedUpscale ?: com.example.data.model.UpscaleMode.NONE
            val out = withContext(Dispatchers.Default) {
                val inputForEnhance = if (config.upscaleMode != appliedUpscale &&
                    config.upscaleMode.scaleFactor > appliedUpscale.scaleFactor
                ) {
                    val ratio = config.upscaleMode.scaleFactor / appliedUpscale.scaleFactor.coerceAtLeast(1f)
                    com.example.engine.DrizzleResampler.resampleLanczos3(rawStack, ratio, maxSidePx = 768)
                } else {
                    rawStack
                }
                val processed = engine.reprocessStack(inputForEnhance, config)
                if (inputForEnhance !== rawStack) inputForEnhance.recycle()
                processed
            }
            val estimatedSize = PngExporter.estimateUncompressedPngBytes(out.bitmap.width, out.bitmap.height)

            ProcessingCoordinator.updateStudio { curr ->
                val updatedTelemetry = curr.telemetry?.copy(
                    cropWidth = out.bitmap.width,
                    cropHeight = out.bitmap.height,
                    histogram = out.histogram,
                    estimatedPngBytes = estimatedSize
                )
                curr.copy(
                    processedBitmap = out.bitmap,
                    telemetry = updatedTelemetry,
                    lastSavedFileSizeBytes = estimatedSize
                )
            }

            // Debounce writing full uncompressed PNG to disk until slider settles
            kotlinx.coroutines.delay(220L)
            val recordId = studioState.value.activeRecordId
            if (recordId != null) {
                val diskSize = repository.updateProcessedImage(
                    recordId = recordId,
                    processedBitmap = out.bitmap,
                    uncompressedPng = config.uncompressedPng,
                    autoContrast = config.autoContrast
                )
                ProcessingCoordinator.updateStudio { curr ->
                    curr.copy(
                        lastSavedFileSizeBytes = diskSize,
                        telemetry = curr.telemetry?.copy(estimatedPngBytes = diskSize)
                    )
                }
            }
        }
    }

    fun exportCurrentToGallery() {
        val bmp = studioState.value.processedBitmap ?: run {
            ProcessingCoordinator.emitMessage("No stacked image ready to export.")
            return
        }
        val name = studioState.value.telemetry?.sourceName?.substringBeforeLast('.') ?: "aether_planet"
        val uncompressed = studioState.value.config.uncompressedPng
        ProcessingCoordinator.updateStudio { it.copy(isExporting = true) }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    PngExporter.exportToGallery(getApplication(), bmp, name, uncompressed)
                }
                ProcessingCoordinator.emitMessage(
                    if (uncompressed) "Exported uncompressed PNG to Pictures/AetherStack."
                    else "Exported lossless PNG to Pictures/AetherStack."
                )
            } catch (t: Throwable) {
                ProcessingCoordinator.emitMessage("Export failed: ${t.message ?: "unknown error"}")
            } finally {
                ProcessingCoordinator.updateStudio { it.copy(isExporting = false) }
            }
        }
    }

    fun exportCurrentToUri(targetUri: Uri) {
        val bmp = studioState.value.processedBitmap ?: return
        val uncompressed = studioState.value.config.uncompressedPng
        ProcessingCoordinator.updateStudio { it.copy(isExporting = true) }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    PngExporter.exportToUri(getApplication(), bmp, targetUri, uncompressed)
                }
                ProcessingCoordinator.emitMessage("Saved uncompressed PNG to chosen folder.")
            } catch (t: Throwable) {
                ProcessingCoordinator.emitMessage("Save failed: ${t.message ?: "unknown error"}")
            } finally {
                ProcessingCoordinator.updateStudio { it.copy(isExporting = false) }
            }
        }
    }

    fun buildShareIntent(bitmap: Bitmap? = studioState.value.processedBitmap, baseName: String = "aether_stack"): Intent? {
        if (bitmap == null) return null
        return runCatching {
            val context = getApplication<Application>()
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safe = baseName.substringBeforeLast('.')
                .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                .ifBlank { "aether_stack" }
            val file = File(exportDir, "${safe}_stacked.png")
            PngExporter.saveToFile(bitmap, file, studioState.value.config.uncompressedPng)
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }.getOrNull()
    }

    fun loadRecordIntoStudio(record: StackRecordSummary) {
        viewModelScope.launch {
            val processed = repository.loadBitmap(record.pngPath)
            val raw = repository.loadBitmap(record.rawPath) ?: processed
            if (processed == null || raw == null) {
                ProcessingCoordinator.emitMessage("Archived PNG file is missing.")
                return@launch
            }
            val frames = TelemetrySerializer.decodeFrames(record.telemetryPayload)
            val hist: HistogramData = withContext(Dispatchers.Default) {
                ImageProcessor.process(raw, studioState.value.config).histogram
            }
            val medianSharp = if (frames.isNotEmpty()) {
                frames.map { it.sharpnessScore }.sorted()[frames.size / 2]
            } else record.sharpnessThreshold

            ProcessingCoordinator.updateStudio {
                it.copy(
                    selectedName = record.title,
                    selectedFormat = record.sourceFormat,
                    stage = ProcessingStage.COMPLETED,
                    progress = 1f,
                    statusText = "Loaded archived stack • ${record.keptFrames}/${record.scannedFrames} frames",
                    previewMode = PreviewMode.STACKED,
                    rawReferenceBitmap = raw,
                    rawStackBitmap = raw,
                    processedBitmap = processed,
                    activeRecordId = record.id,
                    lastSavedFileSizeBytes = record.fileSizeBytes,
                    telemetry = StackTelemetry(
                        sourceName = record.title,
                        formatLabel = record.sourceFormat,
                        sourceWidth = record.width,
                        sourceHeight = record.height,
                        cropWidth = record.width,
                        cropHeight = record.height,
                        durationMs = frames.lastOrNull()?.timestampMs ?: 0L,
                        scannedFrames = record.scannedFrames,
                        keptFrames = record.keptFrames,
                        keepPercent = record.keepPercent,
                        sharpnessThreshold = record.sharpnessThreshold,
                        peakSharpness = record.peakSharpness,
                        medianSharpness = medianSharp,
                        meanDriftPx = record.meanDriftPx,
                        maxDriftPx = record.maxDriftPx,
                        processingTimeMs = record.processingTimeMs,
                        estimatedPngBytes = record.fileSizeBytes,
                        frames = frames,
                        histogram = hist
                    ),
                    errorMessage = null
                )
            }
        }
    }

    fun deleteArchiveRecord(record: StackRecordSummary) {
        viewModelScope.launch {
            repository.deleteRecord(record)
            if (studioState.value.activeRecordId == record.id) {
                ProcessingCoordinator.updateStudio { it.copy(activeRecordId = null) }
            }
            ProcessingCoordinator.emitMessage("Removed ${record.title} from Archive.")
        }
    }

    fun exportArchiveRecordToGallery(record: StackRecordSummary) {
        viewModelScope.launch {
            val bmp = repository.loadBitmap(record.pngPath)
            if (bmp == null) {
                ProcessingCoordinator.emitMessage("File unavailable for export.")
                return@launch
            }
            runCatching {
                withContext(Dispatchers.IO) {
                    PngExporter.exportToGallery(
                        getApplication(),
                        bmp,
                        record.title.substringBeforeLast('.'),
                        studioState.value.config.uncompressedPng
                    )
                }
            }.onSuccess {
                ProcessingCoordinator.emitMessage("Exported ${record.title} as PNG.")
            }.onFailure {
                ProcessingCoordinator.emitMessage("Export failed: ${it.message}")
            }
        }
    }

    // Batch Queue Operations
    fun addBatchUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val newItems = uris.map { uri ->
            runCatching {
                getApplication<Application>().contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val name = engine.queryDisplayName(uri)
            val fmt = engine.detectFormatLabel(name, uri)
            BatchQueueItem(
                id = UUID.randomUUID().toString(),
                uri = uri,
                displayName = name,
                formatLabel = fmt
            )
        }
        ProcessingCoordinator.updateBatch { it.copy(items = it.items + newItems) }
        ProcessingCoordinator.emitMessage("Added ${newItems.size} video(s) to batch queue.")
    }

    fun addDemoPairToBatch() {
        val demoItems = listOf(
            BatchQueueItem(
                id = UUID.randomUUID().toString(),
                uri = null,
                displayName = SyntheticDemoGenerator.DemoTarget.JUPITER.fileName,
                formatLabel = "MP4 DEMO",
                isDemo = true
            ),
            BatchQueueItem(
                id = UUID.randomUUID().toString(),
                uri = null,
                displayName = SyntheticDemoGenerator.DemoTarget.SATURN.fileName,
                formatLabel = "MP4 DEMO",
                isDemo = true
            )
        )
        ProcessingCoordinator.updateBatch { it.copy(items = it.items + demoItems) }
        ProcessingCoordinator.emitMessage("Added 2 planetary demo captures to queue.")
    }

    fun removeBatchItem(id: String) {
        if (batchState.value.activeItemId == id) {
            ProcessingCoordinator.emitMessage("Cancel the active batch before removing this item.")
            return
        }
        ProcessingCoordinator.updateBatch { it.copy(items = it.items.filterNot { item -> item.id == id }) }
    }

    fun clearCompletedBatchItems() {
        ProcessingCoordinator.updateBatch {
            it.copy(
                items = it.items.filter { item ->
                    item.status == BatchItemStatus.QUEUED || item.status == BatchItemStatus.PROCESSING
                }
            )
        }
    }

    fun setBatchAutoExport(enabled: Boolean) {
        ProcessingCoordinator.updateBatch { it.copy(autoExportToGallery = enabled) }
    }

    fun runBatchQueue() {
        if (batchState.value.isRunning) return
        val queued = batchState.value.items.filter {
            it.status == BatchItemStatus.QUEUED || it.status == BatchItemStatus.FAILED
        }
        if (queued.isEmpty()) {
            ProcessingCoordinator.emitMessage("No queued videos waiting to run.")
            return
        }
        StackProcessingService.startBatch(getApplication())
    }

    fun cancelBatchQueue() {
        StackProcessingService.cancelBatch(getApplication())
    }

    fun clearError() {
        ProcessingCoordinator.updateStudio { it.copy(errorMessage = null) }
    }
}
