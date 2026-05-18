package com.tsj.smart_app.storage

import java.time.Instant

/**
 * A captured raw input — voice transcript, typed text, or shared content.
 *
 * Files on disk:
 *   - For voice: <wikiDir>/raw/<isoTimestamp>-voice.m4a + <isoTimestamp>-voice.transcript.md
 *   - For text:  <wikiDir>/raw/<isoTimestamp>-text.md
 *   - For share: <wikiDir>/raw/<isoTimestamp>-share.md
 *
 * `mdPath` always points at the markdown sidecar/body — the rest of the system
 * reads markdown, never raw audio.
 */
data class RawItem(
    val capturedAt: Instant,
    val kind: Kind,
    val mdPath: String,        // absolute path on device
    val mediaPath: String?,    // absolute path to .m4a if voice, else null
) {
    enum class Kind { VOICE, TEXT, SHARE }
}
