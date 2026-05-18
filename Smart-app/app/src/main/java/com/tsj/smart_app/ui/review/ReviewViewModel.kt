package com.tsj.smart_app.ui.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tsj.smart_app.executor.Executor
import com.tsj.smart_app.executor.ExecutorReceipt
import com.tsj.smart_app.pipeline.ReviewQueue
import com.tsj.smart_app.triage.TriageResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ReviewState {
    data object Idle : ReviewState
    data class Executing(val target: TriageResult) : ReviewState
    data class Done(val receipt: ExecutorReceipt) : ReviewState
    data class Error(val msg: String) : ReviewState
}

@HiltViewModel
class ReviewViewModel @Inject constructor(
    val queue: ReviewQueue,
    private val executor: Executor,
) : ViewModel() {

    private val _state = MutableStateFlow<ReviewState>(ReviewState.Idle)
    val state: StateFlow<ReviewState> = _state.asStateFlow()

    fun confirm(result: TriageResult) {
        _state.value = ReviewState.Executing(result)
        viewModelScope.launch {
            runCatching { executor.execute(result) }
                .onSuccess {
                    queue.dequeue(result)
                    _state.value = ReviewState.Done(it)
                }
                .onFailure { _state.value = ReviewState.Error(it.message ?: "execution failed") }
        }
    }

    fun edit(index: Int, updated: TriageResult) = queue.replaceAt(index, updated)
    fun dismiss(result: TriageResult) = queue.dequeue(result)
    fun resetState() { _state.value = ReviewState.Idle }
}
