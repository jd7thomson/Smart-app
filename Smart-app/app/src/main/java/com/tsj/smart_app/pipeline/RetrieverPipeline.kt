package com.tsj.smart_app.pipeline

import com.tsj.smart_app.executor.ExecutorImpl
import com.tsj.smart_app.executor.ExecutorReceipt
import com.tsj.smart_app.retriever.Answer
import com.tsj.smart_app.retriever.Retriever
import com.tsj.smart_app.triage.TriageResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Subscribes to [ExecutorImpl.events] and dispatches QUERY PassThrough receipts
 * to the [Retriever], re-emitting the resulting [Answer] on [answers] for the
 * Chat UI (Task 14) to consume.
 *
 * Started once from [com.tsj.smart_app.GalleryApplication.onCreate].
 */
@Singleton
class RetrieverPipeline @Inject constructor(
    private val executor: ExecutorImpl,
    private val retriever: Retriever,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _answers = MutableSharedFlow<Answer>(extraBufferCapacity = 16)
    val answers: SharedFlow<Answer> = _answers.asSharedFlow()

    fun start() {
        scope.launch {
            executor.events
                .filter { it.receipt is ExecutorReceipt.PassThrough && it.triage.kind == TriageResult.Kind.QUERY }
                .collect { event ->
                    val q = event.triage.slots.queryText ?: event.triage.slots.body ?: return@collect
                    runCatching { retriever.answer(q) }
                        .onSuccess { _answers.emit(it) }
                        .onFailure { android.util.Log.e("RetrieverPipeline", "answer failed", it) }
                }
        }
    }
}
