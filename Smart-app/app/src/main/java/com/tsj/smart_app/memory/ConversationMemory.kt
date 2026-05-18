package com.tsj.smart_app.memory

import com.tsj.smart_app.storage.WikiStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.file.Files
import java.nio.file.Path
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Short-term conversational memory.
 *
 * Per Slice 1 spec §3.3 / §4.5, a tail of `log.md` (the user's running audit
 * trail of captures + AI events) is injected into Retriever prompts as the
 * "what did you say a moment ago" context layer — distinct from the wiki
 * (long-term, structured) so the AI doesn't conflate ephemeral chatter with
 * canonical knowledge.
 *
 * We budget ~200 tokens by default (~800 characters at 4 chars/token).
 */
@Singleton
class ConversationMemory @Inject constructor(
    private val wikiStore: WikiStore,
) {
    suspend fun tail(maxTokens: Int = 200): String = withContext(Dispatchers.IO) {
        val path = Path.of(wikiStore.rootPath, "log.md")
        if (!Files.exists(path)) return@withContext ""
        val maxChars = maxTokens * 4
        val all = String(Files.readAllBytes(path), Charsets.UTF_8)
        if (all.length <= maxChars) all else all.substring(all.length - maxChars)
    }
}
