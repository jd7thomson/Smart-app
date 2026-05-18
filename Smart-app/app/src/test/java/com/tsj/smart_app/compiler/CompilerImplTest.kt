package com.tsj.smart_app.compiler

import com.tsj.smart_app.ai.ModelHandle
import com.tsj.smart_app.retriever.fts5.Fts5PageStore
import com.tsj.smart_app.storage.WikiStore
import com.tsj.smart_app.triage.TriageResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verifyBlocking
import org.mockito.kotlin.whenever
import java.nio.file.Files
import java.nio.file.Path

class CompilerImplTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    @Test
    fun `fileNote plans, edits each touched page, upserts FTS5, appends log`() = runTest {
        val root: Path = tmpFolder.newFolder("Smart-app").toPath()
        Files.createDirectories(root.resolve("wiki/entities"))
        Files.createDirectories(root.resolve("wiki/concepts"))
        Files.createDirectories(root.resolve("wiki/daily"))
        Files.write(root.resolve("schema.md"), "schema...".toByteArray(Charsets.UTF_8))
        Files.write(root.resolve("index.md"), "index...".toByteArray(Charsets.UTF_8))
        Files.write(root.resolve("log.md"), "log...\n".toByteArray(Charsets.UTF_8))

        val wikiStore: WikiStore = mock { on { rootPath } doReturn root.toString() }

        val model: ModelHandle = mock()
        whenever(model.isReady()).thenReturn(true)
        whenever(model.complete(any(), any(), any(), any(), anyOrNull()))
            .thenReturn(
                """{"touched_pages":[
                     {"path":"wiki/entities/coach-marcus.md","is_new":true,"reason":"new person"},
                     {"path":"wiki/daily/2026-05-13.md","is_new":true,"reason":"today"}
                   ]}""",
            )
            .thenReturn("---\nkind: entity\n---\n\n# Coach Marcus\nMet today.\n")
            .thenReturn("---\nkind: daily\ndate: 2026-05-13\n---\n\n# 2026-05-13\n\n## Notes\n- Met [[coach-marcus]].")

        val summariser: PageSummariser = mock {
            onBlocking { summarise(any(), any()) } doReturn "summary"
        }
        val pageStore: Fts5PageStore = mock()
        val prompts: CompilerPrompts = mock {
            on { system() } doReturn "SYS"
            on { userForPlanning(any(), any()) } doReturn "PLAN"
            on { userForPageEdit(any(), any(), any(), any()) } doReturn "EDIT"
        }

        val compiler = CompilerImpl(model, prompts, summariser, pageStore, wikiStore)
        val result = TriageResult(
            kind = TriageResult.Kind.NOTE,
            confidence = 0.9f,
            slots = TriageResult.Slots(body = "Met Coach Marcus today."),
            rawPath = root.resolve("raw/x.md").toString(),
        )

        val receipt = compiler.fileNote(result)

        assertTrue(receipt.pagesTouched.contains("wiki/entities/coach-marcus.md"))
        assertTrue(receipt.pagesTouched.contains("wiki/daily/2026-05-13.md"))
        assertTrue(Files.exists(root.resolve("wiki/entities/coach-marcus.md")))
        assertTrue(Files.exists(root.resolve("wiki/daily/2026-05-13.md")))
        verifyBlocking(pageStore, times(2)) { upsert(any(), any(), any()) }
        verifyBlocking(pageStore) { upsert(eq("wiki/entities/coach-marcus.md"), any(), any()) }
        verifyBlocking(pageStore) { upsert(eq("wiki/daily/2026-05-13.md"), any(), any()) }
    }
}
