package com.tsj.smart_app.capture

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Binds the capture-layer interfaces to their concrete implementations
 * so ViewModels (Task 13+) can inject the abstractions.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class CaptureModule {
    @Binds abstract fun bindTextCapture(impl: TextCaptureImpl): TextCapture
    @Binds abstract fun bindShareCapture(impl: ShareCaptureImpl): ShareCapture
    @Binds abstract fun bindVoiceCapture(impl: VoiceCaptureImpl): VoiceCapture
}
