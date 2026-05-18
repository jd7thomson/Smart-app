package com.tsj.smart_app.embed

// TODO(slice-2): dormant. Embedding-based retrieval path is unwired in Slice 1
// (EmbeddingGemma is gated, HF OAuth not yet implemented). Revived alongside
// the OAuth integration. Spec: docs/superpowers/specs/2026-05-18-bm25-rerank-retrieval-design.md

import android.content.Context
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.text.textembedder.TextEmbedder
import com.google.mediapipe.tasks.text.textembedder.TextEmbedder.TextEmbedderOptions
import com.tsj.smart_app.ai.ModelRegistry
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Loads EmbeddingGemma 300M via MediaPipe TextEmbedder.
 *
 * Cross-platform: MediaPipe TextEmbedder has official Android and iOS SDKs
 * with parallel APIs (a future iOS port can re-use this shape via Swift).
 *
 * Tokenization is handled internally by the .tflite metadata (no need to
 * ship sentencepiece.model alongside for this loader).
 *
 * Matryoshka 256-slice: MediaPipe returns the native 768-dim vector with
 * L2-normalisation already applied (we set `setL2Normalize(true)`). Taking
 * the first 256 dims preserves direction; we re-normalise the slice once.
 */
@Singleton
class EmbedderImpl @Inject constructor(
    @ApplicationContext private val ctx: Context,
) : Embedder {

    override val dimensions = 256

    private val mutex = Mutex()
    @Volatile private var delegate: TextEmbedder? = null

    private suspend fun ensure(): TextEmbedder = mutex.withLock {
        delegate ?: build().also { delegate = it }
    }

    private fun build(): TextEmbedder {
        // Model is downloaded into the Gallery-managed external-files path.
        // Path mirrors Gallery's `Model.getPath` —
        // <externalFilesDir>/<normalizedName>/<version>/<fileName>.
        val spec = ModelRegistry.EMBEDDING_GEMMA_300M
        val (commit, fileName) = parseHfResolveUrl(spec.downloadUrl)
            ?: error("EMBEDDING_GEMMA_300M.downloadUrl not HF /resolve/ shape")
        val modelDir = File(
            ctx.getExternalFilesDir(null),
            "${spec.id.normalizeName()}/$commit",
        )
        val modelFile = File(modelDir, fileName)
        check(modelFile.exists()) {
            "EmbeddingGemma model not on disk at ${modelFile.absolutePath}. " +
                "Did onboarding complete?"
        }
        val opts = TextEmbedderOptions.builder()
            .setBaseOptions(
                BaseOptions.builder().setModelAssetPath(modelFile.absolutePath).build()
            )
            .setL2Normalize(true)
            .build()
        return TextEmbedder.createFromOptions(ctx, opts)
    }

    override suspend fun embed(text: String): FloatArray = withContext(Dispatchers.Default) {
        val emb = ensure().embed(text)
        val full = emb.embeddingResult().embeddings()[0].floatEmbedding()
        // Take Matryoshka 256-slice + L2-renormalise the slice.
        val slice = full.copyOfRange(0, dimensions)
        l2RenormaliseInPlace(slice)
        slice
    }
}

// ----- internal helpers, exposed at package scope for testability -----

internal fun l2RenormaliseInPlace(v: FloatArray) {
    var s = 0f
    for (x in v) s += x * x
    val n = kotlin.math.sqrt(s)
    if (n > 0f) for (i in v.indices) v[i] = v[i] / n
}

internal fun String.normalizeName(): String =
    this.replace(Regex("[^A-Za-z0-9._-]"), "_")

internal fun parseHfResolveUrl(url: String): Pair<String, String>? {
    val marker = "/resolve/"
    val idx = url.indexOf(marker); if (idx < 0) return null
    val tail = url.substring(idx + marker.length).substringBefore('?')
    val slash = tail.indexOf('/'); if (slash < 0) return null
    return tail.substring(0, slash) to tail.substring(slash + 1)
}
