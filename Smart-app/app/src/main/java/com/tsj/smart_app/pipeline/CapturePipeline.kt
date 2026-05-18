package com.tsj.smart_app.pipeline

import com.tsj.smart_app.executor.ExecutorImpl
import com.tsj.smart_app.settings.SettingsRepository
import com.tsj.smart_app.storage.RawItem
import com.tsj.smart_app.storage.WikiStore
import com.tsj.smart_app.triage.Triage
import com.tsj.smart_app.triage.TriageResult
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Bridge from a freshly captured [RawItem] into the triage / executor /
 * retriever pipelines.
 *
 *  - When the AI is paused, the item is filed to the wiki log and skipped.
 *  - Otherwise triage classifies the item.
 *  - **QUERY** results bypass the human-review queue and execute immediately
 *    so a question typed (or spoken) in chat produces an answer without the
 *    user having to open the Review sheet and confirm. The executor emits a
 *    PassThrough event that [RetrieverPipeline] picks up and answers.
 *  - All other kinds (EVENT / TASK / NOTE / FACT) go to [ReviewQueue]; the
 *    user confirms via the Review sheet and the confirmation handler calls
 *    [ExecutorImpl.execute] for them.
 */
@Singleton
class CapturePipeline @Inject constructor(
    private val triage: Triage,
    private val reviewQueue: ReviewQueue,
    private val executor: ExecutorImpl,
    private val settings: SettingsRepository,
    private val wikiStore: WikiStore,
) {
    suspend fun onRawCaptured(item: RawItem) {
        if (settings.isPaused().first()) {
            wikiStore.appendLog("paused — skipped triage for ${item.mdPath}")
            return
        }
        val result = triage.classify(item)
        when (result.kind) {
            TriageResult.Kind.QUERY -> executor.execute(result)
            else -> reviewQueue.enqueue(result)
        }
    }
}
