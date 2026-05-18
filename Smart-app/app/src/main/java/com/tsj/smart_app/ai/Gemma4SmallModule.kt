package com.tsj.smart_app.ai

import android.content.Context
import com.tsj.smart_app.data.DownloadRepository
import dagger.Lazy
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier
import javax.inject.Singleton

/**
 * Qualifier for the small/fast Gemma 4 variant (E2B, ~2.4 GB int4).
 * Consumers: Triage, Executor's function-calling, PageSummariser.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class Gemma4Small

@Module
@InstallIn(SingletonComponent::class)
object Gemma4SmallModule {

    @Provides
    @Singleton
    @Gemma4Small
    fun provideGemma4Small(
        @ApplicationContext ctx: Context,
        downloadRepository: Lazy<DownloadRepository>,
    ): ModelHandle =
        GalleryModelHandle(ctx, ModelRegistry.GEMMA_4_E2B, downloadRepository)
}
