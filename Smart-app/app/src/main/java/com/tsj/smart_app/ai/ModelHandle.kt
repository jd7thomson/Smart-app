package com.tsj.smart_app.ai

/**
 * Thin abstraction over an on-device generative model.
 * Implementations wrap Gallery's vendored LiteRT / MediaPipe runtime.
 *
 * The interface is deliberately narrow: every model-using subsystem
 * (Triage, Compiler, Retriever) calls only these methods. This keeps
 * the LLM-runtime swap surface to one file.
 */
interface ModelHandle {

    /** Identifier of the underlying model bundle, e.g. "gemma-4-e2b-it-int4". */
    val id: String

    /** Whether the model bundle has been downloaded and is ready to load. */
    suspend fun isReady(): Boolean

    /** Idempotent: downloads the model bundle if absent, loads it into memory. */
    suspend fun ensureLoaded()

    /**
     * Run a completion. `schema` (when non-null) constrains the output to valid JSON
     * matching the schema. Implementations should use the runtime's structured-output
     * mode where available; otherwise enforce via post-hoc validation + retry.
     */
    suspend fun complete(
        systemPrompt: String,
        userPrompt: String,
        maxTokens: Int = 256,
        temperature: Float = 0.0f,
        schema: String? = null,
    ): String

    /** Release model resources. Subsequent calls require ensureLoaded() again. */
    suspend fun unload()
}
