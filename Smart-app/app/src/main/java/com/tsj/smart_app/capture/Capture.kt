package com.tsj.smart_app.capture

import com.tsj.smart_app.storage.RawItem

/**
 * Capture surfaces: voice, text, share-target.
 * Each implementation produces a RawItem and persists it via WikiStore.
 */
interface TextCapture {
    suspend fun capture(text: String): RawItem
}

interface VoiceCapture {
    suspend fun start()
    suspend fun stop(): RawItem      // returns the captured item after stopping recording
}

interface ShareCapture {
    suspend fun capture(sharedText: String, sourceApp: String?): RawItem
}
