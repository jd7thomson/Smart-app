package com.tsj.smart_app.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore("smart-app-settings")
private val PREFER_E4B = booleanPreferencesKey("prefer_gemma4_e4b")
private val PAUSED    = booleanPreferencesKey("ai_paused")
private val ONBOARDED = booleanPreferencesKey("onboarded")

/**
 * Persistent user preferences for Smart-app.
 *
 * Plan 1C Task 1 introduced a temporary in-memory stub so Hilt could resolve
 * `Gemma4LargeModule`'s dependency before the Settings UI existed. Plan 1C
 * Task 13 replaces that stub with this DataStore-backed implementation —
 * the synchronous [preferE4B] accessor is preserved so
 * [com.tsj.smart_app.ai.Gemma4LargeModule] keeps resolving at app
 * startup without becoming a `suspend` chain.
 *
 * Defaults:
 * - `preferE4B = true` — Slice 1's quality bar assumes E4B for Compiler /
 *   Retriever output. Low-RAM users can opt out via Settings (Task 13 UI).
 * - `paused = false` — capture-only kill switch (Task 13) starts off.
 * - `onboarded = false` — Task 15 onboarding sets this to true after the
 *   model download consent flow.
 */
@Singleton
class SettingsRepository @Inject constructor(@ApplicationContext private val ctx: Context) {

    fun isPaused(): Flow<Boolean> = ctx.dataStore.data.map { it[PAUSED] ?: false }

    suspend fun setPaused(v: Boolean) { ctx.dataStore.edit { it[PAUSED] = v } }

    fun preferE4BFlow(): Flow<Boolean> = ctx.dataStore.data.map { it[PREFER_E4B] ?: true }

    suspend fun setPreferE4B(v: Boolean) { ctx.dataStore.edit { it[PREFER_E4B] = v } }

    /** Synchronous accessor used by Gemma4LargeModule at app startup. */
    fun preferE4B(): Boolean = runBlocking { preferE4BFlow().first() }

    fun hasOnboarded(): Flow<Boolean> = ctx.dataStore.data.map { it[ONBOARDED] ?: false }

    suspend fun setOnboarded() { ctx.dataStore.edit { it[ONBOARDED] = true } }
}
