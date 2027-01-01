package com.example.service

import android.net.Uri
import com.example.data.model.ProcessingConfig
import com.example.engine.SyntheticDemoGenerator
import com.example.viewmodel.BatchUiState
import com.example.viewmodel.StudioUiState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Process-scoped state holder shared between [StackProcessingService] and [com.example.viewmodel.AetherViewModel].
 * Keeping active state and jobs outside ViewModel guarantees uninterrupted processing when the user
 * switches apps, locks the screen, or when the Activity is recreated.
 */
object ProcessingCoordinator {

    data class StudioRequest(
        val uri: Uri?,
        val demoTarget: SyntheticDemoGenerator.DemoTarget?,
        val config: ProcessingConfig
    )

    private val _studioState = MutableStateFlow(StudioUiState())
    val studioState: StateFlow<StudioUiState> = _studioState.asStateFlow()

    private val _batchState = MutableStateFlow(BatchUiState())
    val batchState: StateFlow<BatchUiState> = _batchState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    @Volatile
    var activeDemoTarget: SyntheticDemoGenerator.DemoTarget? = null

    @Volatile
    var pendingStudioRequest: StudioRequest? = null

    fun updateStudio(transform: (StudioUiState) -> StudioUiState) {
        _studioState.update(transform)
    }

    fun updateBatch(transform: (BatchUiState) -> BatchUiState) {
        _batchState.update(transform)
    }

    fun emitMessage(text: String) {
        _messages.tryEmit(text)
    }
}
