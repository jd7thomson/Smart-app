package com.tsj.smart_app.storage

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.file.Files
import java.nio.file.Path

class WikiStoreImplTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun newStore(): WikiStoreImpl {
        // Use a subpath; do not pre-create it — ensureInitialized must create it.
        val root = tempFolder.root.toPath().resolve("Smart-app")
        return WikiStoreImpl(rootPath = root.toString())
    }

    @Test
    fun `ensureInitialized creates wiki root with seeded schema, index, log`() = runTest {
        val store = newStore()

        store.ensureInitialized()

        val root = Path.of(store.rootPath)
        assertTrue("wiki root not created", Files.isDirectory(root))
        assertTrue("schema.md not seeded", Files.exists(root.resolve("schema.md")))
        assertTrue("index.md not seeded", Files.exists(root.resolve("index.md")))
        assertTrue("log.md not seeded", Files.exists(root.resolve("log.md")))
        assertTrue("raw/ not created", Files.isDirectory(root.resolve("raw")))
        assertTrue("wiki/ not created", Files.isDirectory(root.resolve("wiki")))
    }

    @Test
    fun `ensureInitialized is idempotent - running twice does not overwrite seeded files`() = runTest {
        val store = newStore()

        store.ensureInitialized()
        Files.write(Path.of(store.rootPath, "schema.md"), "USER EDIT".toByteArray(Charsets.UTF_8))

        store.ensureInitialized()

        assertEquals(
            "USER EDIT",
            String(Files.readAllBytes(Path.of(store.rootPath, "schema.md")), Charsets.UTF_8),
        )
    }

    @Test
    fun `saveRaw with TEXT writes a markdown file under raw and returns its path`() = runTest {
        val store = newStore()
        store.ensureInitialized()

        val item = store.saveRaw(kind = RawItem.Kind.TEXT, body = "Met Coach Marcus today.")

        assertEquals(RawItem.Kind.TEXT, item.kind)
        assertTrue("mdPath not inside wiki root", item.mdPath.startsWith(store.rootPath))
        assertTrue("mdPath does not end with -text.md", item.mdPath.endsWith("-text.md"))
        assertEquals(null, item.mediaPath)

        val content = String(Files.readAllBytes(Path.of(item.mdPath)), Charsets.UTF_8)
        assertTrue("body not persisted", content.contains("Met Coach Marcus today."))
        assertTrue("missing YAML frontmatter", content.startsWith("---"))
    }

    @Test
    fun `saveRaw with VOICE writes both a markdown transcript and an m4a sidecar`() = runTest {
        val store = newStore()
        store.ensureInitialized()
        val fakeAudio = byteArrayOf(0x00, 0x01, 0x02, 0x03)

        val item = store.saveRaw(
            kind = RawItem.Kind.VOICE,
            body = "transcript text",
            mediaBytes = fakeAudio,
            mediaExtension = "m4a",
        )

        assertTrue(item.mdPath.endsWith("-voice.transcript.md"))
        assertTrue(item.mediaPath!!.endsWith("-voice.m4a"))
        assertTrue(Files.exists(Path.of(item.mdPath)))
        assertTrue(Files.exists(Path.of(item.mediaPath!!)))
    }

    @Test
    fun `listRecent returns saved items newest-first`() = runTest {
        val store = newStore()
        store.ensureInitialized()

        store.saveRaw(RawItem.Kind.TEXT, "first")
        Thread.sleep(1100)  // ensure distinct second-resolution timestamps
        store.saveRaw(RawItem.Kind.TEXT, "second")

        val recent = store.listRecent(limit = 10)
        assertEquals(2, recent.size)
        assertTrue(
            String(Files.readAllBytes(Path.of(recent[0].mdPath)), Charsets.UTF_8).contains("second")
        )
        assertTrue(
            String(Files.readAllBytes(Path.of(recent[1].mdPath)), Charsets.UTF_8).contains("first")
        )
    }

    @Test
    fun `appendLog adds a line to log dot md`() = runTest {
        val store = newStore()
        store.ensureInitialized()

        store.appendLog("captured raw item raw/foo.md")

        val log = String(Files.readAllBytes(Path.of(store.rootPath, "log.md")), Charsets.UTF_8)
        assertTrue("log line not appended", log.contains("captured raw item raw/foo.md"))
        assertTrue(log.trim().endsWith("captured raw item raw/foo.md"))
    }
}
