package com.tsj.smart_app.triage

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class TriageModule {
    @Binds abstract fun bindTriage(impl: TriageImpl): Triage
}
