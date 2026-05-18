package com.tsj.smart_app.ai

import android.content.Context
import com.tsj.smart_app.data.BuiltInTaskId
import com.tsj.smart_app.data.DownloadRepository
import com.tsj.smart_app.data.Model
import com.tsj.smart_app.data.ModelDownloadStatusType
import com.tsj.smart_app.data.RuntimeType
import com.tsj.smart_app.runtime.runtimeHelper
import com.google.ai.edge.litertlm.Contents
import dagger.Lazy
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Adapter wrapping Gallery's vendored `LlmChatModelHelper` runtime (LiteRT-LM)
 * and `DownloadRepository` (WorkManager-backed) as a [ModelHandle].
 *
 * Wiring map (from Plan 1A vendoring notes §3 + research bundle):
 *   - isReady       → on-disk file exists at `model.getPath(ctx)` AND
 *                     `model.instance != null`
 *   - ensureLoaded  → enqueue a download via [DownloadRepository] if file is
 *                     absent; then `model.runtimeHelper.initialize(...)`.
 *   - complete      → `model.runtimeHelper.runInference(...)` accumulating
 *                     partial chunks until `done = true`. When `schema != null`
 *                     we re-initialize the conversation with
 *                     `enableConversationConstrainedDecoding = true` so the
 *                     decoder honours the structure (LiteRT-LM treats this as
 *                     a global per-conversation flag — see
 *                     `LlmChatModelHelper.kt:157`).
 *   - unload        → `model.runtimeHelper.cleanUp(model) { … }`.
 *
 * Note on `schema`: the Gallery's ConstrainedDecoding hook works without
 * requiring a `ToolProvider` — the flag flips global state inside the engine
 * for that conversation. We do NOT attempt to translate the schema string to
 * a ToolProvider here; instead, the calling Triage/Compiler/Retriever code
 * post-validates the JSON and retries on parse failure (the existing pattern
 * in [com.tsj.smart_app.triage.TriageImpl]). A future refactor can wire
 * the LiteRT-LM JSON-Schema tool once that API stabilises.
 */
internal class GalleryModelHandle(
    private val ctx: Context,
    private val spec: ModelSpec,
    private val downloadRepository: Lazy<DownloadRepository>,
) : ModelHandle {

    override val id: String = spec.id

    private val model: Model = spec.toGalleryModel()
    private val loadMutex = Mutex()

    override suspend fun isReady(): Boolean = modelFileExists() && model.instance != null

    private fun modelFileExists(): Boolean {
        val f = File(model.getPath(ctx))
        return f.exists() && f.length() > 0L
    }

    override suspend fun ensureLoaded() {
        if (model.instance != null) return
        loadMutex.withLock {
            if (model.instance != null) return
            if (!modelFileExists()) downloadBlocking()
            initializeBlocking(systemInstructionText = null, constrained = false)
        }
    }

    private suspend fun downloadBlocking(): Unit = suspendCancellableCoroutine { cont ->
        downloadRepository.get().downloadModel(task = null, model = model) { _, status ->
            when (status.status) {
                ModelDownloadStatusType.SUCCEEDED -> {
                    if (cont.isActive) cont.resume(Unit)
                }
                ModelDownloadStatusType.FAILED -> {
                    if (cont.isActive) cont.resumeWithException(
                        RuntimeException(
                            "Download failed for ${spec.id}: ${status.errorMessage}"
                        )
                    )
                }
                else -> Unit
            }
        }
    }

    private suspend fun initializeBlocking(
        systemInstructionText: String?,
        constrained: Boolean,
    ): Unit = suspendCancellableCoroutine { cont ->
        val sysInstr = systemInstructionText?.let { Contents.of(it) }
        model.runtimeHelper.initialize(
            context = ctx,
            model = model,
            taskId = BuiltInTaskId.LLM_CHAT,
            supportImage = false,
            supportAudio = false,
            onDone = { err ->
                if (err.isNotEmpty()) {
                    if (cont.isActive) cont.resumeWithException(
                        RuntimeException("Init failed for ${spec.id}: $err")
                    )
                } else {
                    if (cont.isActive) cont.resume(Unit)
                }
            },
            systemInstruction = sysInstr,
            tools = listOf(),
            enableConversationConstrainedDecoding = constrained,
        )
    }

    private suspend fun reinitWithSystemAndConstraint(
        systemPrompt: String?,
        constrained: Boolean,
    ) {
        // The LiteRT-LM engine's constrained-decoding flag is set at conversation
        // creation; the cleanest way to flip it per-call is to tear the model
        // down and re-initialise. Slice 2 will switch to `resetConversation`
        // which is cheaper, but the API requires the engine to already be up.
        if (model.instance != null) {
            unloadInternal()
        }
        initializeBlocking(systemInstructionText = systemPrompt, constrained = constrained)
    }

    override suspend fun complete(
        systemPrompt: String,
        userPrompt: String,
        maxTokens: Int,
        temperature: Float,
        schema: String?,
    ): String = loadMutex.withLock {
        // Ensure file present.
        if (!modelFileExists()) downloadBlocking()
        // (Re)init engine with the right system-prompt + constrained flag for
        // this call. We never share conversations across callers in Slice 1.
        val wantsConstrained = schema != null
        reinitWithSystemAndConstraint(
            systemPrompt = systemPrompt.takeIf { it.isNotBlank() },
            constrained = wantsConstrained,
        )

        val buffer = StringBuilder()
        suspendCancellableCoroutine<String> { cont ->
            model.runtimeHelper.runInference(
                model = model,
                input = userPrompt,
                resultListener = { partial, done, _ ->
                    buffer.append(partial)
                    if (done && cont.isActive) {
                        cont.resume(buffer.toString())
                    }
                },
                cleanUpListener = { /* no-op; Slice 1 doesn't multiplex */ },
                onError = { msg ->
                    if (cont.isActive) cont.resumeWithException(
                        RuntimeException("Inference failed for ${spec.id}: $msg")
                    )
                },
            )
        }
    }

    override suspend fun unload() = loadMutex.withLock { unloadInternal() }

    private suspend fun unloadInternal(): Unit = suspendCancellableCoroutine { cont ->
        if (model.instance == null) {
            if (cont.isActive) cont.resume(Unit)
            return@suspendCancellableCoroutine
        }
        model.runtimeHelper.cleanUp(model = model) {
            if (cont.isActive) cont.resume(Unit)
        }
    }

}

/**
 * Translates a Smart-app [ModelSpec] into Gallery's [Model] data shape so the
 * vendored runtime + downloader can consume it. The URL is parsed back into
 * `modelId/commitHash/fileName` because Gallery's `Model.getPath` and
 * `DownloadWorker` reconstruct the path from `normalizedName/version/
 * downloadFileName` rather than from the URL.
 *
 * `isLlm` defaults to true (the Gemma 4 variants); set false for the
 * EmbeddingGemma / SPM tokenizer specs — Gallery's `Model` flag is purely
 * informational for its built-in chat UI and does not affect download.
 */
internal fun ModelSpec.toGalleryModel(isLlm: Boolean = true): Model {
    val (commit, fileName) = parseHfResolveUrl(downloadUrl)
        ?: error("ModelSpec.downloadUrl not HF /resolve/ shape: $downloadUrl")
    return Model(
        name = id,
        displayName = displayName,
        url = downloadUrl,
        sizeInBytes = sizeBytes,
        downloadFileName = fileName,
        version = commit,
        isLlm = isLlm,
        runtimeType = if (isLlm) RuntimeType.LITERT_LM else RuntimeType.UNKNOWN,
    ).also { it.preProcess() }
}

/**
 * Parses a Hugging Face `/resolve/{commit}/{filename}` URL.
 * Returns `(commitHash, fileName)` or `null` if the URL doesn't match.
 */
internal fun parseHfResolveUrl(url: String): Pair<String, String>? {
    val marker = "/resolve/"
    val idx = url.indexOf(marker)
    if (idx < 0) return null
    val tail = url.substring(idx + marker.length).substringBefore('?')
    val slash = tail.indexOf('/')
    if (slash < 0) return null
    return tail.substring(0, slash) to tail.substring(slash + 1)
}
