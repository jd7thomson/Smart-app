/*
 * Copyright 2025 Google LLC
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.tsj.smart_app

import android.app.Application
import com.tsj.smart_app.data.DataStoreRepository
import com.tsj.smart_app.pipeline.CompilerPipeline
import com.tsj.smart_app.pipeline.RetrieverPipeline
import com.tsj.smart_app.storage.WikiStore
import com.tsj.smart_app.ui.theme.ThemeSettings
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class GalleryApplication : Application() {

  @Inject lateinit var dataStoreRepository: DataStoreRepository
  @Inject lateinit var wikiStore: WikiStore
  @Inject lateinit var compilerPipeline: CompilerPipeline
  @Inject lateinit var retrieverPipeline: RetrieverPipeline

  private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  override fun onCreate() {
    super.onCreate()

    // Load saved theme.
    ThemeSettings.themeOverride.value = dataStoreRepository.readTheme()

    // Smart-app is local-first: no FirebaseApp.initializeApp here.

    // Ensure the Smart-app wiki directory exists and is seeded.
    appScope.launch { wikiStore.ensureInitialized() }

    // Wire Compiler + Retriever to Executor PassThrough events (Plan 1C Task 12).
    compilerPipeline.start()
    retrieverPipeline.start()
  }
}
