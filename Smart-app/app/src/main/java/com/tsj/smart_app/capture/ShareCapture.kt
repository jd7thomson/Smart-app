package com.tsj.smart_app.capture

import com.tsj.smart_app.storage.RawItem
import com.tsj.smart_app.storage.WikiStore
import javax.inject.Inject

class ShareCaptureImpl @Inject constructor(
    private val wikiStore: WikiStore,
) : ShareCapture {

    override suspend fun capture(sharedText: String, sourceApp: String?): RawItem {
        val body = buildString {
            if (sourceApp != null) {
                appendLine("source: $sourceApp")
                appendLine()
            }
            append(sharedText)
        }
        val item = wikiStore.saveRaw(RawItem.Kind.SHARE, body, null, null)
        wikiStore.appendLog("share capture from ${sourceApp ?: "unknown"}: ${item.mdPath}")
        return item
    }
}
