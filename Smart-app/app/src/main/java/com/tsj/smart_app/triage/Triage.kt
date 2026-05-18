package com.tsj.smart_app.triage

import com.tsj.smart_app.storage.RawItem

/**
 * Classifies a captured [RawItem] (voice transcript, typed text, or shared
 * content) into a [TriageResult] with extracted slots.
 *
 * Implementations are expected to call out to Gemma 4 E2B in structured-output
 * mode behind a coroutine-suspending call. See Plan 1B Task 4 for [TriageImpl].
 */
interface Triage {
    suspend fun classify(item: RawItem): TriageResult
}
