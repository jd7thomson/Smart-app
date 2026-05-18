package com.tsj.smart_app.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tsj.smart_app.capture.TextCapture
import com.tsj.smart_app.capture.VoiceCapture
import com.tsj.smart_app.executor.ExecutorImpl
import com.tsj.smart_app.pipeline.CapturePipeline
import com.tsj.smart_app.pipeline.RetrieverPipeline
import com.tsj.smart_app.storage.RawItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val textCapture: TextCapture,
    private val voiceCapture: VoiceCapture,
    private val capturePipeline: CapturePipeline,
    private val retrieverPipeline: RetrieverPipeline,
    executor: ExecutorImpl,
) : ViewModel() {

    private val _turns = MutableStateFlow<List<ChatTurn>>(emptyList())
    val turns: StateFlow<List<ChatTurn>> = _turns.asStateFlow()

    init {
        viewModelScope.launch {
            retrieverPipeline.answers.collect { ans ->
                _turns.update {
                    it + ChatTurn.AssistantAnswer(UUID.randomUUID().toString(), Instant.now(), ans)
                }
            }
        }
        viewModelScope.launch {
            executor.events.collect { ev ->
                _turns.update {
                    it + ChatTurn.Receipt(UUID.randomUUID().toString(), Instant.now(), ev.receipt)
                }
            }
        }
    }

    fun submitText(text: String) {
        viewModelScope.launch {
            val item = textCapture.capture(text)
            _turns.update {
                it + ChatTurn.User(UUID.randomUUID().toString(), Instant.now(), item, text)
            }
            routeToPipeline(item)
        }
    }

    fun startVoice() { viewModelScope.launch { voiceCapture.start() } }

    fun stopVoice() {
        viewModelScope.launch {
            val item = voiceCapture.stop()
            val transcript = if (item.kind == RawItem.Kind.VOICE) {
                runCatching {
                    String(
                        Files.readAllBytes(Path.of(item.mdPath)),
                        Charsets.UTF_8,
                    ).substringAfter("\n---\n", "")
                }.getOrDefault("")
            } else ""
            _turns.update {
                it + ChatTurn.User(UUID.randomUUID().toString(), Instant.now(), item, transcript)
            }
            routeToPipeline(item)
        }
    }

    private suspend fun routeToPipeline(item: RawItem) {
        runCatching { capturePipeline.onRawCaptured(item) }
            .onFailure { android.util.Log.e("ChatViewModel", "pipeline failed", it) }
    }
}
