package com.tsj.smart_app.retriever.fts5

import android.content.Context
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object Fts5PageStoreModule {
    /**
     * Bundled SQLite (ships SQLite ≥ 3.45 with FTS5 inside the APK).
     * Independent of the device's platform SQLite, which has been unreliable
     * for FTS5 across Android versions (verified missing on Android 16).
     */
    @Provides
    @Singleton
    fun provideSQLiteDriver(): SQLiteDriver = BundledSQLiteDriver()

    @Provides
    @Singleton
    fun provideFts5PageStore(
        @ApplicationContext ctx: Context,
        driver: SQLiteDriver,
    ): Fts5PageStore {
        // .index lives in app-private storage (regenerable, not user-visible).
        // Distinct file from pages.sqlite (the dormant vector store) so that a
        // future slice can run both side by side without migration drama.
        val dbPath = File(ctx.filesDir, "smart-app/.index/pages_fts.sqlite").absolutePath
        return Fts5PageStoreImpl(driver, dbPath)
    }
}
