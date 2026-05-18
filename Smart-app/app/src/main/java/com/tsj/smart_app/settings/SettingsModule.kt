package com.tsj.smart_app.settings

import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
object SettingsModule
// SettingsRepository is @Inject + @Singleton; no bindings needed.
