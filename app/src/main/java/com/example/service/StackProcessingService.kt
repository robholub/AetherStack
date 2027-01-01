package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.db.AetherDatabase
import com.example.data.model.BatchItemStatus
import com.example.data.model.BatchQueueItem
import com.example.data.model.PreviewMode
import com.example.data.model.ProcessingStage
import com.example.data.repository.StackRepository
import com.example.engine.LuckyImagingEngine
import com.example.engine.PngExporter
import com.example.engine.SyntheticDemoGenerator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Foreground Service keeping planetary frame scanning, tracking, stacking, and PNG export
 * alive reliably even when the user switches to other apps or turns off the screen.
 */
class StackProcessingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var engine: LuckyImagingEngine
    private lateinit var repository: StackRepository
    private lateinit var notificationManager: NotificationManager
    private var wakeLock: PowerManager.WakeLock? = null

    private var studioJob: Job? = null
    private var batchJob: Job? = null
    private var lastNotifyMs: Long = 0L

    override fun onCreate() {
        super.onCreate()
        engine = LuckyImagingEngine(applicationContext)
        repository = StackRepository(
            applicationContext,
            AetherDatabase.getInstance(applicationContext).stackRecordDao()
        )
        notificationManager = getSystemService(NotificationManager::class.java)
        ensureChannels()
        val powerManager = getSystemService(PowerManager::class.java)
        wakeLock = powerManager?.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "AetherStack::StackProcessingWakeLock"
        )?.apply {
            setReferenceCounted(false)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_STUDIO -> {
                promoteToForeground("AetherStack", "Preparing planetary lucky imaging…", 0f, indeterminate = true)
                startStudioWork()
            }
            ACTION_CANCEL_STUDIO -> {
                studioJob?.cancel()
                checkStopIfIdle()
            }
            ACTION_START_BATCH -> {
                promoteToForeground("AetherStack Batch", "Starting batch stacking queue…", 0f, indeterminate = true)
                startBatchWork()
            }
            ACTION_CANCEL_BATCH -> {
                batchJob?.cancel()
                checkStopIfIdle()
            }
            else -> {
                checkStopIfIdle()
            }
        }
        return START_NOT_STICKY
    }

    private fun startStudioWork() {
        val request = ProcessingCoordinator.pendingStudioRequest ?: run {
            checkStopIfIdle()
            return
        }
        ProcessingCoordinator.pendingStudioRequest = null

        studioJob?.cancel()
        acquireWakeLock()

        ProcessingCoordinator.updateStudio {
            it.copy(
                stage = ProcessingStage.LOADING,
                progress = 0.02f,
                statusText = "Initializing lucky imaging pipeline…",
                previewMode = PreviewMode.RAW_TRACKING,
                livePreview = null,
                errorMessage = null
            )
        }

        studioJob = serviceScope.launch {
            try {
                val result = if (request.uri != null) {
                    engine.processVideoUri(request.uri, request.config) { update ->
                        ProcessingCoordinator.updateStudio { curr ->
                            curr.copy(
                                stage = update.stage,
                                progress = update.progress,
                                statusText = update.statusText,
                                livePreview = update.livePreview ?: curr.livePreview
                            )
                        }
                        maybeUpdateProgressNotification(
                            title = ProcessingCoordinator.studioState.value.selectedName ?: "Stacking Planet",
                            text = update.statusText,
                            progress = update.progress,
                            cancelAction = ACTION_CANCEL_STUDIO
                        )
                    }
                } else {
                    engine.processDemo(
                        request.demoTarget ?: SyntheticDemoGenerator.DemoTarget.JUPITER,
                        request.config
                    ) { update ->
                        ProcessingCoordinator.updateStudio { curr ->
                            curr.copy(
                                stage = update.stage,
                                progress = update.progress,
                                statusText = update.statusText,
                                livePreview = update.livePreview ?: curr.livePreview
                            )
                        }
                        maybeUpdateProgressNotification(
                            title = ProcessingCoordinator.studioState.value.selectedName ?: "Stacking Demo",
                            text = update.statusText,
                            progress = update.progress,
                            cancelAction = ACTION_CANCEL_STUDIO
                        )
                    }
                }

                val saved = repository.saveResult(result, request.config)
                ProcessingCoordinator.updateStudio {
                    it.copy(
                        stage = ProcessingStage.COMPLETED,
                        progress = 1f,
                        statusText = "Stacked ${result.telemetry.keptFrames}/${result.telemetry.scannedFrames} sharpest frames",
                        previewMode = PreviewMode.STACKED,
                        rawReferenceBitmap = result.rawReferenceBitmap,
                        rawStackBitmap = result.rawStackBitmap,
                        processedBitmap = result.processedBitmap,
                        telemetry = result.telemetry,
                        activeRecordId = saved.id,
                        lastSavedFileSizeBytes = saved.fileSizeBytes,
                        livePreview = null,
                        errorMessage = null
                    )
                }
                ProcessingCoordinator.emitMessage("Saved ${result.telemetry.keptFrames}-frame stack to Archive.")
                postCompletionNotification(
                    title = "Stack Complete",
                    text = "${result.telemetry.sourceName}: ${result.telemetry.keptFrames}/${result.telemetry.scannedFrames} sharpest frames saved as PNG."
                )
            } catch (_: CancellationException) {
                ProcessingCoordinator.updateStudio {
                    it.copy(
                        stage = ProcessingStage.CANCELLED,
                        statusText = "Processing cancelled",
                        livePreview = null
                    )
                }
            } catch (t: Throwable) {
                val msg = t.message?.take(140) ?: "Failed to decode video frames."
                ProcessingCoordinator.updateStudio {
                    it.copy(
                        stage = ProcessingStage.FAILED,
                        statusText = "Processing failed",
                        errorMessage = msg,
                        livePreview = null
                    )
                }
                ProcessingCoordinator.emitMessage(msg)
                postCompletionNotification("Stacking Error", msg)
            } finally {
                studioJob = null
                checkStopIfIdle()
            }
        }
    }

    private fun startBatchWork() {
        if (batchJob?.isActive == true) return
        val queued = ProcessingCoordinator.batchState.value.items.filter {
            it.status == BatchItemStatus.QUEUED || it.status == BatchItemStatus.FAILED
        }
        if (queued.isEmpty()) {
            ProcessingCoordinator.emitMessage("No queued videos waiting to run.")
            checkStopIfIdle()
            return
        }

        val configSnapshot = ProcessingCoordinator.studioState.value.config
        val autoExport = ProcessingCoordinator.batchState.value.autoExportToGallery
        acquireWakeLock()

        batchJob = serviceScope.launch {
            ProcessingCoordinator.updateBatch { it.copy(isRunning = true) }
            var completedCount = 0
            try {
                queued.forEachIndexed { idx, item ->
                    updateBatchItem(item.id) {
                        it.copy(
                            status = BatchItemStatus.PROCESSING,
                            progress = 0.03f,
                            stageLabel = "Opening…",
                            errorMessage = null
                        )
                    }
                    ProcessingCoordinator.updateBatch { it.copy(activeItemId = item.id) }

                    try {
                        val result = if (item.isDemo) {
                            val target = if (item.displayName.contains("saturn", ignoreCase = true)) {
                                SyntheticDemoGenerator.DemoTarget.SATURN
                            } else {
                                SyntheticDemoGenerator.DemoTarget.JUPITER
                            }
                            engine.processDemo(target, configSnapshot) { upd ->
                                updateBatchItem(item.id) {
                                    it.copy(progress = upd.progress, stageLabel = upd.stage.label)
                                }
                                val overall = (idx + upd.progress) / queued.size.coerceAtLeast(1)
                                maybeUpdateProgressNotification(
                                    title = "Batch ${idx + 1}/${queued.size}: ${item.displayName}",
                                    text = upd.statusText,
                                    progress = overall,
                                    cancelAction = ACTION_CANCEL_BATCH
                                )
                            }
                        } else {
                            engine.processVideoUri(item.uri!!, configSnapshot) { upd ->
                                updateBatchItem(item.id) {
                                    it.copy(progress = upd.progress, stageLabel = upd.stage.label)
                                }
                                val overall = (idx + upd.progress) / queued.size.coerceAtLeast(1)
                                maybeUpdateProgressNotification(
                                    title = "Batch ${idx + 1}/${queued.size}: ${item.displayName}",
                                    text = upd.statusText,
                                    progress = overall,
                                    cancelAction = ACTION_CANCEL_BATCH
                                )
                            }
                        }

                        val saved = repository.saveResult(result, configSnapshot)
                        if (autoExport) {
                            withContext(Dispatchers.IO) {
                                PngExporter.exportToGallery(
                                    applicationContext,
                                    result.processedBitmap,
                                    item.displayName.substringBeforeLast('.'),
                                    configSnapshot.uncompressedPng
                                )
                            }
                        }

                        completedCount++
                        updateBatchItem(item.id) {
                            it.copy(
                                status = BatchItemStatus.DONE,
                                progress = 1f,
                                stageLabel = "Complete",
                                savedRecordId = saved.id,
                                resultSummary = "${result.telemetry.keptFrames}/${result.telemetry.scannedFrames} kept • Q${"%.0f".format(result.telemetry.peakSharpness)}"
                            )
                        }
                    } catch (_: CancellationException) {
                        updateBatchItem(item.id) {
                            it.copy(status = BatchItemStatus.CANCELLED, stageLabel = "Cancelled")
                        }
                        throw CancellationException()
                    } catch (t: Throwable) {
                        updateBatchItem(item.id) {
                            it.copy(
                                status = BatchItemStatus.FAILED,
                                stageLabel = "Failed",
                                errorMessage = t.message?.take(120) ?: "Decode error"
                            )
                        }
                    }
                }
                ProcessingCoordinator.emitMessage("Batch queue finished ($completedCount/${queued.size} complete).")
                postCompletionNotification(
                    title = "Batch Queue Finished",
                    text = "Completed $completedCount of ${queued.size} planetary recordings."
                )
            } finally {
                ProcessingCoordinator.updateBatch { it.copy(isRunning = false, activeItemId = null) }
                batchJob = null
                checkStopIfIdle()
            }
        }
    }

    private fun updateBatchItem(id: String, transform: (BatchQueueItem) -> BatchQueueItem) {
        ProcessingCoordinator.updateBatch { state ->
            state.copy(items = state.items.map { if (it.id == id) transform(it) else it })
        }
    }

    private fun promoteToForeground(
        title: String,
        text: String,
        progress: Float,
        indeterminate: Boolean
    ) {
        val notification = buildProgressNotification(
            title = title,
            text = text,
            progress = progress,
            indeterminate = indeterminate,
            cancelAction = ACTION_CANCEL_STUDIO
        )
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        ServiceCompat.startForeground(this, PROGRESS_NOTIFICATION_ID, notification, type)
    }

    private fun maybeUpdateProgressNotification(
        title: String,
        text: String,
        progress: Float,
        cancelAction: String
    ) {
        val now = System.currentTimeMillis()
        if (now - lastNotifyMs < 350L && progress < 0.99f) return
        lastNotifyMs = now
        val notification = buildProgressNotification(
            title = title,
            text = text,
            progress = progress,
            indeterminate = false,
            cancelAction = cancelAction
        )
        runCatching {
            notificationManager.notify(PROGRESS_NOTIFICATION_ID, notification)
        }
    }

    private fun buildProgressNotification(
        title: String,
        text: String,
        progress: Float,
        indeterminate: Boolean,
        cancelAction: String
    ): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val cancelIntent = Intent(this, StackProcessingService::class.java).apply {
            action = cancelAction
        }
        val cancelPendingIntent = PendingIntent.getService(
            this,
            1,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pct = (progress.coerceIn(0f, 1f) * 100f).roundToInt()
        return NotificationCompat.Builder(this, CHANNEL_PROGRESS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(text)
            .setSubText(if (!indeterminate) "$pct%" else "Background")
            .setProgress(100, pct, indeterminate)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPendingIntent)
            .addAction(0, "Cancel", cancelPendingIntent)
            .build()
    }

    private fun postCompletionNotification(title: String, text: String) {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            2,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_COMPLETE)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openPendingIntent)
            .build()
        runCatching {
            notificationManager.notify(COMPLETE_NOTIFICATION_ID, notification)
        }
    }

    private fun ensureChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val progressChannel = NotificationChannel(
                CHANNEL_PROGRESS,
                "Stacking Progress",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows real-time planetary frame scanning and stacking progress"
                setShowBadge(false)
            }
            val completeChannel = NotificationChannel(
                CHANNEL_COMPLETE,
                "Stacking Complete",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifies when background planetary stacking finishes"
            }
            notificationManager.createNotificationChannel(progressChannel)
            notificationManager.createNotificationChannel(completeChannel)
        }
    }

    private fun acquireWakeLock() {
        runCatching {
            if (wakeLock?.isHeld != true) {
                wakeLock?.acquire(2 * 60 * 60 * 1000L)
            }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
    }

    private fun checkStopIfIdle() {
        val studioBusy = studioJob?.isActive == true
        val batchBusy = batchJob?.isActive == true
        if (!studioBusy && !batchBusy) {
            releaseWakeLock()
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    override fun onDestroy() {
        studioJob?.cancel()
        batchJob?.cancel()
        serviceScope.cancel()
        releaseWakeLock()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_PROGRESS = "aether_stack_progress"
        private const val CHANNEL_COMPLETE = "aether_stack_complete"
        private const val PROGRESS_NOTIFICATION_ID = 4101
        private const val COMPLETE_NOTIFICATION_ID = 4102

        const val ACTION_START_STUDIO = "com.example.action.START_STUDIO"
        const val ACTION_CANCEL_STUDIO = "com.example.action.CANCEL_STUDIO"
        const val ACTION_START_BATCH = "com.example.action.START_BATCH"
        const val ACTION_CANCEL_BATCH = "com.example.action.CANCEL_BATCH"

        fun startStudio(context: Context, request: ProcessingCoordinator.StudioRequest) {
            ProcessingCoordinator.pendingStudioRequest = request
            val intent = Intent(context, StackProcessingService::class.java).apply {
                action = ACTION_START_STUDIO
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun cancelStudio(context: Context) {
            val intent = Intent(context, StackProcessingService::class.java).apply {
                action = ACTION_CANCEL_STUDIO
            }
            runCatching { context.startService(intent) }
        }

        fun startBatch(context: Context) {
            val intent = Intent(context, StackProcessingService::class.java).apply {
                action = ACTION_START_BATCH
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun cancelBatch(context: Context) {
            val intent = Intent(context, StackProcessingService::class.java).apply {
                action = ACTION_CANCEL_BATCH
            }
            runCatching { context.startService(intent) }
        }
    }
}
