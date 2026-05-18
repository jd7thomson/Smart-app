package com.tsj.smart_app.executor

import com.tsj.smart_app.triage.TriageResult

interface Executor {
    /** Returns receipt of side effects performed. Throws ExecutorException on failure. */
    suspend fun execute(result: TriageResult): ExecutorReceipt
}

class ExecutorException(msg: String, cause: Throwable? = null) : RuntimeException(msg, cause)
