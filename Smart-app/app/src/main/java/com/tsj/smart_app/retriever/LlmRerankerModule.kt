package com.tsj.smart_app.retriever

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class LlmRerankerModule {
    @Binds
    abstract fun bindLlmReranker(impl: LlmRerankerImpl): LlmReranker
}
