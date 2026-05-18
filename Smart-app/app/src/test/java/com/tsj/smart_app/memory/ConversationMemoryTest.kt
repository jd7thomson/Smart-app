package com.tsj.smart_app.memory

import com.tsj.smart_app.storage.WikiStore
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import java.nio.file.Files

class ConversationMemoryTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    @Test
    fun `tail returns the last N log lines under the token cap`() = runTest {
        val root = tmpFolder.newFolder("Smart-app").toPath()
        Files.createDirectories(root)
        val log = root.resolve("log.md")
        val content = buildString {
            repeat(20) { i -> appendLine("2026-05-13T0$i | line $i".padEnd(60, 'x')) }
        }
        Files.write(log, content.toByteArray(Charsets.UTF_8))

        val store: WikiStore = mock { on { rootPath } doReturn root.toString() }
        val mem = ConversationMemory(store)

        val tail = mem.tail(maxTokens = 200)
        assertTrue("expected most recent line — got: $tail", tail.contains("line 19"))
        assertTrue("tail exceeds char cap (${tail.length} > 800)", tail.length <= 200 * 4)
    }
}
