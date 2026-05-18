package com.tsj.smart_app.capture

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import com.tsj.smart_app.storage.RawItem
import com.tsj.smart_app.storage.WikiStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Captures microphone audio to an AAC-in-MP4 (.m4a) file and persists it via WikiStore.
 *
 * Plan 1A scope: only audio bytes are persisted; the transcript body is empty.
 * Plan 1B will read the .m4a back from disk and transcribe it via Gemma 4 multimodal.
 *
 * The vendored gallery AudioRecorderPanel embeds its AudioRecord lifecycle inside the
 * Composable (audioRecordState/audioStream are remember-scoped); there is no extractable
 * recorder class to adapt over. Rather than refactor the gallery code, we use Android's
 * MediaRecorder directly here — a self-contained ~50 lines that produces an encoded
 * .m4a ready for multimodal LLM ingest.
 */
@Singleton
class VoiceCaptureImpl @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val wikiStore: WikiStore,
) : VoiceCapture {

    private var recorder: MediaRecorder? = null
    private var tempFile: File? = null

    override suspend fun start() = withContext(Dispatchers.IO) {
        val file = File.createTempFile("smart-app-voice-", ".m4a", ctx.cacheDir)
        tempFile = file
        val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(ctx)
        } else {
            @Suppress("DEPRECATION") MediaRecorder()
        }
        r.setAudioSource(MediaRecorder.AudioSource.MIC)
        r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        r.setAudioSamplingRate(16000)
        r.setAudioChannels(1)
        r.setOutputFile(file.absolutePath)
        r.prepare()
        r.start()
        recorder = r
    }

    override suspend fun stop(): RawItem = withContext(Dispatchers.IO) {
        val r = recorder ?: error("VoiceCapture: stop() called without start()")
        val file = tempFile ?: error("VoiceCapture: stop() called without start()")
        try {
            r.stop()
        } catch (_: Exception) {
            // MediaRecorder.stop() throws on very-short clips with no frames written;
            // we still want to release the recorder and read whatever bytes exist.
        }
        r.release()
        recorder = null
        val bytes = file.readBytes()
        file.delete()
        tempFile = null

        val item = wikiStore.saveRaw(
            kind = RawItem.Kind.VOICE,
            body = "",  // transcript filled by Plan 1B (Gemma 4 multimodal pass)
            mediaBytes = bytes,
            mediaExtension = "m4a",
        )
        wikiStore.appendLog("voice capture: ${item.mdPath} (transcript pending)")
        item
    }
}
