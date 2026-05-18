package com.tsj.smart_app.executor

import android.app.AlarmManager
import com.tsj.smart_app.storage.WikiStore
import com.tsj.smart_app.triage.TriageResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
class TaskExecutorTest {

    @Test
    fun `creates a markdown task file and schedules an alarm when due is set`() = runTest {
        val tmpRoot = Files.createTempDirectory("smart-app")
        val store: WikiStore = mock {
            on { rootPath } doReturn tmpRoot.toString()
        }
        Files.createDirectories(tmpRoot.resolve("wiki/tasks"))

        val alarm: AlarmManager = mock()
        val exec = TaskExecutor(
            wikiStore = store,
            alarmManager = alarm,
            appContext = RuntimeEnvironment.getApplication(),
        )

        val result = TriageResult(
            kind = TriageResult.Kind.TASK,
            confidence = 0.8f,
            slots = TriageResult.Slots(
                title = "Buy resistance bands",
                due = "2026-05-20T09:00:00+01:00",
                priority = TriageResult.Priority.MEDIUM,
            ),
            rawPath = "/raw/x.md",
        )

        val receipt = exec.execute(result) as ExecutorReceipt.TaskCreated

        assertTrue(receipt.taskFile.endsWith(".md"))
        assertTrue(Files.exists(java.nio.file.Path.of(receipt.taskFile)))
        val md = String(Files.readAllBytes(java.nio.file.Path.of(receipt.taskFile)), Charsets.UTF_8)
        assertTrue(md.contains("Buy resistance bands"))
        assertTrue(md.contains("priority: MEDIUM"))
        assertNotNull(receipt.alarmId)
        verify(alarm).setExactAndAllowWhileIdle(eq(AlarmManager.RTC_WAKEUP), any(), any())
    }

    @Test
    fun `creates a task file without alarm when due is absent`() = runTest {
        val tmpRoot = Files.createTempDirectory("smart-app")
        val store: WikiStore = mock { on { rootPath } doReturn tmpRoot.toString() }
        Files.createDirectories(tmpRoot.resolve("wiki/tasks"))
        val alarm: AlarmManager = mock()
        val exec = TaskExecutor(
            wikiStore = store,
            alarmManager = alarm,
            appContext = RuntimeEnvironment.getApplication(),
        )

        val result = TriageResult(
            kind = TriageResult.Kind.TASK,
            confidence = 0.7f,
            slots = TriageResult.Slots(title = "Call mum"),
            rawPath = "/raw/x.md",
        )

        val receipt = exec.execute(result) as ExecutorReceipt.TaskCreated
        assertEquals(null, receipt.alarmId)
        verifyNoInteractions(alarm)
    }
}
