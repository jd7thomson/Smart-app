package com.tsj.smart_app.ai

/**
 * Catalog of models Smart-app uses.
 *
 * - Gemma 4 E2B → Triage, Executor, PageSummariser (fast paths).
 * - Gemma 4 E4B → Compiler, Retriever (heavier reasoning).
 * - EmbeddingGemma 300M → dense-vector retrieval (loaded via MediaPipe
 *   TextEmbedder, NOT LiteRT-LM chat).
 *
 * We deliberately do NOT use FunctionGemma 270M — Gemma 4 E2B is open-source,
 * more capable, supports structured-output and function-calling natively, and
 * keeps the model-bundle download surface smaller.
 */
data class ModelSpec(
    val id: String,
    val displayName: String,
    val downloadUrl: String,
    /**
     * Integrity reference. The vendored Gallery allowlist schema
     * (gallery/model_allowlists/1_0_13.json) does not carry per-file sha256s —
     * it relies on the Hugging Face commit hash plus HTTPS transport for
     * integrity. We store the Hugging Face commit hash here verbatim and
     * preserve the field name `sha256` (a stable "integrity reference") for
     * the sake of consumers. A future refactor may rename this to
     * `commitHash` — that's out of scope for the Bundle A model-layer fix.
     */
    val sha256: String,
    val sizeBytes: Long,
    /**
     * False when the model is registered for forward-compat / future-slice use
     * but should NOT be enqueued for download in the current build. Used by
     * onboarding and the build-time URL audit to skip dormant entries.
     */
    val eligibleForDownload: Boolean = true,
)

object ModelRegistry {
    // Source: gallery/model_allowlists/1_0_13.json — entry "Gemma-4-E2B-it".
    // downloadUrl mirrors AllowedModel.toModel():
    //   https://huggingface.co/{modelId}/resolve/{commitHash}/{modelFile}?download=true
    // The `commitHash` below is the model's `commitHash` (NOT the
    // updatableModelFiles[0].commitHash) so the URL points at a stable revision.
    val GEMMA_4_E2B = ModelSpec(
        id = "gemma-4-e2b-it-int4",
        displayName = "Gemma 4 · E2B (int4, edge)",
        downloadUrl =
            "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm" +
                "/resolve/6e5c4f1e395deb959c494953478fa5cec4b8008f" +
                "/gemma-4-E2B-it.litertlm?download=true",
        sha256 = "6e5c4f1e395deb959c494953478fa5cec4b8008f",
        sizeBytes = 2_588_147_712L,
    )

    // Source: gallery/model_allowlists/1_0_13.json — entry "Gemma-4-E4B-it".
    // Same URL convention as E2B (see vendoring notes §4). Used by Compiler
    // (page-edit reasoning) and Retriever (multi-page synthesis). The user
    // may opt out of E4B via Settings on low-RAM devices (see Gemma4LargeModule).
    val GEMMA_4_E4B = ModelSpec(
        id = "gemma-4-e4b-it-int4",
        displayName = "Gemma 4 · E4B (int4, edge)",
        downloadUrl =
            "https://huggingface.co/litert-community/gemma-4-E4B-it-litert-lm" +
                "/resolve/28299f30ee4d43294517a4ac93abd6163412f07f" +
                "/gemma-4-E4B-it.litertlm?download=true",
        sha256 = "28299f30ee4d43294517a4ac93abd6163412f07f",
        sizeBytes = 3_659_530_240L,
    )

    // Verified via Hugging Face API 2026-05-18.
    // litert-community/embeddinggemma-300m@237e9124c87c6a802734e6e070a5e8bd79b8bd4e
    // The seq256 generic CPU build is the broadest-compat choice.
    // Loaded via MediaPipe TextEmbedder (NOT LiteRT-LM chat).
    val EMBEDDING_GEMMA_300M = ModelSpec(
        id = "embedding-gemma-300m",
        displayName = "EmbeddingGemma 300M",
        downloadUrl =
            "https://huggingface.co/litert-community/embeddinggemma-300m" +
                "/resolve/237e9124c87c6a802734e6e070a5e8bd79b8bd4e" +
                "/embeddinggemma-300M_seq256_mixed-precision.tflite?download=true",
        sha256 = "237e9124c87c6a802734e6e070a5e8bd79b8bd4e", // HF commit hash, see KDoc on ModelSpec
        sizeBytes = 179_131_736L,
        eligibleForDownload = false,
    )

    // SentencePiece tokenizer companion. Only required if we ever swap to a
    // LiteRT-Native embedding path; MediaPipe TextEmbedder's TFLite metadata
    // embeds the tokenizer. Kept registered so onboarding can grab it once.
    val EMBEDDING_GEMMA_300M_SPM = ModelSpec(
        id = "embedding-gemma-300m-spm",
        displayName = "EmbeddingGemma tokenizer",
        downloadUrl =
            "https://huggingface.co/litert-community/embeddinggemma-300m" +
                "/resolve/237e9124c87c6a802734e6e070a5e8bd79b8bd4e" +
                "/sentencepiece.model?download=true",
        sha256 = "237e9124c87c6a802734e6e070a5e8bd79b8bd4e",
        sizeBytes = 4_683_319L,
        eligibleForDownload = false,
    )
}
