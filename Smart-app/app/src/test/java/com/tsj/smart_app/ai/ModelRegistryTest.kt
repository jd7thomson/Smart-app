package com.tsj.smart_app.ai

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelRegistryTest {

    @Test
    fun `Gemma 4 E2B spec has real download metadata`() {
        val spec = ModelRegistry.GEMMA_4_E2B
        assertTrue(
            "downloadUrl not filled in: ${spec.downloadUrl}",
            spec.downloadUrl.startsWith("https://"),
        )
        assertNotEquals("sha256 not filled in", "TODO_FROM_VENDORING_NOTES", spec.sha256)
        assertTrue("sizeBytes not filled in: ${spec.sizeBytes}", spec.sizeBytes > 0)
    }

    @Test
    fun `all model specs have real download metadata`() {
        listOf(
            ModelRegistry.GEMMA_4_E2B,
            ModelRegistry.GEMMA_4_E4B,
            ModelRegistry.EMBEDDING_GEMMA_300M,
            ModelRegistry.EMBEDDING_GEMMA_300M_SPM,
        ).forEach { spec ->
            assertTrue(
                "[${spec.id}] downloadUrl not filled in: ${spec.downloadUrl}",
                spec.downloadUrl.startsWith("https://"),
            )
            assertTrue(
                "[${spec.id}] sha256 not filled in: '${spec.sha256}'",
                spec.sha256.isNotBlank(),
            )
            assertTrue(
                "[${spec.id}] sizeBytes not filled in: ${spec.sizeBytes}",
                spec.sizeBytes > 0,
            )
        }
    }

    @Test
    fun `EmbeddingGemma entries are flagged ineligibleForDownload`() {
        assertFalse(ModelRegistry.EMBEDDING_GEMMA_300M.eligibleForDownload)
        assertFalse(ModelRegistry.EMBEDDING_GEMMA_300M_SPM.eligibleForDownload)
    }

    @Test
    fun `Gemma 4 chat entries are eligible for download by default`() {
        assertTrue(ModelRegistry.GEMMA_4_E2B.eligibleForDownload)
        assertTrue(ModelRegistry.GEMMA_4_E4B.eligibleForDownload)
    }
}
