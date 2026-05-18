package com.tsj.smart_app.embed

import org.junit.Ignore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * EmbedderImpl now loads a real MediaPipe TextEmbedder against a `.tflite`
 * file on disk + the native MediaPipe shared library, neither of which is
 * available on the host JVM. End-to-end coverage moves to androidTest and
 * the on-device dogfood. These unit tests cover the pure-Kotlin helpers
 * (URL parsing, name normalisation, L2 renormalisation) the impl relies on.
 */
@Ignore("Slice 2 — embedding path revives when HF OAuth + EmbeddingGemma land. See docs/superpowers/specs/2026-05-18-bm25-rerank-retrieval-design.md")
class EmbedderImplTest {

    @Test
    fun `parseHfResolveUrl extracts commit and file name from a HF URL`() {
        val url = "https://huggingface.co/litert-community/embeddinggemma-300m" +
            "/resolve/237e9124c87c6a802734e6e070a5e8bd79b8bd4e" +
            "/embeddinggemma-300M_seq256_mixed-precision.tflite?download=true"
        val parsed = parseHfResolveUrl(url)
        assertNotNull(parsed)
        assertEquals("237e9124c87c6a802734e6e070a5e8bd79b8bd4e", parsed!!.first)
        assertEquals("embeddinggemma-300M_seq256_mixed-precision.tflite", parsed.second)
    }

    @Test
    fun `parseHfResolveUrl returns null for a non-HF URL`() {
        assertNull(parseHfResolveUrl("https://example.com/model.bin"))
    }

    @Test
    fun `normalizeName replaces non-alphanumeric characters with underscores`() {
        assertEquals("embedding-gemma-300m", "embedding-gemma-300m".normalizeName())
        // Slashes and spaces and other punctuation become underscores.
        assertEquals("foo_bar_baz", "foo/bar baz".normalizeName())
        // Dots and dashes are preserved.
        assertEquals("v1.2-rc3", "v1.2-rc3".normalizeName())
    }

    @Test
    fun `l2RenormaliseInPlace produces a unit vector`() {
        val v = floatArrayOf(3f, 4f, 0f, 0f)
        l2RenormaliseInPlace(v)
        val norm = sqrt(v.sumOf { (it * it).toDouble() }).toFloat()
        assertTrue("expected unit-norm, got $norm", abs(norm - 1.0f) < 1e-5f)
        assertEquals(0.6f, v[0], 1e-5f)
        assertEquals(0.8f, v[1], 1e-5f)
    }

    @Test
    fun `l2RenormaliseInPlace leaves zero vector untouched`() {
        val v = floatArrayOf(0f, 0f, 0f)
        l2RenormaliseInPlace(v)
        assertEquals(0f, v[0], 0f)
        assertEquals(0f, v[1], 0f)
        assertEquals(0f, v[2], 0f)
    }
}
