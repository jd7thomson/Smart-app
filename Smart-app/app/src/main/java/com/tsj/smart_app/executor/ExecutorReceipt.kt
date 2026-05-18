package com.tsj.smart_app.executor

import com.tsj.smart_app.triage.TriageResult

sealed interface ExecutorReceipt {
    val rawPath: String

    data class EventCreated(
        override val rawPath: String,
        val calendarEventId: Long,
        val title: String,
        val startIso: String,
    ) : ExecutorReceipt

    data class TaskCreated(
        override val rawPath: String,
        val taskFile: String,
        val alarmId: Int?,
    ) : ExecutorReceipt

    data class PassThrough(
        override val rawPath: String,
        val kindName: String,            // for NOTE / FACT / QUERY in Plan 1B
    ) : ExecutorReceipt
}

/** Side-effect event emitted by [ExecutorImpl] for every executed [TriageResult].
 *  Pipelines (Compiler, Retriever) subscribe to this flow to react to PassThrough kinds. */
data class ExecutorEvent(val triage: TriageResult, val receipt: ExecutorReceipt)
