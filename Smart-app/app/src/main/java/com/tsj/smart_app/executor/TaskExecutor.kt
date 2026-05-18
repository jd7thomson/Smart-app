package com.tsj.smart_app.executor

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.tsj.smart_app.storage.WikiStore
import com.tsj.smart_app.triage.TriageResult
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.file.Files
import java.nio.file.Path
import java.time.OffsetDateTime
import javax.inject.Inject

class TaskExecutor @Inject constructor(
    private val wikiStore: WikiStore,
    private val alarmManager: AlarmManager,
    @ApplicationContext private val appContext: Context,
) {

    suspend fun execute(result: TriageResult): ExecutorReceipt.TaskCreated = withContext(Dispatchers.IO) {
        require(result.kind == TriageResult.Kind.TASK) { "TaskExecutor only handles TASK" }
        val title = result.slots.title ?: throw ExecutorException("TASK missing title")

        val id = "%010d-%s".format(System.currentTimeMillis() / 1000, slugify(title))
        val dir = Path.of(wikiStore.rootPath, "wiki", "tasks")
        Files.createDirectories(dir)
        val file = dir.resolve("$id.md")

        val body = buildString {
            appendLine("---")
            appendLine("id: $id")
            appendLine("title: $title")
            result.slots.due?.let { appendLine("due: $it") }
            result.slots.priority?.let { appendLine("priority: $it") }
            appendLine("source_raw: ${result.rawPath}")
            appendLine("status: open")
            appendLine("---")
            appendLine()
            appendLine("- [ ] $title")
        }
        Files.write(file, body.toByteArray(Charsets.UTF_8))
        wikiStore.appendLog("task created: $file")

        val alarmId: Int? = result.slots.due?.let { iso ->
            val triggerAtMillis = OffsetDateTime.parse(iso).toInstant().toEpochMilli()
            val requestCode = id.hashCode()
            val intent = Intent(appContext, TaskNotificationReceiver::class.java).apply {
                putExtra("task_id", requestCode)
                putExtra("title", title)
                putExtra("task_file", file.toString())
            }
            val pi = PendingIntent.getBroadcast(
                appContext, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            requestCode
        }

        ExecutorReceipt.TaskCreated(rawPath = result.rawPath, taskFile = file.toString(), alarmId = alarmId)
    }

    private fun slugify(s: String): String =
        s.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').take(40)
}
