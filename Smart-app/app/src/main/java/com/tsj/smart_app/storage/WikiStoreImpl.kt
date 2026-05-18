package com.tsj.smart_app.storage

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant

class WikiStoreImpl(override val rootPath: String) : WikiStore {

    private val root: Path get() = Path.of(rootPath)

    override suspend fun ensureInitialized() = withContext(Dispatchers.IO) {
        Files.createDirectories(root)
        Files.createDirectories(root.resolve("raw"))
        Files.createDirectories(root.resolve("wiki"))
        Files.createDirectories(root.resolve("wiki/entities"))
        Files.createDirectories(root.resolve("wiki/concepts"))
        Files.createDirectories(root.resolve("wiki/daily"))
        Files.createDirectories(root.resolve("wiki/tasks"))

        seedIfAbsent(root.resolve("schema.md"), SEED_SCHEMA)
        seedIfAbsent(root.resolve("index.md"), SEED_INDEX)
        seedIfAbsent(root.resolve("log.md"), SEED_LOG)
        Unit
    }

    private fun seedIfAbsent(path: Path, content: String) {
        if (!Files.exists(path)) Files.write(path, content.toByteArray(Charsets.UTF_8))
    }

    override suspend fun saveRaw(
        kind: RawItem.Kind,
        body: String,
        mediaBytes: ByteArray?,
        mediaExtension: String?,
    ): RawItem = withContext(Dispatchers.IO) {
        val now = Instant.now()
        val ts = now.toString()
            .replace(":", "")
            .replace("-", "")
            .substringBefore(".")  // 20260511T093412Z

        val kindSlug = when (kind) {
            RawItem.Kind.VOICE -> "voice"
            RawItem.Kind.TEXT -> "text"
            RawItem.Kind.SHARE -> "share"
        }

        val mdFileName = when (kind) {
            RawItem.Kind.VOICE -> "$ts-$kindSlug.transcript.md"
            else -> "$ts-$kindSlug.md"
        }
        val mdPath = root.resolve("raw").resolve(mdFileName)

        val frontmatter = buildString {
            appendLine("---")
            appendLine("captured_at: $now")
            appendLine("kind: $kindSlug")
            if (mediaBytes != null) appendLine("media: $ts-$kindSlug.$mediaExtension")
            appendLine("---")
            appendLine()
        }
        Files.write(mdPath, (frontmatter + body + "\n").toByteArray(Charsets.UTF_8))

        val mediaPath: Path? = if (mediaBytes != null && mediaExtension != null) {
            val p = root.resolve("raw").resolve("$ts-$kindSlug.$mediaExtension")
            Files.write(p, mediaBytes)
            p
        } else null

        RawItem(
            capturedAt = now,
            kind = kind,
            mdPath = mdPath.toString(),
            mediaPath = mediaPath?.toString(),
        )
    }

    override suspend fun listRecent(limit: Int): List<RawItem> = withContext(Dispatchers.IO) {
        val rawDir = root.resolve("raw")
        if (!Files.isDirectory(rawDir)) return@withContext emptyList()

        Files.list(rawDir).use { stream ->
            stream
                .filter { p -> p.fileName.toString().endsWith(".md") }
                .map { p ->
                    val name = p.fileName.toString()
                    val kind = when {
                        name.endsWith("-voice.transcript.md") -> RawItem.Kind.VOICE
                        name.endsWith("-text.md") -> RawItem.Kind.TEXT
                        name.endsWith("-share.md") -> RawItem.Kind.SHARE
                        else -> RawItem.Kind.TEXT
                    }
                    val media: Path? = if (kind == RawItem.Kind.VOICE) {
                        val mediaName = name.removeSuffix(".transcript.md") + ".m4a"
                        rawDir.resolve(mediaName).takeIf { Files.exists(it) }
                    } else null
                    RawItem(
                        capturedAt = Files.getLastModifiedTime(p).toInstant(),
                        kind = kind,
                        mdPath = p.toString(),
                        mediaPath = media?.toString(),
                    )
                }
                .sorted { a, b -> b.capturedAt.compareTo(a.capturedAt) }
                .limit(limit.toLong())
                .toList()
        }
    }

    override suspend fun appendLog(line: String) = withContext(Dispatchers.IO) {
        val logPath = root.resolve("log.md")
        Files.write(
            logPath,
            "${Instant.now()} | $line\n".toByteArray(Charsets.UTF_8),
            java.nio.file.StandardOpenOption.APPEND,
        )
        Unit
    }

    companion object {
        private val SEED_SCHEMA = """
            # Smart-app schema

            This file defines conventions for the wiki. The AI reads it on every compilation.

            ## Page kinds
            - entities/  — people, places, organizations, tools
            - concepts/  — topics, ideas, recurring themes
            - daily/     — per-day journal pages (YYYY-MM-DD.md)
            - tasks/     — local task store

            ## Backlinks
            Use [[page-name]] to link between pages. The compiler creates pages on demand.
        """.trimIndent() + "\n"

        private val SEED_INDEX = "# Smart-app content index\n\n_(empty — entries appear as the AI files notes)_\n"

        private val SEED_LOG = "# Smart-app log\n\n${Instant.now()} | system | wiki initialized\n"
    }
}
