package com.tsj.smart_app.capture

import com.tsj.smart_app.storage.RawItem
import com.tsj.smart_app.storage.WikiStore
import javax.inject.Inject

class TextCaptureImpl @Inject constructor(
    private val wikiStore: WikiStore,
) : TextCapture {

    override suspend fun capture(text: String): RawItem {
        val item = wikiStore.saveRaw(RawItem.Kind.TEXT, text, null, null)
        wikiStore.appendLog("text capture: ${item.mdPath}")
        return item
    }
}
