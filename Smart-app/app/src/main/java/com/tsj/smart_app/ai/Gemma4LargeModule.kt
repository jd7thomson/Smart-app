package com.tsj.smart_app.ai

import android.content.Context
import com.tsj.smart_app.data.DownloadRepository
import com.tsj.smart_app.settings.SettingsRepository
import dagger.Lazy
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier
import javax.inject.Singleton

/**
 * Qualifier for the large Gemma 4 variant (E4B, ~3.4 GB int4).
 * Consumers: Compiler (page-edit reasoning), Retriever (multi-page synthesis).
 *
 * If the user opts out of E4B via Settings (low-RAM device), this provider
 * returns the E2B handle instead — Compiler/Retriever quality degrades
 * gracefully.
 *
 * E4B is **not** downloaded by onboarding (Bundle A trimmed the eager
 * download to ~2.6 GB). When the user issues their first Compiler or
 * Retriever call with `preferE4B = true`, [GalleryModelHandle.ensureLoaded]
 * will lazily fetch the ~3.7 GB E4B bundle in the background. Surface that
 * progress in the UI in a follow-up slice.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class Gemma4Large

@Module
@InstallIn(SingletonComponent::class)
object Gemma4LargeModule {

    @Provides
    @Singleton
    @Gemma4Large
    fun provideGemma4Large(
        @ApplicationContext ctx: Context,
        settings: SettingsRepository,
        downloadRepository: Lazy<DownloadRepository>,
    ): ModelHandle {
        val spec = if (settings.preferE4B()) {
            ModelRegistry.GEMMA_4_E4B
        } else {
            ModelRegistry.GEMMA_4_E2B
        }
        return GalleryModelHandle(ctx, spec, downloadRepository)
    }
}
