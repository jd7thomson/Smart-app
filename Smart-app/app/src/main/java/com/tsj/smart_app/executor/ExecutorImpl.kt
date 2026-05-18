package com.tsj.smart_app.executor

import com.tsj.smart_app.triage.TriageResult
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExecutorImpl @Inject constructor(
    private val calendarExecutor: CalendarExecutor,
    private val taskExecutor: TaskExecutor,
) : Executor {

    private val _events = MutableSharedFlow<ExecutorEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<ExecutorEvent> = _events.asSharedFlow()

    override suspend fun execute(result: TriageResult): ExecutorReceipt {
        val r = when (result.kind) {
            TriageResult.Kind.EVENT -> calendarExecutor.execute(result)
            TriageResult.Kind.TASK  -> taskExecutor.execute(result)
            TriageResult.Kind.NOTE,
            TriageResult.Kind.FACT,
            TriageResult.Kind.QUERY -> ExecutorReceipt.PassThrough(result.rawPath, result.kind.name)
        }
        _events.emit(ExecutorEvent(result, r))
        return r
    }
}
