package com.tsj.smart_app.retriever

import android.content.Context
import com.tsj.smart_app.ai.Gemma4Large
import com.tsj.smart_app.ai.ModelHandle
import com.tsj.smart_app.memory.ConversationMemory
import com.tsj.smart_app.retriever.fts5.Fts5PageStore
import com.tsj.smart_app.storage.WikiStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object RetrieverModule {
    @Provides @Singleton
    fun provideRetriever(
        @ApplicationContext ctx: Context,
        @Gemma4Large model: ModelHandle,
        store: Fts5PageStore,
        reranker: LlmReranker,
        wikiStore: WikiStore,
        memory: ConversationMemory,
    ): Retriever {
        val sys = ctx.assets.open("retriever-prompts/system-prompt.txt")
            .bufferedReader().use { it.readText() }
        return Bm25RerankRetriever(
            store = store,
            reranker = reranker,
            largeModel = model,
            wikiStore = wikiStore,
            memory = memory,
            systemPrompt = sys,
        )
    }
}
