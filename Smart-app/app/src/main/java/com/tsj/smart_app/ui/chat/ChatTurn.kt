package com.tsj.smart_app.ui.chat

import com.tsj.smart_app.executor.ExecutorReceipt
import com.tsj.smart_app.retriever.Answer
import com.tsj.smart_app.storage.RawItem
import java.time.Instant

/**
 * A single turn rendered in the [ChatScreen].
 *
 * Plan 1C Task 14: the chat surface is conversational rather than feed-like —
 * each User capture, AssistantAnswer (from RetrieverPipeline), and side-effect
 * Receipt (from Executor) is its own bubble.
 */
sealed interface ChatTurn {
    val timestamp: Instant
    val id: String

    data class User(
        override val id: String,
        override val timestamp: Instant,
        val item: RawItem,
        val text: String,                // for voice, this is the transcript
    ) : ChatTurn

    data class AssistantAnswer(
        override val id: String,
        override val timestamp: Instant,
        val answer: Answer,
    ) : ChatTurn

    data class Receipt(
        override val id: String,
        override val timestamp: Instant,
        val receipt: ExecutorReceipt,
    ) : ChatTurn
}
