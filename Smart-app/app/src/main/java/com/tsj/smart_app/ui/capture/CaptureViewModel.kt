package com.tsj.smart_app.ui.capture

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tsj.smart_app.capture.TextCapture
import com.tsj.smart_app.capture.VoiceCapture
import com.tsj.smart_app.pipeline.CapturePipeline
import com.tsj.smart_app.storage.RawItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface CaptureUiState {
    data object Idle : CaptureUiState
    data object Recording : CaptureUiState
    data class Done(val item: RawItem) : CaptureUiState
    data class Error(val message: String) : CaptureUiState
}

@HiltViewModel
class CaptureViewModel @Inject constructor(
    private val textCapture: TextCapture,
    private val voiceCapture: VoiceCapture,
    private val capturePipeline: CapturePipeline,
) : ViewModel() {

    private val _state = MutableStateFlow<CaptureUiState>(CaptureUiState.Idle)
    val state: StateFlow<CaptureUiState> = _state.asStateFlow()

    fun captureText(text: String) {
        viewModelScope.launch {
            runCatching { textCapture.capture(text) }
                .onSuccess { afterCapture(it) }
                .onFailure { _state.value = CaptureUiState.Error(it.message ?: "capture failed") }
        }
    }

    fun startVoice() {
        viewModelScope.launch {
            runCatching { voiceCapture.start() }
                .onSuccess { _state.value = CaptureUiState.Recording }
                .onFailure { _state.value = CaptureUiState.Error(it.message ?: "recorder failed") }
        }
    }

    fun stopVoice() {
        viewModelScope.launch {
            runCatching { voiceCapture.stop() }
                .onSuccess { afterCapture(it) }
                .onFailure { _state.value = CaptureUiState.Error(it.message ?: "stop failed") }
        }
    }

    fun reset() { _state.value = CaptureUiState.Idle }

    private fun afterCapture(item: RawItem) {
        _state.value = CaptureUiState.Done(item)
        viewModelScope.launch { runCatching { capturePipeline.onRawCaptured(item) } }
    }
}
