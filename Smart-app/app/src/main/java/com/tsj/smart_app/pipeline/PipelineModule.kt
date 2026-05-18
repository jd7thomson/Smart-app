package com.tsj.smart_app.pipeline

import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
object PipelineModule
// ReviewQueue and CapturePipeline are @Inject + @Singleton; no bindings needed.
