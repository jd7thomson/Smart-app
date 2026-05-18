package com.tsj.smart_app.pipeline

import com.tsj.smart_app.compiler.Compiler
import com.tsj.smart_app.executor.ExecutorImpl
import com.tsj.smart_app.executor.ExecutorReceipt
import com.tsj.smart_app.triage.TriageResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Subscribes to [ExecutorImpl.events] and dispatches NOTE/FACT PassThrough
 * receipts to the [Compiler] for incremental wiki integration.
 *
 * Started once from [com.tsj.smart_app.GalleryApplication.onCreate].
 */
@Singleton
class CompilerPipeline @Inject constructor(
    private val executor: ExecutorImpl,
    private val compiler: Compiler,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun start() {
        scope.launch {
            executor.events
                .filter {
                    it.receipt is ExecutorReceipt.PassThrough &&
                        (it.triage.kind == TriageResult.Kind.NOTE || it.triage.kind == TriageResult.Kind.FACT)
                }
                .collect { event ->
                    runCatching { compiler.fileNote(event.triage) }
                        .onFailure { android.util.Log.e("CompilerPipeline", "fileNote failed", it) }
                }
        }
    }
}
